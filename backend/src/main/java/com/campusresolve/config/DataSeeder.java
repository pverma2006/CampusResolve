package com.campusresolve.config;

import com.campusresolve.entity.ComplaintCategory;
import com.campusresolve.entity.Department;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.entity.enums.RoutingTarget;
import com.campusresolve.repository.ComplaintCategoryRepository;
import com.campusresolve.repository.DepartmentRepository;
import com.campusresolve.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Idempotent reference-data seeding on startup:
 *  1. departments (CSE, AIML, ECE, EEE, MECH, CIVIL, IT) with Excel "Branch" aliases
 *  2. complaint categories implementing the 4-tier priority hierarchy
 *  3. the first ADMIN (Higher Authority), only if no ADMIN exists
 *  4. optional demo HOD / faculty / student accounts (app.seed.demo-data=true), only if no FACULTY exists
 * Nothing here creates complaints - every dashboard number comes from real activity.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {

    private final DepartmentRepository departmentRepository;
    private final ComplaintCategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.admin-email}")
    private String adminEmail;

    @Value("${app.seed.admin-password}")
    private String adminPassword;

    @Value("${app.seed.demo-data:false}")
    private boolean seedDemoData;

    @Value("${app.seed.demo-password:Demo@1234}")
    private String demoPassword;

    @Value("${app.sla.critical-hours:24}")
    private int slaCritical;

    @Value("${app.sla.high-hours:48}")
    private int slaHigh;

    @Value("${app.sla.medium-hours:120}")
    private int slaMedium;

    @Value("${app.sla.low-hours:168}")
    private int slaLow;

    private record DeptSeed(String code, String name, String aliases) {
    }

    private record CategorySeed(String name, String description, Priority priority, int slaHours,
                                RoutingTarget target, boolean confidential, String keywords) {
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedDepartments();
        seedCategories();
        seedAdmin();
        if (seedDemoData) {
            seedDemoUsers();
        }
    }

    // ------------------------------------------------------------------ departments
    private void seedDepartments() {
        List<DeptSeed> seeds = List.of(
                new DeptSeed("CSE", "Computer Science & Engineering",
                        "CS,COMPUTER SCIENCE,COMPUTER SCIENCE AND ENGINEERING,COMPUTER ENGINEERING"),
                new DeptSeed("AIML", "Artificial Intelligence & Machine Learning",
                        "AI ML,AI AND ML,CSE AIML,CSE AI ML,ARTIFICIAL INTELLIGENCE AND MACHINE LEARNING"),
                new DeptSeed("ECE", "Electronics & Communication Engineering",
                        "EC,ELECTRONICS,ELECTRONICS AND COMMUNICATION,ELECTRONICS AND COMMUNICATION ENGINEERING"),
                new DeptSeed("EEE", "Electrical & Electronics Engineering",
                        "EE,ELECTRICAL,ELECTRICAL AND ELECTRONICS,ELECTRICAL AND ELECTRONICS ENGINEERING"),
                new DeptSeed("MECH", "Mechanical Engineering", "ME,MECHANICAL"),
                new DeptSeed("CIVIL", "Civil Engineering", "CE,CIV"),
                new DeptSeed("IT", "Information Technology", "INFORMATION TECHNOLOGY,INFO TECH"));

        int created = 0;
        for (DeptSeed s : seeds) {
            if (!departmentRepository.existsByCodeIgnoreCase(s.code())) {
                departmentRepository.save(Department.builder()
                        .code(s.code()).name(s.name()).aliases(s.aliases()).build());
                created++;
            }
        }
        if (created > 0) log.info("Seeded {} departments", created);
    }

    // ------------------------------------------------------------------ categories
    private void seedCategories() {
        final RoutingTarget A = RoutingTarget.ADMIN, H = RoutingTarget.HOD, F = RoutingTarget.FACULTY;
        List<CategorySeed> seeds = List.of(
                // Tier 1 - CRITICAL: straight to Higher Authority, hidden from Faculty & HOD
                new CategorySeed("Ragging", "Ragging or hazing by seniors or peers",
                        Priority.CRITICAL, slaCritical, A, true,
                        "ragging,ragged,hazing,forced by seniors,senior forced,fresher abuse"),
                new CategorySeed("Harassment", "Harassment, stalking, threats or intimidation",
                        Priority.CRITICAL, slaCritical, A, true,
                        "harass,harassment,harassing,stalking,stalker,threat,threatened,blackmail,intimidate"),
                new CategorySeed("Sexual Harassment", "Sexual harassment or misconduct",
                        Priority.CRITICAL, slaCritical, A, true,
                        "sexual,molest,molested,inappropriate touch,groping,obscene,indecent,lewd"),
                new CategorySeed("Physical Abuse", "Physical assault, violence or injury",
                        Priority.CRITICAL, slaCritical, A, true,
                        "assault,assaulted,beaten,beat me,hit me,slapped,punched,kicked,injured,violence"),
                new CategorySeed("Mental Abuse", "Psychological abuse, humiliation or coercion",
                        Priority.CRITICAL, slaCritical, A, true,
                        "mental abuse,mentally abused,humiliate,humiliated,abused,coerced,self harm,suicide"),
                new CategorySeed("Safety & Security", "Safety and security emergencies on campus",
                        Priority.CRITICAL, slaCritical, A, true,
                        "unsafe,weapon,knife,gun,fire broke out,emergency,security threat,attacked,attack on"),
                // Tier 2 - HIGH: HOD / designated handler
                new CategorySeed("Examination", "Exam conduct, results, revaluation and hall-ticket issues",
                        Priority.HIGH, slaHigh, H, false, null),
                new CategorySeed("Bullying", "Bullying by peers",
                        Priority.HIGH, slaHigh, H, false, null),
                new CategorySeed("Discrimination", "Discrimination or unfair treatment",
                        Priority.HIGH, slaHigh, H, false, null),
                new CategorySeed("Hostel & Utility Emergency", "Urgent hostel, water, power or utility failures",
                        Priority.HIGH, slaHigh, H, false, null),
                // Tier 3 - MEDIUM: assigned faculty
                new CategorySeed("Academic", "Teaching, attendance, syllabus and internal-marks issues",
                        Priority.MEDIUM, slaMedium, F, false, null),
                new CategorySeed("Lab & Timetable", "Laboratory equipment and timetable disputes",
                        Priority.MEDIUM, slaMedium, F, false, null),
                new CategorySeed("Hostel (Routine)", "Routine hostel maintenance, mess and room issues",
                        Priority.MEDIUM, Math.max(slaMedium, 168), F, false, null),
                // Tier 4 - LOW: faculty / coordinator
                new CategorySeed("Library", "Library requests, books and access",
                        Priority.LOW, slaLow, F, false, null),
                new CategorySeed("General Query", "General questions and information requests",
                        Priority.LOW, Math.max(slaLow, 240), F, false, null),
                new CategorySeed("Suggestion", "Minor suggestions and improvements",
                        Priority.LOW, Math.max(slaLow, 240), F, false, null));

        int created = 0;
        for (CategorySeed s : seeds) {
            if (!categoryRepository.existsByNameIgnoreCase(s.name())) {
                categoryRepository.save(ComplaintCategory.builder()
                        .name(s.name()).description(s.description())
                        .defaultPriority(s.priority()).slaHours(s.slaHours())
                        .routingTarget(s.target()).confidential(s.confidential())
                        .keywords(s.keywords()).build());
                created++;
            }
        }
        if (created > 0) log.info("Seeded {} complaint categories", created);
    }

    // ------------------------------------------------------------------ admin
    private void seedAdmin() {
        if (userRepository.countByRole(Role.ADMIN) > 0) return;
        String email = adminEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.warn("No ADMIN exists but {} is taken by another role - admin not seeded", email);
            return;
        }
        userRepository.save(User.builder()
                .fullName("Higher Authority (Admin)")
                .email(email)
                .passwordHash(passwordEncoder.encode(adminPassword))
                .role(Role.ADMIN)
                .designation("Grievance Redressal Cell")
                .build());
        log.warn("Seeded ADMIN account {} with the configured app.seed.admin-password - change it after first login", email);
    }

    // ------------------------------------------------------------------ demo accounts
    private void seedDemoUsers() {
        if (userRepository.countByRole(Role.FACULTY) > 0) return;

        String hash = passwordEncoder.encode(demoPassword);
        int created = 0;
        for (String code : List.of("CSE", "AIML")) {
            Department dept = departmentRepository.findByCodeIgnoreCase(code).orElse(null);
            if (dept == null) continue;
            String c = code.toLowerCase(Locale.ROOT);

            created += createIfAbsent("HOD " + code, "hod." + c + "@campusresolve.edu", null, null,
                    Role.HOD, dept, "Head of Department", hash);
            created += createIfAbsent("Prof. " + code + " Faculty One", "faculty1." + c + "@campusresolve.edu", null, null,
                    Role.FACULTY, dept, "Assistant Professor", hash);
            created += createIfAbsent("Prof. " + code + " Faculty Two", "faculty2." + c + "@campusresolve.edu", null, null,
                    Role.FACULTY, dept, "Associate Professor", hash);
            created += createIfAbsent(code + " Student One", "student1." + c + "@campusresolve.edu",
                    code + "2026001", "9000000001", Role.STUDENT, dept, null, hash);
            created += createIfAbsent(code + " Student Two", "student2." + c + "@campusresolve.edu",
                    code + "2026002", "9000000002", Role.STUDENT, dept, null, hash);
        }
        if (created > 0) {
            log.warn("Seeded {} DEMO accounts (hod./faculty1./faculty2./student1./student2.<cse|aiml>@campusresolve.edu) "
                    + "with app.seed.demo-password. Set SEED_DEMO_DATA=false outside local development.", created);
        }
    }

    private int createIfAbsent(String name, String email, String rollNo, String mobile, Role role,
                               Department dept, String designation, String passwordHash) {
        if (userRepository.existsByEmailIgnoreCase(email)) return 0;
        if (rollNo != null && userRepository.existsByRollNoIgnoreCase(rollNo)) return 0;
        userRepository.save(User.builder()
                .fullName(name).email(email).rollNo(rollNo).mobileNo(mobile)
                .passwordHash(passwordHash).role(role).department(dept).designation(designation)
                .build());
        return 1;
    }
}
