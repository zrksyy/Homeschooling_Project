<div align="center">

<a id="top"></a>

<h1>HOMESCHOOLING</h1>

<h3>Organize Learning. Track Progress. Grow Together.</h3>

<p><strong>Personal Homeschooling Learning System</strong> — a local-first Java Swing desktop application that connects homeschool teachers and students through accounts, invitation codes, and a shared, role-aware learning workspace.</p>

<p>The interface is redesigned around an Apple Liquid Glass-inspired design language: a deep, softly lit glass canvas, layered translucent surfaces with luminous edges, soft ambient shadows, and a restrained indigo accent. The palette ships as a dark-first design system with a runtime light/dark switch (**Mode terang** / **Mode gelap**) that is remembered between launches.</p>

<p>
  <a href="https://openjdk.org/"><img src="https://skillicons.dev/icons?i=java&amp;theme=dark" alt="Java" width="44" height="44"></a>
  <a href="https://www.sqlite.org/"><img src="https://skillicons.dev/icons?i=sqlite&amp;theme=dark" alt="SQLite" width="44" height="44"></a>
  <a href="https://maven.apache.org/"><img src="https://skillicons.dev/icons?i=maven&amp;theme=dark" alt="Apache Maven" width="44" height="44"></a>
  <a href="https://git-scm.com/"><img src="https://skillicons.dev/icons?i=git&amp;theme=dark" alt="Git" width="44" height="44"></a>
  <a href="https://github.com/zrksyy"><img src="https://skillicons.dev/icons?i=github&amp;theme=dark" alt="GitHub" width="44" height="44"></a>
</p>

<p>
  <a href="https://openjdk.org/"><img src="https://img.shields.io/badge/Java-21-007396?logo=openjdk&amp;logoColor=white" alt="Java 21"></a>
  <a href="https://www.sqlite.org/"><img src="https://img.shields.io/badge/Database-SQLite-003B57?logo=sqlite&amp;logoColor=white" alt="Database: SQLite"></a>
  <a href="https://maven.apache.org/"><img src="https://img.shields.io/badge/Build-Maven-8C2136?logo=apache-maven&amp;logoColor=white" alt="Build: Maven"></a>
  <a href="https://junit.org/junit5/"><img src="https://img.shields.io/badge/Tests-JUnit_5-25A162?logo=junit5&amp;logoColor=white" alt="Tests: JUnit 5"></a>
  <a href="https://docs.oracle.com/javase/tutorial/uiswing/"><img src="https://img.shields.io/badge/UI-Java_Swing-6366F1" alt="UI: Java Swing"></a>
  <a href="#limitations"><img src="https://img.shields.io/badge/Status-prototype-8B5CF6" alt="Status: prototype"></a>
</p>

<p>
  <a href="https://github.com/zrksyy/Homeschooling_Project">Repository</a> ·
  <a href="https://github.com/zrksyy/Homeschooling_Project/issues">Issues</a> ·
  <a href="#contents">Contents</a> ·
  <a href="#ui-showcase">UI Showcase</a> ·
  <a href="#installation">Quick start</a>
</p>

</div>

---

<a id="contents"></a>

## Contents

1. [Overview](#overview)
2. [Features](#features)
3. [UI Showcase](#ui-showcase)
4. [Technology Stack](#technology-stack)
5. [Architecture](#architecture)
6. [Class Diagram](#class-diagram)
7. [Database](#database)
8. [Installation](#installation)
9. [User Guide](#user-guide)
10. [Testing](#testing)
11. [OOP Concepts](#oop-concepts)
12. [Limitations](#limitations)
13. [Project Information](#project-information)

---

<a id="overview"></a>

## Overview

This application is a desktop tool for planning and tracking homeschooling. A teacher creates invitation codes, a student requests a connection, and once the teacher approves it both sides work with the same student-scoped records: subjects, learning materials, study schedules, tasks, goals, and evaluations. Dashboards, progress reports, and charts are computed from persisted SQLite data rather than hard-coded lists.

The interface uses an Apple **Liquid Glass-inspired** design system written in pure Java Swing: a deep glass canvas with soft ambient blooms, frosted translucent surfaces with luminous hairline edges and layered soft shadows, a restrained indigo accent, and a shared set of reusable components. Text stays fully opaque over the translucency so it remains readable in both themes. No web server, external database, or network account is required.

| At a glance | |
| --- | --- |
| Application type | Local desktop (Java Swing) |
| Users | Homeschool teachers and students |
| Persistence | SQLite — `homeschooling.db` |
| Build | Apache Maven 3.9.16 via the included wrapper |
| Language / runtime | Java 21 |
| Testing | JUnit 5 (JUnit Jupiter 5.11.4) |
| Project state | Final-practicum revision; release packaging (`.jar` + `lib/`) is not done yet — see [Limitations](#limitations) |
| License | Not specified in the repository |

---

<a id="features"></a>

## Features

### Authentication & roles

| | Feature | Implementation |
| --- | --- | --- |
| 🔐 | Registration | Student and teacher self-registration with email validation and a 12–128 character password rule |
| 🔑 | Login / logout | In-memory session tokens; sessions are invalidated on logout and are not persisted |
| 👥 | Role separation | `PENGAJAR` and `SISWA` roles drive navigation and service-level authorization checks |
| 🛡️ | Credential protection | PBKDF2-HMAC-SHA256, 210,000 iterations, 16-byte random salt, 256-bit key, constant-time comparison |
| ✏️ | Account management | **Profil saya** → **Ubah profil** / **Ubah kata sandi** (current password required; new password 12–128 characters with a letter and a digit) |
| 🌗 | Theme | **Mode terang** / **Mode gelap** toggle in the top bar, applied immediately and remembered via Java Preferences |
| 🎓 | Demo curriculum | 3 demo teachers and 4 demo students, each student with a unique learning plan; a one-time, demo-only repair upgrades older demo data without touching user records, and deleted demo records stay deleted |

### Teacher ↔ student connection

| | Feature | Implementation |
| --- | --- | --- |
| 🎟️ | Invitation codes | Teachers generate a random 36-character code valid for 7 days; only its SHA-256 hash is stored |
| 📨 | Connection requests | Students submit a code; the owning teacher sees pending requests with counts |
| ✅ | Approval / rejection | Only the owning teacher can approve or reject; approval creates an `ACTIVE` connection |
| 🔁 | Resubmission | Rejection keeps the invitation active so the student can request again |
| 🚫 | Revocation | Teachers can revoke invitations or end an active connection; learning records are preserved |

### Learning management

| | Feature | Implementation |
| --- | --- | --- |
| 📚 | Subjects & materials | Subject catalog and materials with objectives, content, examples, exercises, and answer keys |
| 📅 | Study schedule | Date, start time, duration, and notes; displayed with Indonesian day names |
| ✔️ | Tasks (CRUD) | **Tambah** / **Ubah** / **Hapus** with instructions and due dates; students use **Tandai selesai** |
| 🧾 | Task transactions | Completing a task writes the history row and the task status in one SQLite transaction (`commit`/`rollback`) |
| ↩️ | Void | On **Riwayat tugas** the student owner can **Batalkan penyelesaian**: the task reopens and a `REOPENED` history row is appended in the same transaction |
| 📄 | CSV / PDF reports | **Ekspor CSV** / **Ekspor PDF** on **Riwayat tugas** export the rows matching the active search and date filters (native save dialog, overwrite confirmation) |
| 🎯 | Learning goals | Teacher-set targets with target dates and achievement state |
| 📝 | Evaluations | Scores, maximum scores, dates, and teacher feedback |
| 🔒 | Scoped access | Ownership grants in `learning_access_grants` restrict records to the connected student; students may mark only their own tasks complete |

### Analytics & progress

| | Feature | Implementation |
| --- | --- | --- |
| 📊 | Dashboard | Counts, upcoming schedule and tasks, and a recent-activity feed derived from stored records |
| 📈 | Progress report | Narrative summary plus per-subject task completion and goal achievement figures |
| 📉 | Evaluation trend | Lightweight Swing line chart over dated evaluations with subject and period filters |
| ⏱️ | Study duration | Daily or weekly totals from recorded study sessions, with empty states |
| 🔎 | Live search | `LIKE`-based search over tasks and task history; tables refresh as the user types |

---

<a id="ui-showcase"></a>

## UI Showcase

The interface of the application has been redesigned with an **Apple Liquid Glass-inspired** direction: a deep glass canvas with soft ambient blooms, frosted translucent surfaces, luminous hairline edges, layered soft shadows and a restrained indigo accent.

All screenshots below were captured from the real revised application (headless rendering of the actual Swing panels, plus `tools/UiShowcase.java` for windowed captures) against the built-in demo curriculum and demo accounts. They are genuine application screens, not mockups and not old captures.

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/login.png" alt="Redesigned login screen" width="400"><br>
      <em>Authentication — glass brand panel and sign in form</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/register.png" alt="Redesigned registration screen" width="400"><br>
      <em>Registration — account creation with role-aware education field</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/dashboard.png" alt="Redesigned teacher dashboard" width="400"><br>
      <em>Teacher dashboard — glass stat cards and upcoming activity</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/tasks.png" alt="Redesigned task management screen" width="400"><br>
      <em>Task management — instructions, deadlines, and status</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/materials.png" alt="Redesigned learning materials screen" width="400"><br>
      <em>Learning materials — searchable table and detail view</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/study-sessions.png" alt="Redesigned study sessions screen" width="400"><br>
      <em>Study sessions — recorded duration chart and schedule</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/goals.png" alt="Redesigned learning goals screen" width="400"><br>
      <em>Learning goals — teacher targets and achievement state</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/evaluation.png" alt="Redesigned evaluation screen" width="400"><br>
      <em>Evaluations — trend chart and scores with period filter</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/progress.png" alt="Redesigned progress report screen" width="400"><br>
      <em>Progress — narrative report and per-subject breakdown</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/profile.png" alt="Redesigned profile screen" width="400"><br>
      <em>Profile — account details and password change</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/task-history.png" alt="Task history with CSV and PDF export" width="400"><br>
      <em>Riwayat tugas — transactional history, void, CSV/PDF export</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/light-dashboard.png" alt="Light theme dashboard" width="400"><br>
      <em>Light theme — dashboard</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/light-tasks.png" alt="Light theme task management" width="400"><br>
      <em>Light theme — tasks</em>
    </td>
  </tr>
</table>

<a id="technology-stack"></a>

## Technology Stack

<div align="center">

<p>
  <a href="https://openjdk.org/"><img src="https://skillicons.dev/icons?i=java&amp;theme=dark" alt="Java" width="48" height="48"></a>
  <a href="https://maven.apache.org/"><img src="https://skillicons.dev/icons?i=maven&amp;theme=dark" alt="Apache Maven" width="48" height="48"></a>
  <a href="https://www.sqlite.org/"><img src="https://skillicons.dev/icons?i=sqlite&amp;theme=dark" alt="SQLite" width="48" height="48"></a>
  <a href="https://github.com/LibrePDF/OpenPDF"><img src="https://img.shields.io/badge/OpenPDF-1.3.30-B91C1C?logo=adobeacrobatreader&amp;logoColor=white" alt="OpenPDF 1.3.30"></a>
  <a href="https://junit.org/junit5/"><img src="https://img.shields.io/badge/JUnit-5.11.4-25A162?logo=junit5&amp;logoColor=white" alt="JUnit 5.11.4"></a>
  <a href="https://git-scm.com/"><img src="https://skillicons.dev/icons?i=git&amp;theme=dark" alt="Git" width="48" height="48"></a>
</p>

</div>

| Technology | Verified version | Role in this project |
| --- | --- | --- |
| [Java](https://openjdk.org/) | 21 | Language and runtime; Swing desktop UI, `java.time`, `java.security` |
| [Apache Maven](https://maven.apache.org/) | Wrapper 3.9.16 | Build, dependencies, test execution, and `exec:java` entry point |
| [SQLite JDBC](https://www.sqlite.org/) | 3.49.1.0 | Embedded relational persistence in a single local database file |
| [OpenPDF](https://github.com/LibrePDF/OpenPDF) | 1.3.30 | PDF export of the task-history report |
| [JUnit Jupiter](https://junit.org/junit5/) | 5.11.4 | Unit, service-flow, model, DAO, and UI smoke tests |
| [Git / GitHub](https://github.com/zrksyy/Homeschooling_Project) | — | Version control and project hosting |

Only the dependencies declared in `pom.xml` are listed; versions come directly from that file.

---

<a id="architecture"></a>

## Architecture

```mermaid
flowchart TB
    subgraph VIEW["View layer - id.edu.homeschool.view"]
        A["AuthScreen, MainFrame, AppShell and page classes"]
        D["view.design - Theme, Glass, reusable Swing components"]
        A --- D
    end
    subgraph SVC["Service layer - id.edu.homeschool.service"]
        B["AuthService, ConnectionService, LearningWorkspaceService, LearningService"]
    end
    subgraph DAO["DAO layer - id.edu.homeschool.dao"]
        C["Dao API, SqliteDao, TaskDao, TaskProgressDao"]
    end
    MODEL["Model layer - id.edu.homeschool.model"]
    DB[("SQLite - homeschooling.db")]
    A --> B
    B --> C
    C --> DB
    B -.-> MODEL
    C -.-> MODEL
```

| Layer | Responsibility | Representative classes |
| --- | --- | --- |
| Model | Domain entities, enums, and validation | `UserAccount`, `Siswa`, `Pengajar`, `LearningMaterial`, `LearningTask`, `Evaluation` |
| DAO | CRUD over SQLite with prepared statements; focused DAOs for search, history, and export data | `Dao<T>`, `SqliteDao<T>`, `ApplicationDaos`, `TaskDao`, `TaskProgressDao`, `DatabaseManager` |
| Service | Business rules, session handling, role and grant checks, progress calculations, CSV/PDF export | `AuthService`, `SessionRegistry`, `ConnectionService`, `LearningWorkspaceService`, `DemoDataService`, `TaskHistoryExporter` |
| View | Screens, navigation, forms, tables, and charts driven by the services | `MainFrame`, `AuthScreen`, `AppShell`, `DashboardPage`, `TaskHistoryPage`, `ProgressPage`, `EvaluationTrendChart` |
| Design system (`view.design`) | Shared visual tokens and reusable Swing components | `Theme`, `Glass`, `GlassPanel`, `GlassButton`, `DataTable<T>`, `FormDialog`, `Dialogs`, `AppLogo` |

`Main` wires the DAOs and services, seeds demo data when the stores are empty, and opens `MainFrame`. Inside an authenticated session, `AppShell` registers pages and calls `refresh()` on them through `AppShell.Refreshable` whenever the view changes.

---

<a id="class-diagram"></a>

## Class Diagram

Core classes per layer (not every class in the project), matching the code after the final refactoring:

```mermaid
classDiagram
    namespace model {
        class Pengguna { <<abstract>> }
        class Siswa
        class Pengajar
        class UserAccount
        class LearningItem { <<abstract>> }
        class LearningTask
        class LearningGoal
        class Subject
        class LearningMaterial
        class StudySession
        class Evaluation
        class TaskProgressEntry
    }
    namespace dao {
        class Dao~T~ { <<interface>> }
        class SqliteDao~T~
        class ApplicationDaos
        class DatabaseManager
        class TaskDao
        class TaskProgressDao
    }
    namespace service {
        class AuthService
        class SessionRegistry
        class ConnectionService
        class LearningWorkspaceService
        class LearningService
        class DemoDataService
        class TaskHistoryExporter
    }
    namespace view {
        class MainFrame
        class AuthScreen
        class AppShell
        class Workspace
        class LearningTablePage~T~ { <<abstract>> }
        class TaskPage
        class TaskHistoryPage
        class DashboardPage
        class ProgressPage
    }
    namespace view_design {
        class Theme
        class DataTable~T~
        class FormDialog
        class Dialogs
    }
    Pengguna <|-- Siswa
    Pengguna <|-- Pengajar
    LearningItem <|-- LearningTask
    LearningItem <|-- LearningGoal
    Dao~T~ <|.. SqliteDao~T~
    ApplicationDaos --> SqliteDao~T~
    ApplicationDaos --> DatabaseManager
    AuthService --> SessionRegistry
    ConnectionService --> SessionRegistry
    LearningWorkspaceService --> ApplicationDaos
    DemoDataService --> LearningWorkspaceService
    TaskHistoryExporter --> TaskProgressEntry
    MainFrame --> AuthScreen
    MainFrame --> AppShell
    AppShell --> Workspace
    LearningTablePage~T~ <|-- TaskPage
    TaskHistoryPage --> TaskHistoryExporter
    LearningTablePage~T~ --> DataTable~T~
    DashboardPage --> Workspace
    ProgressPage --> Workspace
```

---

<a id="database"></a>

## Database

| Aspect | Verified detail |
| --- | --- |
| Database name | `homeschooling.db` |
| Default location | `<user.home>/.homeschooling-learning-system/data/` |
| Initialization | `DatabaseManager` creates 19 tables and 13 explicit indexes with `CREATE TABLE IF NOT EXISTS` on startup |
| Connection settings | Per connection: `PRAGMA foreign_keys = ON`, `busy_timeout = 5000`, `synchronous = NORMAL`; `journal_mode = WAL` is set once during schema initialization |
| DAO implementation | Generic `SqliteDao<T>` with prepared statements and `INSERT … ON CONFLICT(id) DO UPDATE`; focused DAOs handle search and task history |
| Demo seed repair | `app_migrations` records the demo seed version (`demo-seed-v2-unique-plans`); the one-time repair only rewrites demo-marked records and never touches user data |
| Integrity | `CHECK` constraints on roles, statuses and actions; `UNIQUE` on email, invitation hashes and connection/grant pairs; `ON DELETE CASCADE` / `RESTRICT` foreign keys; indexes on frequently filtered columns |
| Transaction example | `TaskProgressDao.recordCompletion()` inserts a history row and updates `tasks.completed` in one `commit()`/`rollback()` transaction |

```mermaid
erDiagram
    ACCOUNTS ||--o{ TEACHER_INVITATIONS : "creates"
    TEACHER_INVITATIONS ||--o{ TEACHER_CONNECTION_REQUESTS : "used by"
    ACCOUNTS ||--o{ TEACHER_STUDENT_CONNECTIONS : "connected through"
    ACCOUNTS ||--o{ LEARNING_ACCESS_GRANTS : "referenced by"
    TASKS ||--o{ TASK_PROGRESS_HISTORY : "tracked by"
    ACCOUNTS ||--o{ TASK_PROGRESS_HISTORY : "recorded by"

    ACCOUNTS {
        TEXT id PK
        TEXT email UK
        TEXT password_hash
        TEXT role
        TEXT status
    }
    TEACHER_INVITATIONS {
        TEXT id PK
        TEXT teacher_account_id FK
        TEXT code_hash UK
        TEXT status
        TEXT expires_at
    }
    TEACHER_CONNECTION_REQUESTS {
        TEXT id PK
        TEXT student_account_id FK
        TEXT teacher_account_id FK
        TEXT invitation_id FK
        TEXT status
    }
    TEACHER_STUDENT_CONNECTIONS {
        TEXT id PK
        TEXT student_account_id FK
        TEXT teacher_account_id FK
        TEXT status
    }
    LEARNING_ACCESS_GRANTS {
        TEXT id PK
        TEXT resource_type
        TEXT resource_id
        TEXT teacher_account_id FK
        TEXT student_account_id FK
    }
    TASKS {
        TEXT id PK
        TEXT subject_id
        TEXT title
        INTEGER completed
    }
    TASK_PROGRESS_HISTORY {
        TEXT id PK
        TEXT task_id FK
        TEXT student_account_id FK
        TEXT action
        TEXT recorded_at
    }
```

The diagram shows the foreign keys that are actually declared in the schema. The older learning tables (`materials`, `study_sessions`, `tasks`, `evaluations`, `goals`) store `subject_id` and are indexed, but do not declare a SQL foreign key; subject integrity and record visibility are enforced in the service layer through `learning_access_grants` (unique on `(resource_type, resource_id)`). Demo markers live in `demo_accounts`, `demo_resources`, `seeded_students`, and `seeded_teachers`.

All 19 tables:

| Table | Purpose |
| --- | --- |
| `app_migrations` | Applied migration / demo-seed markers |
| `accounts` | Login accounts (email unique, PBKDF2 password hash, role, status) |
| `students` / `teachers` | Legacy local archive records shown read-only as *Arsip data lokal* |
| `subjects` | Subjects (*Mata pelajaran*) |
| `materials` | Learning materials per subject |
| `study_sessions` | Study schedule sessions |
| `tasks` | Tasks with due date and completion flag |
| `task_progress_history` | Append-only completion / void history (FK to `tasks` and `accounts`, cascade) |
| `goals` | Learning targets |
| `evaluations` | Scores and feedback |
| `teacher_invitations` | Hashed invitation codes |
| `teacher_connection_requests` | Student connection requests |
| `teacher_student_connections` | Approved teacher ↔ student connections |
| `learning_access_grants` | Which teacher/student pair owns each learning record |
| `demo_accounts` / `demo_resources` | Markers for demo-owned accounts and records |
| `seeded_students` / `seeded_teachers` | Markers for seeded archive records |

---

<a id="installation"></a>

## Installation

### Prerequisites

- JDK 21 (the compiler source/target level declared in `pom.xml`)
- No separate Maven installation required: `mvnw` / `mvnw.cmd` and `.mvn/wrapper/maven-wrapper.properties` are included and download Maven 3.9.16
- A graphical desktop environment for the Swing UI
- Optional: NetBeans with Maven support

### Build, test, and run

Windows (PowerShell):

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd exec:java
```

macOS / Linux:

```bash
./mvnw clean test
./mvnw exec:java
```

If Maven 3.9+ is already installed, `mvn clean test` and `mvn exec:java` are equivalent. The configured main class is `id.edu.homeschool.Main`.

### NetBeans

1. Choose **File > Open Project** and select the folder containing `pom.xml`.
2. Let NetBeans load the Maven project and its dependencies.
3. If needed, set the Java platform to JDK 21 under **Project Properties > Build > Compile**.
4. Run the project with `id.edu.homeschool.Main` as the main class.

On first launch, the application creates the data directory (`<user.home>/.homeschooling-learning-system/data/`) and seeds demo content. Demo credentials are shown on the login screen. **Release packaging is not done yet:** there is no distributable `.jar` + `lib/` bundle and the database does not yet live next to the application with a relative path; run it through Maven or NetBeans for now.

---

<a id="user-guide"></a>

## User Guide

UI labels below are the exact Indonesian labels shown in the application.

### 1. Register and sign in

1. On the login screen choose **Belum punya akun? Daftar**.
2. Fill **Nama lengkap**, **Email**, **Peran akun** (*Siswa* or *Pengajar*), **Jenjang pendidikan** (students only), **Kata sandi**, and **Ulangi kata sandi**, then choose **Daftar**. Passwords must be 12–128 characters with at least one letter and one digit.
3. Sign in with **Email** + **Kata sandi** → **Masuk**. Demo accounts are listed on the login screen for a quick look around. **Keluar** (top right) ends the session.

### 2. Connect teacher and student

1. Teacher: open **Undangan** → **Buat kode undangan** and share the code (valid 7 days; **Cabut kode** revokes it).
2. Student: open **Koneksi pengajar**, enter the code, and choose **Kirim permintaan**.
3. Teacher: open **Permintaan siswa** → **Setujui** or **Tolak**. After approval the teacher picks the student in the **Siswa:** selector at the top; all learning pages then show that student's records.
4. Either side can end the link (**Akhiri koneksi**); learning records are kept.

### 3. Subjects and materials

- **Mata pelajaran**: **Tambah** / **Ubah** / **Hapus** subjects; **Lihat materi** jumps to its materials.
- **Materi**: **Tambah** / **Ubah** / **Hapus** materials (objectives, content, examples, exercises, answer key); **Lihat materi** opens the readable detail. Search filters as you type.

### 4. Tasks: CRUD, completion, and void

1. Teacher: **Tugas** → **Tambah** (title, subject, instructions, due date), **Ubah**, or **Hapus**.
2. Student: select a task → **Tandai selesai**. The status change and its history row are written in one database transaction.
3. To undo (void): student opens **Riwayat tugas**, selects the completion row, and chooses **Batalkan penyelesaian**. The task returns to unfinished and a *Dibatalkan* history entry is appended; the summary card **Penyelesaian dibatalkan** counts these.

### 5. Schedule, goals, and evaluations

- **Jadwal belajar**: **Tambah** / **Ubah** / **Hapus** study sessions (date, start time, duration in minutes, notes).
- **Target belajar**: teacher sets targets with **Tambah** and marks them with **Tandai tercapai** / **Batalkan tanda tercapai**.
- **Evaluasi**: **Tambah** scores (score, maximum, date, feedback); the trend chart and percentage badges update from the stored rows.

### 6. History, search, and CSV/PDF reports

1. **Riwayat tugas** lists every completion/void with time, task, subject, action, note, and student.
2. Type in **Cari** for live search, and/or set **Dari** / **Sampai** (`YYYY-MM-DD`) to filter by date; the summary cards follow the same filter.
3. **Ekspor CSV** or **Ekspor PDF** saves exactly the filtered rows (default file name `riwayat-tugas-<date>.csv/.pdf`, with an overwrite confirmation).

### 7. Dashboard, progress, theme, and password

- **Dasbor** summarises subjects, sessions, overdue tasks, goals, and average score; **Laporan progres** shows the narrative report and per-subject breakdown.
- **Mode terang** / **Mode gelap** (top bar) switches the theme immediately and is remembered.
- **Profil saya** → **Ubah profil** edits name/education; **Ubah kata sandi** asks for **Kata sandi saat ini**, **Kata sandi baru**, and **Ulangi kata sandi baru**.

---

<a id="testing"></a>

## Testing

The suite uses **JUnit Jupiter 5.11.4** with **Maven Surefire 3.5.4**. The source defines **23 test classes and 93 `@Test` methods** (five legacy JSON-migration tests were removed together with the legacy code they covered).

| Area | What is covered |
| --- | --- |
| Models | Validation, percentage calculation, polymorphic status labels, role contracts |
| DAOs | SQLite persistence across reopen, migration markers, generic CRUD, transactional completion/void |
| Authentication | Registration, login/logout, hashing, duplicate email, weak passwords, disabled accounts, profile and password changes |
| Connections | Invitation hashing and expiry, request/approval flows, rejection and resubmission, role and ownership checks |
| Learning workspace | Teacher create/edit/delete, student visibility and grants, legacy-record isolation, progress reports, activity feed |
| Live search | SQL `LIKE` search over tasks and history, empty-keyword behavior, rollback on failed updates, typing-driven UI filtering |
| UI and charts | Shell menus and role-filtered pages, table refresh, trend/duration aggregation, task and goal summaries |

Run the suite with `./mvnw clean test` (macOS/Linux) or `.\mvnw.cmd clean test` (Windows).

The final-practicum revision was verified with a full clean run on JDK 21: **93 tests run, 0 failures, 0 errors, 0 skipped, no compiler warnings — `BUILD SUCCESS`**.

---

<a id="oop-concepts"></a>

## OOP Concepts

| Concept | Implementation in this project |
| --- | --- |
| Encapsulation | `UserAccount` and `Pengguna` keep fields private and validate email, status, role, and password-hash format in setters; `Evaluation` validates score and maximum as a pair |
| Inheritance | `Siswa` and `Pengajar` extend the abstract `Pengguna`; `LearningTask` and `LearningGoal` extend the abstract `LearningItem`; pages extend `LearningTablePage<T>` |
| Polymorphism | `getRoleLabel()` is implemented differently by `Siswa` and `Pengajar`; `getStatusLabel()` differs between tasks and goals; pages implement `AppShell.Refreshable.refresh()` so the shell updates them uniformly |
| Abstraction | Services depend on the `Dao<T>` interface (`SqliteDao<T>` implements it); `DataTable<T>` accepts loaders and mappers without knowing where data comes from |

Authorization is explicit rather than implicit: `ConnectionService` and `LearningWorkspaceService` resolve the active account from a `SessionRegistry` token and verify role, `ACTIVE` connection, and ownership grant before mutating records.

---

<a id="limitations"></a>

## Limitations

- Local desktop prototype only: no server, remote access, or cross-device synchronization.
- Sessions live in memory and disappear when the application closes.
- The SQLite database is not encrypted; there is no extra filesystem access control beyond the operating system.
- Teacher registration is self-service; there is no identity verification or administrator approval.
- Legacy records without a learning access grant stay invisible and are not migrated automatically.
- The glass effect is painted with translucent layers and gradients; Swing does not provide a reliable backdrop blur.
- No installer is provided, and a JDK 21 plus a graphical environment are required to build and run.
- No license file is present in the repository, so reuse terms are not specified.

### Future improvements

- Replace the painted gradient approximation of the frost with a real backdrop blur when the platform supports it.
- **Release packaging (planned, not done yet):** a distributable `.jar` with a `lib/` folder and a clean SQLite database addressed by a relative path next to the application.
- Add installer packages and update checks.
- Add encrypted storage for sessions and the local database.

---

<a id="project-information"></a>

## Project Information

| Item | Value |
| --- | --- |
| Repository | [zrksyy/Homeschooling_Project](https://github.com/zrksyy/Homeschooling_Project) |
| Owner | [zrksyy](https://github.com/zrksyy) |
| Primary language | Java |
| Default branch | `main` |
| License | Not specified |
| Documentation | Original Indonesian notes are retained in `DOKUMENTASI_PENJELASAN_PROYEK_UTS.md`, `LAPORAN_LIVE_SEARCH_DAN_RIWAYAT_TUGAS.md`, and `UTS-CLASS-GUIDE.md` |
| Screenshot generator | `tools/UiShowcase.java` |

---

<div align="center">

<p><strong>HOMESCHOOLING</strong> — Organize Learning. Track Progress. Grow Together.</p>

<p><a href="#top">Back to top ↑</a></p>

</div>
