package com.campusresolve.service;

import com.campusresolve.dto.importer.ImportRowResult;
import com.campusresolve.dto.importer.ImportRowResult.Outcome;
import com.campusresolve.dto.importer.StudentImportResult;
import com.campusresolve.entity.Department;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.exception.ApiException;
import com.campusresolve.repository.DepartmentRepository;
import com.campusresolve.repository.UserRepository;
import com.campusresolve.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

import static com.campusresolve.service.AuditService.kv;

/**
 * Bulk-creates STUDENT accounts from an Excel sheet with the columns
 * Name | Roll No | email id | Branch | Mobile No (.xlsx or .xls, first sheet, header in first non-empty row).
 * ADMIN may import any branch; HOD only rows whose Branch maps to their own department.
 * Duplicates (in the file or already in MySQL) are skipped and reported per row.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExcelStudentUploadService {

    public static final List<String> HEADERS = List.of("Name", "Roll No", "email id", "Branch", "Mobile No");

    private enum Col { NAME, ROLL, EMAIL, BRANCH, MOBILE }

    private static final Map<String, Col> HEADER_ALIASES = Map.ofEntries(
            Map.entry("name", Col.NAME), Map.entry("studentname", Col.NAME), Map.entry("fullname", Col.NAME),
            Map.entry("rollno", Col.ROLL), Map.entry("rollnumber", Col.ROLL), Map.entry("roll", Col.ROLL),
            Map.entry("rollnum", Col.ROLL),
            Map.entry("emailid", Col.EMAIL), Map.entry("email", Col.EMAIL), Map.entry("emailaddress", Col.EMAIL),
            Map.entry("mailid", Col.EMAIL),
            Map.entry("branch", Col.BRANCH), Map.entry("department", Col.BRANCH), Map.entry("dept", Col.BRANCH),
            Map.entry("mobileno", Col.MOBILE), Map.entry("mobile", Col.MOBILE), Map.entry("mobilenumber", Col.MOBILE),
            Map.entry("phone", Col.MOBILE), Map.entry("phoneno", Col.MOBILE), Map.entry("contactno", Col.MOBILE));

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern ROLL = Pattern.compile("^[A-Za-z0-9/_-]{1,50}$");
    private static final Pattern MOBILE = Pattern.compile("^[6-9][0-9]{9}$");

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Value("${app.import.max-rows:5000}")
    private int maxRows;

    @Value("${app.import.default-password}")
    private String defaultPassword;

    private record Candidate(int rowNumber, String name, String roll, String email, String branch,
                             String mobile, Department dept) {
    }

    @Transactional
    public StudentImportResult importStudents(MultipartFile file, UserPrincipal me) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Please choose an Excel file");
        String fileName = Optional.ofNullable(file.getOriginalFilename()).orElse("upload.xlsx");
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw ApiException.badRequest("Only .xlsx or .xls files are supported");
        }

        Department hodDept = null;
        if (me.getRole() == Role.HOD) {
            if (me.getDepartmentId() == null) throw ApiException.forbidden("Your account has no department");
            hodDept = departmentRepository.findById(me.getDepartmentId())
                    .orElseThrow(() -> ApiException.forbidden("Your department no longer exists"));
        } else if (me.getRole() != Role.ADMIN) {
            throw ApiException.forbidden("Only ADMIN and HOD can import students");
        }

        Map<String, Department> branchMap = new HashMap<>();
        for (Department d : departmentRepository.findAllByActiveTrueOrderByCodeAsc()) {
            for (String key : d.matchKeys()) branchMap.putIfAbsent(key, d);
        }

        List<ImportRowResult> results = new ArrayList<>();
        List<Candidate> candidates = new ArrayList<>();
        int totalRead = 0;

        try (InputStream in = file.getInputStream(); Workbook wb = WorkbookFactory.create(in)) {
            if (wb.getNumberOfSheets() == 0) throw ApiException.badRequest("The workbook has no sheets");
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter();
            FormulaEvaluator eval = wb.getCreationHelper().createFormulaEvaluator();

            int headerRowIdx = -1;
            Map<Col, Integer> idx = new EnumMap<>(Col.class);
            for (int r = sheet.getFirstRowNum(); r <= sheet.getLastRowNum() && headerRowIdx < 0; r++) {
                Row row = sheet.getRow(r);
                if (row == null || isBlankRow(row, fmt, eval)) continue;
                headerRowIdx = r;
                for (Cell cell : row) {
                    String h = fmt.formatCellValue(cell, eval).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                    Col col = HEADER_ALIASES.get(h);
                    if (col != null) idx.putIfAbsent(col, cell.getColumnIndex());
                }
            }
            if (headerRowIdx < 0) throw ApiException.badRequest("The sheet is empty");
            List<String> missing = new ArrayList<>();
            Col[] cols = Col.values();
            for (int i = 0; i < cols.length; i++) if (!idx.containsKey(cols[i])) missing.add(HEADERS.get(i));
            if (!missing.isEmpty()) {
                throw ApiException.badRequest("Missing required column(s): " + String.join(", ", missing)
                        + ". Expected headers: " + String.join(" | ", HEADERS));
            }

            Map<String, Integer> seenEmails = new HashMap<>();
            Map<String, Integer> seenRolls = new HashMap<>();
            for (int r = headerRowIdx + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null || isBlankRow(row, fmt, eval)) continue;
                totalRead++;
                if (totalRead > maxRows) {
                    throw ApiException.badRequest("Too many rows - the limit is " + maxRows + " per upload");
                }
                int excelRow = r + 1;
                String name = cell(row, idx.get(Col.NAME), fmt, eval);
                String roll = cell(row, idx.get(Col.ROLL), fmt, eval).toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
                String email = cell(row, idx.get(Col.EMAIL), fmt, eval).toLowerCase(Locale.ROOT);
                String branch = cell(row, idx.get(Col.BRANCH), fmt, eval);
                String mobileRaw = cell(row, idx.get(Col.MOBILE), fmt, eval);
                String mobile = normalizeMobile(mobileRaw);

                List<String> errors = new ArrayList<>();
                if (name.isEmpty()) errors.add("Name is required");
                else if (name.length() > 150) errors.add("Name is longer than 150 characters");
                if (roll.isEmpty()) errors.add("Roll No is required");
                else if (!ROLL.matcher(roll).matches()) errors.add("Roll No has invalid characters");
                if (email.isEmpty()) errors.add("email id is required");
                else if (!EMAIL.matcher(email).matches() || email.length() > 190) errors.add("email id is not valid");
                if (mobileRaw.isEmpty()) errors.add("Mobile No is required");
                else if (mobile == null) errors.add("Mobile No must be a 10-digit Indian mobile number");
                Department dept = null;
                if (branch.isEmpty()) errors.add("Branch is required");
                else {
                    dept = branchMap.get(Department.normalize(branch));
                    if (dept == null) errors.add("Unknown Branch '" + branch + "'");
                    else if (hodDept != null && !dept.getId().equals(hodDept.getId())) {
                        errors.add("Branch " + dept.getCode() + " is outside your department (" + hodDept.getCode() + ")");
                    }
                }
                if (!errors.isEmpty()) {
                    results.add(new ImportRowResult(excelRow, name, roll, email, branch, Outcome.ERROR, String.join("; ", errors)));
                    continue;
                }
                Integer dupE = seenEmails.putIfAbsent(email, excelRow);
                Integer dupR = seenRolls.putIfAbsent(roll, excelRow);
                if (dupE != null || dupR != null) {
                    String msg = dupE != null ? "Duplicate email id in file (row " + dupE + ")"
                            : "Duplicate Roll No in file (row " + dupR + ")";
                    results.add(new ImportRowResult(excelRow, name, roll, email, branch, Outcome.SKIPPED, msg));
                    continue;
                }
                candidates.add(new Candidate(excelRow, name, roll, email, branch, mobile, dept));
            }
        } catch (ApiException e) {
            throw e;
        } catch (EncryptedDocumentException e) {
            throw ApiException.badRequest("The file is password-protected. Remove the password and try again.");
        } catch (IOException | RuntimeException e) {
            log.warn("Excel parse failed for {}: {}", fileName, e.toString());
            throw ApiException.badRequest("Could not read the Excel file. Make sure it is a valid .xlsx or .xls workbook.");
        }

        // Duplicates already in MySQL - checked in chunks to keep IN lists small.
        Set<String> existingEmails = new HashSet<>();
        Set<String> existingRolls = new HashSet<>();
        for (int i = 0; i < candidates.size(); i += 500) {
            List<Candidate> chunk = candidates.subList(i, Math.min(i + 500, candidates.size()));
            existingEmails.addAll(userRepository.findExistingEmails(chunk.stream().map(Candidate::email).toList()));
            existingRolls.addAll(userRepository.findExistingRollNos(chunk.stream().map(Candidate::roll).toList()));
        }

        String hash = candidates.isEmpty() ? null : passwordEncoder.encode(defaultPassword);
        List<User> toSave = new ArrayList<>();
        for (Candidate c : candidates) {
            if (existingEmails.contains(c.email())) {
                results.add(new ImportRowResult(c.rowNumber(), c.name(), c.roll(), c.email(), c.branch(),
                        Outcome.SKIPPED, "email id already registered"));
            } else if (existingRolls.contains(c.roll())) {
                results.add(new ImportRowResult(c.rowNumber(), c.name(), c.roll(), c.email(), c.branch(),
                        Outcome.SKIPPED, "Roll No already registered"));
            } else {
                toSave.add(User.builder()
                        .fullName(c.name()).rollNo(c.roll()).email(c.email()).mobileNo(c.mobile())
                        .department(c.dept()).role(Role.STUDENT).passwordHash(hash).mustChangePassword(true)
                        .build());
                results.add(new ImportRowResult(c.rowNumber(), c.name(), c.roll(), c.email(), c.dept().getCode(),
                        Outcome.CREATED, "Account created"));
            }
        }
        userRepository.saveAll(toSave);

        results.sort(Comparator.comparingInt(ImportRowResult::rowNumber));
        int created = toSave.size();
        int skipped = (int) results.stream().filter(r -> r.outcome() == Outcome.SKIPPED).count();
        int errors = (int) results.stream().filter(r -> r.outcome() == Outcome.ERROR).count();

        auditService.log("BULK_IMPORT", "USER", null, kv("file", fileName, "totalRows", totalRead,
                "created", created, "skipped", skipped, "errors", errors,
                "scope", hodDept != null ? hodDept.getCode() : "ALL"));
        return new StudentImportResult(fileName, totalRead, created, skipped, errors, List.of(), results);
    }

    /** Sample workbook with the exact required headers and one example row. */
    public byte[] template() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Students");
            CellStyle head = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            head.setFont(bold);
            CellStyle text = wb.createCellStyle();
            text.setDataFormat(wb.createDataFormat().getFormat("@"));

            Row h = sheet.createRow(0);
            for (int i = 0; i < HEADERS.size(); i++) {
                Cell c = h.createCell(i);
                c.setCellValue(HEADERS.get(i));
                c.setCellStyle(head);
                sheet.setDefaultColumnStyle(i, text);
            }
            String[][] samples = {
                    {"Aarav Sharma", "CSE2026101", "aarav.sharma@college.edu", "CSE", "9876543210"},
                    {"Diya Patel", "AIML2026102", "diya.patel@college.edu", "AIML", "9123456780"}};
            for (int r = 0; r < samples.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int i = 0; i < samples[r].length; i++) {
                    Cell c = row.createCell(i);
                    c.setCellValue(samples[r][i]);
                    c.setCellStyle(text);
                }
            }
            for (int i = 0; i < HEADERS.size(); i++) sheet.setColumnWidth(i, 26 * 256);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not build template", e);
        }
    }

    private static boolean isBlankRow(Row row, DataFormatter fmt, FormulaEvaluator eval) {
        for (Cell c : row) {
            if (!fmt.formatCellValue(c, eval).isBlank()) return false;
        }
        return true;
    }

    private static String cell(Row row, Integer col, DataFormatter fmt, FormulaEvaluator eval) {
        if (col == null) return "";
        Cell c = row.getCell(col, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        return c == null ? "" : fmt.formatCellValue(c, eval).trim();
    }

    /** "+91 98765-43210", "09876543210", "919876543210" -> "9876543210"; null when invalid. */
    static String normalizeMobile(String raw) {
        if (raw == null) return null;
        String d = raw.replaceAll("[^0-9]", "");
        if (d.length() == 12 && d.startsWith("91")) d = d.substring(2);
        else if (d.length() == 11 && d.startsWith("0")) d = d.substring(1);
        return MOBILE.matcher(d).matches() ? d : null;
    }
}
