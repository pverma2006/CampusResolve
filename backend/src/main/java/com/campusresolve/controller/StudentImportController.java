package com.campusresolve.controller;

import com.campusresolve.dto.importer.StudentImportResult;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.service.ExcelStudentUploadService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** Excel student bulk upload - ADMIN (any branch) and HOD (own department). */
@Tag(name = "Student bulk import")
@RestController
@RequestMapping("/api/import/students")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','HOD')")
public class StudentImportController {

    private final ExcelStudentUploadService uploadService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StudentImportResult upload(@RequestPart("file") MultipartFile file) {
        return uploadService.importStudents(file, SecurityUtils.currentUser());
    }

    @GetMapping("/template")
    public ResponseEntity<byte[]> template() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("campusresolve-students-template.xlsx").build().toString())
                .body(uploadService.template());
    }
}
