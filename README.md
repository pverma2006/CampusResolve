# CampusResolve – College Grievance Redressal

React (Vite, Tailwind, Axios, React Router, Lucide) · Java 17 / Spring Boot 3.3 (Security + JWT, BCrypt, JPA, Apache POI) · MySQL 8 or PostgreSQL on Neon.

Students raise complaints, the system decides priority and the handler, every complaint has a deadline, and overdue
complaints are escalated automatically (Faculty → HOD → Higher Authority).

- [Software required](#software-required)
- [Project layout](#project-layout)
- [Setup and run: MySQL](#option-a-run-with-mysql)
- [Setup and run: Neon (PostgreSQL)](#option-b-run-with-neon-postgresql)
- [Start the frontend](#start-the-frontend)
- [Seeded accounts](#seeded-accounts-local-development)
- [Configuration reference](#configuration-reference)
- [Troubleshooting](#troubleshooting)
- [Key rules](#key-rules) · [Main API](#main-api)

## Software required

| Software | Version | Needed for | Required? | Check it is installed |
|---|---|---|---|---|
| Java JDK | 17 or later (tested on 23) | Backend | Yes | `java -version` |
| Apache Maven | 3.9 or later | Building and running the backend | Yes | `mvn -v` |
| Node.js (includes npm) | 18 or later | Frontend | Yes | `node -v`, `npm -v` |
| MySQL Server | 8.0.16 or later | Database (default) | One of MySQL or Neon | `mysql --version` |
| Neon account | Free tier | Cloud PostgreSQL database | One of MySQL or Neon | Neon console shows your project |
| Web browser | Latest Chrome, Edge or Firefox | Using the app | Yes | Open http://localhost:5173 |
| VS Code or IntelliJ IDEA | Latest | Editing and debugging | Recommended | |
| MySQL Workbench, Git, Postman | Latest | Viewing data, version control, manual API testing | Optional | |

Downloads: JDK from https://adoptium.net, Maven from https://maven.apache.org/download.cgi (unzip it and add its
`bin` folder to `PATH`), Node.js from https://nodejs.org, MySQL from https://dev.mysql.com/downloads/installer,
Neon at https://neon.tech.

MySQL 8.0.16 or later is needed because the schema relies on CHECK constraints, which older versions ignore.

## Project layout

```
CampusResolve/
├── backend/                               Spring Boot API (port 8080)
│   ├── pom.xml                            Maven dependencies (MySQL and PostgreSQL drivers both included)
│   ├── neon.env.example                   Template for Neon connection settings
│   └── src/main/resources/
│       ├── application.properties         Shared settings + MySQL connection (default)
│       ├── application-neon.properties    Neon connection, used with the "neon" profile
│       ├── schema.sql                     MySQL schema
│       └── db/neon/schema.sql             PostgreSQL schema for Neon
└── frontend/                              React app (port 5173, forwards /api to 8080)
```

The backend creates all 13 tables on startup from the schema file of the active database, and seeds departments,
complaint categories, the admin account and demo accounts. Running it again is safe: nothing is duplicated.

## Option A: run with MySQL

MySQL is the default. No profile is needed.

1. Install MySQL Server 8 and note the `root` password you set during installation. Make sure the MySQL service is
   running on `localhost:3306`.
2. Open a terminal in the `backend` folder and set the database login. The database `campusresolve` is created
   automatically on first start.

   PowerShell:
   ```powershell
   cd backend
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="yourpassword"
   mvn spring-boot:run
   ```
   Command Prompt:
   ```bat
   cd backend
   set DB_USERNAME=root
   set DB_PASSWORD=yourpassword
   mvn spring-boot:run
   ```
3. Wait for `Started CampusResolveApplication` in the log. The API is now at http://localhost:8080 and Swagger UI at
   http://localhost:8080/swagger-ui.html.

Other MySQL settings, all optional: `DB_HOST` (default `localhost`), `DB_PORT` (`3306`), `DB_NAME` (`campusresolve`).

## Option B: run with Neon (PostgreSQL)

Use this when MySQL is not installed. The `neon` profile switches the driver, the connection and the schema file
(`db/neon/schema.sql`). The Java code is the same for both databases.

1. Sign in at https://neon.tech, create a project and a database (for example `campusresolve`).
2. Click **Connect** and copy the connection string. Turn **Connection pooling** off so the host has no `-pooler`
   in it. It looks like:
   `postgresql://campusresolve_owner:PASSWORD@ep-xxx-123456.ap-southeast-1.aws.neon.tech/campusresolve?sslmode=require`
3. Copy `backend/neon.env.example` to `backend/neon.env` and fill it in from that string:
   ```
   NEON_HOST=ep-xxx-123456.ap-southeast-1.aws.neon.tech
   NEON_DB=campusresolve
   NEON_USERNAME=campusresolve_owner
   NEON_PASSWORD=PASSWORD
   ```
   `neon.env` holds a password and is git-ignored. Environment variables with the same names work too, and
   `NEON_URL` (a full JDBC URL) overrides the host, port and database.
4. Start the backend with the `neon` profile, from the `backend` folder:

   PowerShell:
   ```powershell
   cd backend
   $env:SPRING_PROFILES_ACTIVE="neon"
   mvn spring-boot:run
   ```
   or in one line, any shell: `mvn spring-boot:run "-Dspring-boot.run.profiles=neon"`
5. The log shows `The following 1 profile is active: "neon"`, then `Started CampusResolveApplication`.
   The first start after Neon has been idle can take a few extra seconds while its compute wakes up.

To go back to MySQL, start without the profile (`$env:SPRING_PROFILES_ACTIVE=""` or open a new terminal).

## Start the frontend

In a second terminal, with the backend already running:

```powershell
cd frontend
npm install        # first time only
npm run dev
```

Open http://localhost:5173. The dev server forwards every `/api` request to the backend on port 8080, so no extra
configuration is needed. The frontend is the same for MySQL and Neon.

To build for production: `npm run build` (output in `frontend/dist`). To package the backend: `mvn package`, then
`java -jar target/campusresolve-backend-1.0.0.jar` (add `--spring.profiles.active=neon` for Neon).

## Seeded accounts (local development)

| Role | Email | Password |
|---|---|---|
| Higher Authority (ADMIN) | admin@campusresolve.edu | `Admin@123` (`SEED_ADMIN_PASSWORD`) |
| HOD | hod.cse@campusresolve.edu, hod.aiml@campusresolve.edu | `Demo@1234` (`SEED_DEMO_PASSWORD`) |
| Faculty | faculty1.cse@, faculty2.cse@, faculty1.aiml@, faculty2.aiml@campusresolve.edu | `Demo@1234` |
| Student | student1.cse@, student2.cse@, student1.aiml@, student2.aiml@campusresolve.edu | `Demo@1234` |

Demo accounts are created only when no FACULTY exists. Set `SEED_DEMO_DATA=false`, and change `JWT_SECRET`,
`SEED_ADMIN_PASSWORD` and `STUDENT_DEFAULT_PASSWORD`, anywhere other than your own machine.
No complaints are seeded: every dashboard number is a live count from the database.

## Configuration reference

All settings have local-development defaults and can be overridden with environment variables.

| Variable | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | (none = MySQL) | `neon` to use Neon PostgreSQL |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | `localhost`, `3306`, `campusresolve` | MySQL location |
| `DB_USERNAME`, `DB_PASSWORD` | `root`, `root` | MySQL login |
| `NEON_HOST`, `NEON_DB`, `NEON_USERNAME`, `NEON_PASSWORD` | (required for Neon) | Neon connection, or put them in `backend/neon.env` |
| `NEON_URL` | (built from the above) | Full JDBC URL for Neon |
| `SERVER_PORT` | `8080` | Backend port |
| `CORS_ORIGINS` | `http://localhost:5173` | Frontend address allowed to call the API |
| `JWT_SECRET` | dev key | Base64 key of at least 256 bits that signs login tokens |
| `JWT_EXPIRATION_MS` | `86400000` (24 h) | Login token lifetime |
| `EVIDENCE_DIR` | `uploads/evidence` | Where uploaded evidence files are stored |
| `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD` | `admin@campusresolve.edu`, `Admin@123` | First admin account |
| `SEED_DEMO_DATA`, `SEED_DEMO_PASSWORD` | `true`, `Demo@1234` | Demo HOD, faculty and student accounts |
| `STUDENT_DEFAULT_PASSWORD` | `Welcome@123` | Password for students imported from Excel |

## Troubleshooting

| Problem | Fix |
|---|---|
| `mvn` is not recognized | Install Maven and add its `bin` folder to `PATH`, then open a new terminal. |
| `Access denied for user 'root'` | `DB_PASSWORD` does not match your MySQL root password. |
| `Communications link failure` (MySQL) | The MySQL service is not running, or it is not on port 3306. |
| `Could not resolve placeholder 'NEON_HOST'` | The `neon` profile is active but `backend/neon.env` is missing or not in the folder you started from. Run Maven from `backend`. |
| `password authentication failed` (Neon) | Copy the password again from the Neon console, or reset it under **Roles**. |
| Port 8080 or 5173 already in use | Stop the other program, or set `SERVER_PORT` (backend). Vite picks the next free port by itself. |
| Login works but pages show network errors | The backend is not running, or `CORS_ORIGINS` does not match the frontend address. |

## Key rules

* **Priority tiers:** CRITICAL (24h) → HIGH (48h) → MEDIUM (5–7d) → LOW (7–10d). Queues sort by priority, then due date.
* **CRITICAL** (ragging, harassment, sexual harassment, physical/mental abuse, safety, or severe keywords in the text)
  goes straight to the Higher Authority. It is hidden from Faculty and HOD. The Admin sees verified student details
  even when the complaint is anonymous, and every such view is written to `audit_logs`.
* **Never assigned to the accused**, which is enforced in routing, assignment, and a DB CHECK constraint.
* **Rejection requires a reason**, otherwise the API returns HTTP 400 (backed by a DB CHECK constraint).
* **Auto-escalation** runs every 15 min (`app.escalation.cron`). It escalates overdue tickets Faculty → HOD → Admin
  and records each one in `escalations`. Admin can also run it on demand from the Escalations screen.
* **Faculty Connect:** faculty only ever see a random alias such as `Student #7F3A`.
* **Excel bulk upload** (ADMIN any branch, HOD own department): columns `Name | Roll No | email id | Branch | Mobile No`,
  .xlsx/.xls. Duplicates are skipped and reported per row. Imported students get `STUDENT_DEFAULT_PASSWORD` and must change it.

## Main API

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/login`, `POST /api/auth/register`, `GET /api/auth/me`, `POST /api/auth/change-password` |
| Complaints | `POST /api/complaints`, `GET /api/complaints/mine`, `GET /api/complaints/queue`, `GET /api/complaints/{id}`, `PATCH /{id}/status`, `POST /{id}/assign · /escalate · /remarks · /reopen · /feedback · /evidence`, `GET /api/complaints/evidence/{evidenceId}` |
| Import | `POST /api/import/students`, `GET /api/import/students/template` |
| Faculty Connect | `GET/POST /api/connect/threads`, `GET/POST /api/connect/threads/{id}/messages`, `POST /{id}/close` |
| Admin | `/api/admin/users`, `/departments`, `/categories`, `/audit-logs`, `/escalations`, `POST /escalations/run` |
| Other | `GET /api/dashboard`, `/api/notifications`, `GET /api/departments`, `GET /api/categories`, `GET /api/staff/faculty` |
