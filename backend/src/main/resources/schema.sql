-- =====================================================================
--  CampusResolve - College Grievance Redressal System
--  MySQL 8.0 schema (idempotent: safe to run on every startup)
--
--  Conventions
--   * Enum-like columns are VARCHAR + CHECK constraints (MySQL >= 8.0.16
--     enforces CHECK). They map to JPA @Enumerated(EnumType.STRING).
--   * All timestamps are stored in UTC (DATETIME(6)).
--   * Reference data (departments, categories, admin user) is seeded by
--     the Spring DataSeeder (Step 2), not here.
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. departments
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS departments (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    code          VARCHAR(20)   NOT NULL,              -- CSE, AIML, ECE, MECH ...
    name          VARCHAR(150)  NOT NULL,
    aliases       VARCHAR(500)  NULL,                  -- comma-separated Excel "Branch" synonyms, e.g. "CS,COMPUTER SCIENCE"
    active        BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_departments_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 2. users  (STUDENT / FACULTY / HOD / ADMIN)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    full_name             VARCHAR(150)  NOT NULL,
    email                 VARCHAR(190)  NOT NULL,
    roll_no               VARCHAR(50)   NULL,          -- students only
    mobile_no             VARCHAR(20)   NULL,
    password_hash         VARCHAR(100)  NOT NULL,      -- BCrypt
    role                  VARCHAR(20)   NOT NULL,
    department_id         BIGINT        NULL,          -- NULL allowed for ADMIN
    designation           VARCHAR(100)  NULL,          -- faculty / HOD title
    active                BOOLEAN       NOT NULL DEFAULT TRUE,
    must_change_password  BOOLEAN       NOT NULL DEFAULT FALSE,  -- TRUE for Excel-imported students
    last_login_at         DATETIME(6)   NULL,
    created_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email   UNIQUE (email),
    CONSTRAINT uk_users_roll_no UNIQUE (roll_no),     -- multiple NULLs allowed
    CONSTRAINT fk_users_department FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT chk_users_role CHECK (role IN ('STUDENT','FACULTY','HOD','ADMIN')),
    CONSTRAINT chk_users_student_roll CHECK (role <> 'STUDENT' OR roll_no IS NOT NULL),
    INDEX idx_users_role_dept (role, department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 3. complaint_categories
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_categories (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    name              VARCHAR(100)  NOT NULL,          -- "Ragging", "Examination", "Library" ...
    description       VARCHAR(500)  NULL,
    default_priority  VARCHAR(10)   NOT NULL,
    sla_hours         INT           NOT NULL,          -- CRITICAL 24, HIGH 48, MEDIUM 120-168, LOW 168-240
    routing_target    VARCHAR(10)   NOT NULL,          -- ADMIN | HOD | FACULTY
    confidential      BOOLEAN       NOT NULL DEFAULT FALSE,  -- TRUE => hidden from Faculty & HOD
    keywords          VARCHAR(1000) NULL,              -- comma-separated escalation keywords
    active            BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_categories_name UNIQUE (name),
    CONSTRAINT chk_categories_priority CHECK (default_priority IN ('CRITICAL','HIGH','MEDIUM','LOW')),
    CONSTRAINT chk_categories_target   CHECK (routing_target IN ('ADMIN','HOD','FACULTY')),
    CONSTRAINT chk_categories_sla      CHECK (sla_hours > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 4. complaints
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaints (
    id                    BIGINT        NOT NULL AUTO_INCREMENT,
    ticket_no             VARCHAR(30)   NOT NULL,      -- e.g. CR-2026-000042
    title                 VARCHAR(200)  NOT NULL,
    description           TEXT          NOT NULL,
    category_id           BIGINT        NOT NULL,
    department_id         BIGINT        NULL,
    -- The real submitter is ALWAYS stored, even when anonymous, so that
    -- CRITICAL cases can surface verified identity to ADMIN only.
    student_id            BIGINT        NOT NULL,
    anonymous             BOOLEAN       NOT NULL DEFAULT FALSE,
    confidential          BOOLEAN       NOT NULL DEFAULT FALSE,  -- CRITICAL => TRUE, bypasses Faculty & HOD
    priority              VARCHAR(10)   NOT NULL,
    priority_rank         TINYINT       AS (CASE priority
                                               WHEN 'CRITICAL' THEN 1
                                               WHEN 'HIGH'     THEN 2
                                               WHEN 'MEDIUM'   THEN 3
                                               ELSE 4 END) STORED,
    status                VARCHAR(20)   NOT NULL DEFAULT 'SUBMITTED',
    routed_to_role        VARCHAR(10)   NOT NULL,      -- ADMIN | HOD | FACULTY
    current_assignee_id   BIGINT        NULL,
    accused_user_id       BIGINT        NULL,          -- never assignable to this user
    accused_description   VARCHAR(500)  NULL,          -- free text if accused isn't a registered user
    incident_date         DATE          NULL,
    incident_location     VARCHAR(200)  NULL,
    rejection_reason      TEXT          NULL,
    resolution_remarks    TEXT          NULL,
    due_date              DATETIME(6)   NOT NULL,      -- SLA deadline
    escalation_level      INT           NOT NULL DEFAULT 0,
    reopen_count          INT           NOT NULL DEFAULT 0,
    resolved_at           DATETIME(6)   NULL,
    closed_at             DATETIME(6)   NULL,
    created_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    version               BIGINT        NOT NULL DEFAULT 0,  -- JPA optimistic locking
    PRIMARY KEY (id),
    CONSTRAINT uk_complaints_ticket UNIQUE (ticket_no),
    CONSTRAINT fk_complaints_category   FOREIGN KEY (category_id)         REFERENCES complaint_categories (id),
    CONSTRAINT fk_complaints_department FOREIGN KEY (department_id)       REFERENCES departments (id),
    CONSTRAINT fk_complaints_student    FOREIGN KEY (student_id)          REFERENCES users (id),
    CONSTRAINT fk_complaints_assignee   FOREIGN KEY (current_assignee_id) REFERENCES users (id),
    CONSTRAINT fk_complaints_accused    FOREIGN KEY (accused_user_id)     REFERENCES users (id),
    CONSTRAINT chk_complaints_priority CHECK (priority IN ('CRITICAL','HIGH','MEDIUM','LOW')),
    CONSTRAINT chk_complaints_status   CHECK (status IN ('SUBMITTED','UNDER_REVIEW','ASSIGNED','IN_PROGRESS',
                                                         'RESOLVED','REJECTED','REOPENED','ESCALATED')),
    CONSTRAINT chk_complaints_routed   CHECK (routed_to_role IN ('ADMIN','HOD','FACULTY')),
    -- Mandatory rejection reason, enforced at DB level as a second line of defence (API returns 400 first)
    CONSTRAINT chk_complaints_rejection CHECK (status <> 'REJECTED'
                                               OR (rejection_reason IS NOT NULL AND CHAR_LENGTH(TRIM(rejection_reason)) > 0)),
    -- CRITICAL must be confidential and routed to ADMIN
    CONSTRAINT chk_complaints_critical  CHECK (priority <> 'CRITICAL' OR (confidential = TRUE AND routed_to_role = 'ADMIN')),
    -- Assignee can never be the accused
    CONSTRAINT chk_complaints_not_accused CHECK (current_assignee_id IS NULL OR accused_user_id IS NULL
                                                 OR current_assignee_id <> accused_user_id),
    INDEX idx_complaints_queue      (status, priority_rank, due_date),
    INDEX idx_complaints_dept_queue (department_id, confidential, priority_rank, due_date),
    INDEX idx_complaints_assignee   (current_assignee_id, status),
    INDEX idx_complaints_student    (student_id, created_at),
    INDEX idx_complaints_due        (due_date, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 5. assignments  (full assignment history; one active row per complaint)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS assignments (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    complaint_id    BIGINT        NOT NULL,
    assigned_to_id  BIGINT        NOT NULL,
    assigned_by_id  BIGINT        NULL,               -- NULL => system routing
    note            VARCHAR(500)  NULL,
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    assigned_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    released_at     DATETIME(6)   NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_assignments_complaint FOREIGN KEY (complaint_id)   REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_assignments_to        FOREIGN KEY (assigned_to_id) REFERENCES users (id),
    CONSTRAINT fk_assignments_by        FOREIGN KEY (assigned_by_id) REFERENCES users (id),
    INDEX idx_assignments_complaint (complaint_id, active),
    INDEX idx_assignments_to        (assigned_to_id, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 6. evidence  (files stored on disk; metadata here)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS evidence (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    complaint_id     BIGINT        NOT NULL,
    uploaded_by_id   BIGINT        NOT NULL,
    original_name    VARCHAR(255)  NOT NULL,
    stored_name      VARCHAR(255)  NOT NULL,          -- UUID-based name on disk
    content_type     VARCHAR(100)  NOT NULL,
    size_bytes       BIGINT        NOT NULL,
    sha256           CHAR(64)      NULL,
    uploaded_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_evidence_stored UNIQUE (stored_name),
    CONSTRAINT fk_evidence_complaint FOREIGN KEY (complaint_id)   REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_evidence_uploader  FOREIGN KEY (uploaded_by_id) REFERENCES users (id),
    INDEX idx_evidence_complaint (complaint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 7. notifications
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    user_id       BIGINT        NOT NULL,
    complaint_id  BIGINT        NULL,
    type          VARCHAR(30)   NOT NULL,             -- STATUS_CHANGE, ASSIGNED, ESCALATED, NEW_MESSAGE, SLA_WARNING, SYSTEM
    title         VARCHAR(200)  NOT NULL,
    message       VARCHAR(1000) NOT NULL,
    is_read       BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user      FOREIGN KEY (user_id)      REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    INDEX idx_notifications_user (user_id, is_read, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 8. feedback  (one per complaint, after RESOLVED / REJECTED)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS feedback (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    complaint_id  BIGINT        NOT NULL,
    student_id    BIGINT        NOT NULL,
    rating        TINYINT       NOT NULL,
    comments      VARCHAR(1000) NULL,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_feedback_complaint UNIQUE (complaint_id),
    CONSTRAINT fk_feedback_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_feedback_student   FOREIGN KEY (student_id)   REFERENCES users (id),
    CONSTRAINT chk_feedback_rating CHECK (rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 9. escalations
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS escalations (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    complaint_id       BIGINT        NOT NULL,
    from_level         INT           NOT NULL,
    to_level           INT           NOT NULL,
    from_status        VARCHAR(20)   NOT NULL,
    escalated_to_role  VARCHAR(10)   NOT NULL,        -- HOD | ADMIN
    escalated_to_id    BIGINT        NULL,
    escalated_by_id    BIGINT        NULL,            -- NULL => SYSTEM (scheduler)
    trigger_type       VARCHAR(10)   NOT NULL,        -- AUTO | MANUAL
    reason             VARCHAR(1000) NOT NULL,
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_escalations_complaint FOREIGN KEY (complaint_id)    REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_escalations_to        FOREIGN KEY (escalated_to_id) REFERENCES users (id),
    CONSTRAINT fk_escalations_by        FOREIGN KEY (escalated_by_id) REFERENCES users (id),
    CONSTRAINT chk_escalations_role    CHECK (escalated_to_role IN ('HOD','ADMIN')),
    CONSTRAINT chk_escalations_trigger CHECK (trigger_type IN ('AUTO','MANUAL')),
    INDEX idx_escalations_complaint (complaint_id, created_at),
    INDEX idx_escalations_created   (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- 10. audit_logs  (append-only; never FK-cascaded away)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS audit_logs (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    actor_id      BIGINT        NULL,                 -- NULL => SYSTEM
    actor_email   VARCHAR(190)  NULL,                 -- denormalised snapshot
    actor_role    VARCHAR(20)   NULL,
    action        VARCHAR(60)   NOT NULL,             -- LOGIN, COMPLAINT_CREATE, VIEW_CONFIDENTIAL_IDENTITY, STATUS_CHANGE, ASSIGN, BULK_IMPORT ...
    entity_type   VARCHAR(40)   NULL,
    entity_id     BIGINT        NULL,
    details       TEXT          NULL,                 -- JSON string
    ip_address    VARCHAR(45)   NULL,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_audit_entity  (entity_type, entity_id),
    INDEX idx_audit_actor   (actor_id, created_at),
    INDEX idx_audit_action  (action, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- =====================================================================
--  Supporting tables (required by the feature spec)
-- =====================================================================

-- 11. complaint_history : status timeline + faculty/HOD/admin remarks
CREATE TABLE IF NOT EXISTS complaint_history (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    complaint_id  BIGINT        NOT NULL,
    actor_id      BIGINT        NULL,                 -- NULL => SYSTEM
    old_status    VARCHAR(20)   NULL,
    new_status    VARCHAR(20)   NULL,
    remark        TEXT          NULL,
    internal      BOOLEAN       NOT NULL DEFAULT FALSE, -- TRUE => staff-only remark
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_history_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id) ON DELETE CASCADE,
    CONSTRAINT fk_history_actor     FOREIGN KEY (actor_id)     REFERENCES users (id),
    INDEX idx_history_complaint (complaint_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 12. faculty_connect_threads : anonymous student <-> faculty conversations
CREATE TABLE IF NOT EXISTS faculty_connect_threads (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    student_id       BIGINT        NOT NULL,          -- never exposed in faculty-facing DTOs
    faculty_id       BIGINT        NOT NULL,
    student_alias    VARCHAR(40)   NOT NULL,          -- e.g. "Student #7F3A" (random, per thread)
    subject          VARCHAR(200)  NOT NULL,
    status           VARCHAR(10)   NOT NULL DEFAULT 'OPEN',
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    last_message_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_fc_threads_student FOREIGN KEY (student_id) REFERENCES users (id),
    CONSTRAINT fk_fc_threads_faculty FOREIGN KEY (faculty_id) REFERENCES users (id),
    CONSTRAINT chk_fc_threads_status CHECK (status IN ('OPEN','CLOSED')),
    INDEX idx_fc_threads_faculty (faculty_id, last_message_at),
    INDEX idx_fc_threads_student (student_id, last_message_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 13. faculty_connect_messages
CREATE TABLE IF NOT EXISTS faculty_connect_messages (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    thread_id     BIGINT        NOT NULL,
    sender_side   VARCHAR(10)   NOT NULL,             -- STUDENT | FACULTY (no sender user id exposed)
    body          TEXT          NOT NULL,
    read_at       DATETIME(6)   NULL,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_fc_messages_thread FOREIGN KEY (thread_id) REFERENCES faculty_connect_threads (id) ON DELETE CASCADE,
    CONSTRAINT chk_fc_messages_side CHECK (sender_side IN ('STUDENT','FACULTY')),
    INDEX idx_fc_messages_thread (thread_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
