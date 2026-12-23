package id.edu.homeschool.service;

import id.edu.homeschool.model.AccountRole;
import id.edu.homeschool.model.Evaluation;
import id.edu.homeschool.model.LearningAccessGrant;
import id.edu.homeschool.model.LearningGoal;
import id.edu.homeschool.model.LearningMaterial;
import id.edu.homeschool.model.LearningTask;
import id.edu.homeschool.model.StudySession;
import id.edu.homeschool.model.Subject;
import id.edu.homeschool.model.TaskProgressEntry;
import id.edu.homeschool.model.UserAccount;
import id.edu.homeschool.repository.ApplicationRepositories;
import id.edu.homeschool.repository.Repository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.nio.file.Path;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;

/**
 * Session-scoped facade for learning records. Every read and write is checked against the
 * signed-in account and against the ownership grant that links a record to a student.
 */
public final class LearningWorkspaceService {
    public static final String TYPE_SUBJECT = "subject";
    public static final String TYPE_MATERIAL = "material";
    public static final String TYPE_TASK = "task";
    public static final String TYPE_SESSION = "session";
    public static final String TYPE_EVALUATION = "evaluation";
    public static final String TYPE_GOAL = "goal";

    private final ApplicationRepositories repos;
    private final SessionRegistry sessions;

    public LearningWorkspaceService(ApplicationRepositories repos, SessionRegistry sessions) {
        this.repos = Objects.requireNonNull(repos);
        this.sessions = Objects.requireNonNull(sessions);
    }

    public List<AccountSummary> connectedStudents(String token) {
        UserAccount teacher = require(token, AccountRole.PENGAJAR);
        return repos.connections().findAll().stream()
                .filter(c -> c.getStatus() == id.edu.homeschool.model.ConnectionStatus.ACTIVE
                        && c.getTeacherAccountId().equals(teacher.getId()))
                .map(id.edu.homeschool.model.TeacherStudentConnection::getStudentAccountId).distinct()
                .map(id -> repos.accounts().findById(id).orElse(null))
                .filter(Objects::nonNull)
                .filter(a -> a.getRole() == AccountRole.SISWA
                        && a.getStatus() == id.edu.homeschool.model.AccountStatus.ACTIVE)
                .map(a -> new AccountSummary(a.getId(), a.getName(), a.getEmail(), a.getRole(), a.getEducationLevel()))
                .toList();
    }

    public List<Subject> subjects(String token, String studentId) {
        return list(token, studentId, TYPE_SUBJECT, repos.subjects());
    }
    public List<LearningMaterial> materials(String token, String studentId) {
        return list(token, studentId, TYPE_MATERIAL, repos.materials());
    }
    public List<LearningTask> tasks(String token, String studentId) {
        return list(token, studentId, TYPE_TASK, repos.tasks());
    }
    public List<StudySession> sessions(String token, String studentId) {
        return list(token, studentId, TYPE_SESSION, repos.sessions());
    }
    public List<Evaluation> evaluations(String token, String studentId) {
        return list(token, studentId, TYPE_EVALUATION, repos.evaluations());
    }
    public List<LearningGoal> goals(String token, String studentId) {
        return list(token, studentId, TYPE_GOAL, repos.goals());
    }

    /**
     * Live search for the task table. An empty keyword returns the same rows as
     * {@link #tasks(String, String)}, so clearing the search field restores the whole list.
     */
    public List<LearningTask> searchTasks(String token, String studentId, String keyword) {
        if (keyword == null || keyword.isBlank()) return tasks(token, studentId);
        UserAccount actor = requireStudentScope(token, studentId);
        String teacherFilter = actor.getRole() == AccountRole.PENGAJAR ? actor.getId() : null;
        return repos.taskSearch().searchForStudent(studentId, teacherFilter, keyword);
    }

    /** History rows of one student, newest first. */
    public List<TaskProgressEntry> taskHistory(String token, String studentId) {
        return taskHistory(token, studentId, null, null, null);
    }

    /**
     * Live search over the task progress history. SQLite performs the LIKE query inside the DAO;
     * the service only checks that the active account may read the student's data.
     */
    public List<TaskProgressEntry> searchTaskHistory(String token, String studentId, String keyword) {
        return taskHistory(token, studentId, keyword, null, null);
    }

    /**
     * History rows filtered by an optional keyword and an optional date range. Both limits are
     * inclusive days; {@code from} and {@code to} may be null.
     */
    public List<TaskProgressEntry> taskHistory(String token, String studentId, String keyword,
            java.time.LocalDate from, java.time.LocalDate to) {
        DateRange.check(from, to);
        UserAccount actor = requireStudentScope(token, studentId);
        String teacherFilter = actor.getRole() == AccountRole.PENGAJAR ? actor.getId() : null;
        return repos.taskProgress().findHistory(studentId, teacherFilter, keyword,
                DateRange.start(from), DateRange.endExclusive(to));
    }

    /** COUNT and SUM totals for the summary bar, computed with the same filter as the history list. */
    public id.edu.homeschool.model.TaskHistorySummary taskHistorySummary(String token, String studentId,
            String keyword, java.time.LocalDate from, java.time.LocalDate to) {
        DateRange.check(from, to);
        UserAccount actor = requireStudentScope(token, studentId);
        String teacherFilter = actor.getRole() == AccountRole.PENGAJAR ? actor.getId() : null;
        return repos.taskProgress().summaryHistory(studentId, teacherFilter, keyword,
                DateRange.start(from), DateRange.endExclusive(to));
    }

    /**
     * Writes the rows that the history page shows (same keyword and date range) to a CSV or PDF file.
     * The rows and the summary are read through this service, so the file always matches the screen.
     */
    public Path exportTaskHistory(String token, String studentId, String keyword, java.time.LocalDate from,
            java.time.LocalDate to, Path target, TaskHistoryExporter.Format format) throws IOException {
        Objects.requireNonNull(target, "Lokasi berkas wajib dipilih.");
        List<TaskProgressEntry> rows = taskHistory(token, studentId, keyword, from, to);
        id.edu.homeschool.model.TaskHistorySummary summary =
                taskHistorySummary(token, studentId, keyword, from, to);
        String range = DateRange.describe(from, to)
                + (keyword == null || keyword.isBlank() ? "" : "   |   Pencarian: " + keyword.trim());
        TaskHistoryExporter.write(target, format, "Riwayat tugas", range, rows, summary);
        return target;
    }

    /**
     * Cancels a completed task (a return). Only the student who owns the task may do it, and the DAO
     * performs the history insert and the task update in one transaction.
     */
    public TaskProgressEntry voidTaskCompletion(String token, String historyId) {
        UserAccount student = require(token, AccountRole.SISWA);
        if (historyId == null || historyId.isBlank()) throw new IllegalArgumentException("Riwayat tidak ditemukan.");
        return repos.taskProgress().voidCompletion(historyId, student.getId());
    }

    public Subject saveSubject(String token, String studentId, Subject value) {
        requireValue(value, "Mata pelajaran");
        return save(token, studentId, TYPE_SUBJECT, value.getId(), repos.subjects(), value);
    }
    public LearningMaterial saveMaterial(String token, String studentId, LearningMaterial value) {
        requireValue(value, "Materi");
        requireSubject(token, studentId, value.getSubjectId());
        return save(token, studentId, TYPE_MATERIAL, value.getId(), repos.materials(), value);
    }
    public LearningTask saveTask(String token, String studentId, LearningTask value) {
        requireValue(value, "Tugas");
        requireSubject(token, studentId, value.getSubjectId());
        return save(token, studentId, TYPE_TASK, value.getId(), repos.tasks(), value);
    }
    public StudySession saveSession(String token, String studentId, StudySession value) {
        requireValue(value, "Jadwal belajar");
        // Authorise first; only then stamp the owner ids, so a rejected save never
        // mutates the caller's object into looking like it belongs to someone else.
        UserAccount teacher = requireTeacherForStudent(token, studentId);
        requireSubject(token, studentId, value.getSubjectId());
        value.setStudentId(studentId);
        value.setTeacherId(teacher.getId());
        return save(token, studentId, TYPE_SESSION, value.getId(), repos.sessions(), value);
    }
    public Evaluation saveEvaluation(String token, String studentId, Evaluation value) {
        requireValue(value, "Evaluasi");
        requireSubject(token, studentId, value.getSubjectId());
        return save(token, studentId, TYPE_EVALUATION, value.getId(), repos.evaluations(), value);
    }
    public LearningGoal saveGoal(String token, String studentId, LearningGoal value) {
        requireValue(value, "Target belajar");
        return save(token, studentId, TYPE_GOAL, value.getId(), repos.goals(), value);
    }

    private static void requireValue(Object value, String label) {
        if (value == null) throw new IllegalArgumentException(label + " wajib diisi.");
    }

    /** A student may only flip the completion flag of a task that belongs to them. */
    public void setTaskCompleted(String token, String taskId, boolean completed) {
        if (taskId == null || taskId.isBlank()) throw new IllegalArgumentException("Tugas tidak ditemukan.");
        UserAccount student = require(token, AccountRole.SISWA);
        LearningTask task = repos.tasks().findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Tugas tidak ditemukan."));
        LearningAccessGrant grant = grants().stream()
                .filter(g -> TYPE_TASK.equals(g.getResourceType()) && taskId.equals(g.getResourceId()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Tugas tidak ditemukan."));
        if (!student.getId().equals(grant.getStudentAccountId())) throw denied();
        // The DAO writes the history row and the task flag in one SQLite transaction.
        repos.taskProgress().recordCompletion(task.getId(), student.getId(), completed,
                completed ? "Siswa menandai tugas selesai." : "Siswa membuka kembali tugas.");
    }

    /** A teacher may only flip the achievement flag of a goal that belongs to their student. */
    public void setGoalAchieved(String token, String goalId, boolean achieved) {
        if (goalId == null || goalId.isBlank()) throw new IllegalArgumentException("Target tidak ditemukan.");
        LearningGoal goal = repos.goals().findById(goalId)
                .orElseThrow(() -> new IllegalArgumentException("Target tidak ditemukan."));
        LearningAccessGrant grant = grants().stream()
                .filter(g -> TYPE_GOAL.equals(g.getResourceType()) && goalId.equals(g.getResourceId()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Target tidak ditemukan."));
        UserAccount teacher = requireTeacherForStudent(token, grant.getStudentAccountId());
        // Being connected to the student is not enough: the goal must be this teacher's own,
        // exactly as save() and delete() already required. Without this a second active
        // teacher could flip another teacher's goal.
        if (!teacher.getId().equals(grant.getTeacherAccountId())) throw denied();
        goal.setAchieved(achieved);
        repos.goals().save(goal);
    }

    public boolean delete(String token, String studentId, String type, String id) {
        if (type == null || type.isBlank() || id == null || id.isBlank()) {
            throw new IllegalArgumentException("Data tidak ditemukan.");
        }
        UserAccount actor = requireTeacherForStudent(token, studentId);
        LearningAccessGrant grant = grants().stream()
                .filter(g -> type.equals(g.getResourceType()) && id.equals(g.getResourceId()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Data tidak ditemukan."));
        if (!actor.getId().equals(grant.getTeacherAccountId()) || !studentId.equals(grant.getStudentAccountId())) throw denied();
        if (TYPE_SUBJECT.equals(type)) {
            boolean referenced = repos.materials().findAll().stream().anyMatch(x -> x.getSubjectId().equals(id))
                    || repos.tasks().findAll().stream().anyMatch(x -> x.getSubjectId().equals(id))
                    || repos.sessions().findAll().stream().anyMatch(x -> x.getSubjectId().equals(id))
                    || repos.evaluations().findAll().stream().anyMatch(x -> x.getSubjectId().equals(id));
            if (referenced) throw new IllegalStateException("Mata pelajaran masih dipakai oleh materi, jadwal, tugas, atau evaluasi.");
        }
        // Record and grant are removed in one transaction; a failed grant delete used to
        // leave a grant pointing at a record that no longer exists.
        return switch (type) {
            case TYPE_SUBJECT -> repos.deleteRecordAndGrant(repos.subjects(), id, grant.getId());
            case TYPE_MATERIAL -> repos.deleteRecordAndGrant(repos.materials(), id, grant.getId());
            case TYPE_TASK -> repos.deleteRecordAndGrant(repos.tasks(), id, grant.getId());
            case TYPE_SESSION -> repos.deleteRecordAndGrant(repos.sessions(), id, grant.getId());
            case TYPE_EVALUATION -> repos.deleteRecordAndGrant(repos.evaluations(), id, grant.getId());
            case TYPE_GOAL -> repos.deleteRecordAndGrant(repos.goals(), id, grant.getId());
            default -> throw new IllegalArgumentException("Jenis data tidak didukung.");
        };
    }

    /**
     * Builds a chronological feed of the learning activity of one student. The dashboard uses it
     * so the "recent activity" list always reflects the records that are really stored.
     */
    public List<ActivityEntry> recentActivity(String token, String studentId, int limit) {
        return activity(loadStudentData(token, studentId), limit);
    }

    private static List<ActivityEntry> activity(StudentData data, int limit) {
        Map<String, String> subjectNames = new LinkedHashMap<>();
        data.subjects().forEach(subject -> subjectNames.put(subject.getId(), subject.getName()));
        List<ActivityEntry> entries = new ArrayList<>();

        for (StudySession session : data.sessions()) {
            entries.add(new ActivityEntry(session.getDate().atTime(session.getStartTime()), "Jadwal",
                    "Sesi " + subjectNames.getOrDefault(session.getSubjectId(), "Mata pelajaran"),
                    session.getStartTime() + " · " + session.getDurationMinutes() + " menit"
                            + (session.getNotes().isBlank() ? "" : " · " + session.getNotes()),
                    session.getDate().isBefore(LocalDate.now()) ? "Selesai" : "Terjadwal"));
        }
        for (LearningTask task : data.tasks()) {
            entries.add(new ActivityEntry(task.getDueDate().atStartOfDay(), "Tugas", task.getTitle(),
                    subjectNames.getOrDefault(task.getSubjectId(), "Mata pelajaran")
                            + " · tenggat " + task.getDueDate(),
                    task.getStatusLabel()));
        }
        for (Evaluation evaluation : data.evaluations()) {
            entries.add(new ActivityEntry(evaluation.getDate().atStartOfDay(), "Evaluasi",
                    "Penilaian " + subjectNames.getOrDefault(evaluation.getSubjectId(), "Mata pelajaran"),
                    String.format(java.util.Locale.ROOT, "%.1f / %.1f · %s", evaluation.getScore(),
                            evaluation.getMaximumScore(),
                            evaluation.getNotes().isBlank() ? "tanpa catatan" : evaluation.getNotes()),
                    String.format(java.util.Locale.ROOT, "%.0f%%", evaluation.getPercentage())));
        }
        for (LearningGoal goal : data.goals()) {
            entries.add(new ActivityEntry(goal.getTargetDate().atStartOfDay(), "Target", goal.getDescription(),
                    "Tanggal target " + goal.getTargetDate(), goal.getStatusLabel()));
        }

        entries.sort(java.util.Comparator.comparing(ActivityEntry::when).reversed());
        int size = Math.max(1, limit);
        return entries.size() <= size ? List.copyOf(entries) : List.copyOf(entries.subList(0, size));
    }

    /**
     * Everything the dashboard shows, read with one authorisation check and one scan of the
     * grants instead of five separate service calls that each repeated that work.
     */
    public DashboardData dashboard(String token, String studentId, int listLimit, int activityLimit) {
        StudentData data = loadStudentData(token, studentId);
        LocalDate today = LocalDate.now();
        java.time.LocalTime now = java.time.LocalTime.now();
        List<StudySession> upcoming = data.sessions().stream()
                .filter(session -> session.getDate().isAfter(today)
                        || (session.getDate().equals(today) && !session.getStartTime().isBefore(now)))
                .sorted(java.util.Comparator.comparing(StudySession::getDate).thenComparing(StudySession::getStartTime))
                .limit(listLimit).toList();
        List<LearningTask> pending = data.tasks().stream()
                .filter(task -> !task.isCompleted())
                .sorted(java.util.Comparator.comparing(LearningTask::getDueDate))
                .limit(listLimit).toList();
        Map<String, String> names = new LinkedHashMap<>();
        data.subjects().forEach(subject -> names.put(subject.getId(), subject.getName()));
        return new DashboardData(progress(data), upcoming, pending, activity(data, activityLimit),
                java.util.Collections.unmodifiableMap(names));
    }

    /** Subject id to name for the pages that show a subject column; one read instead of one per row. */
    public Map<String, String> subjectNames(String token, String studentId) {
        Map<String, String> names = new LinkedHashMap<>();
        subjects(token, studentId).forEach(subject -> names.put(subject.getId(), subject.getName()));
        return java.util.Collections.unmodifiableMap(names);
    }

    /** The students connected to the signed-in teacher together with their learning figures. */
    public List<PersonSummary> studentSummaries(String token) {
        List<PersonSummary> summaries = new ArrayList<>();
        for (AccountSummary student : connectedStudents(token)) {
            ProgressReport report = progress(token, student.id());
            summaries.add(new PersonSummary(student.id(), student.name(), student.email(), student.role(),
                    student.educationLevel(), report.subjectCount(), report.materialCount(), report.taskCount(),
                    report.completedTaskCount(), report.evaluationCount(), report.averagePercent()));
        }
        return summaries;
    }

    /** The teachers connected to the signed-in student together with the shared learning figures. */
    public List<PersonSummary> teacherSummaries(String token) {
        UserAccount student = require(token, AccountRole.SISWA);
        ProgressReport report = progress(token, student.getId());
        List<PersonSummary> summaries = new ArrayList<>();
        List<LearningAccessGrant> allGrants = grants();
        for (id.edu.homeschool.model.TeacherStudentConnection link : repos.connections().findAll()) {
            if (!student.getId().equals(link.getStudentAccountId())
                    || link.getStatus() != id.edu.homeschool.model.ConnectionStatus.ACTIVE) continue;
            UserAccount teacher = repos.accounts().findById(link.getTeacherAccountId()).orElse(null);
            if (teacher == null || teacher.getRole() != AccountRole.PENGAJAR
                    || teacher.getStatus() != id.edu.homeschool.model.AccountStatus.ACTIVE) continue;
            int shared = (int) allGrants.stream()
                    .filter(grant -> grant.getTeacherAccountId().equals(teacher.getId())
                            && grant.getStudentAccountId().equals(student.getId())
                            && TYPE_SUBJECT.equals(grant.getResourceType()))
                    .count();
            summaries.add(new PersonSummary(teacher.getId(), teacher.getName(), teacher.getEmail(), teacher.getRole(),
                    teacher.getEducationLevel(), shared, report.materialCount(), report.taskCount(),
                    report.completedTaskCount(), report.evaluationCount(), report.averagePercent()));
        }
        return summaries;
    }

    /**
     * The student a learning record belongs to. Teachers may only ask about records they own and
     * students may only ask about their own records.
     */
    public String targetStudentName(String token, String resourceType, String resourceId) {
        if (resourceType == null || resourceType.isBlank() || resourceId == null || resourceId.isBlank()) {
            throw new IllegalArgumentException("Data tidak ditemukan.");
        }
        UserAccount actor = sessions.requireAccount(token);
        LearningAccessGrant grant = grants().stream()
                .filter(g -> resourceType.equals(g.getResourceType()) && resourceId.equals(g.getResourceId()))
                .findFirst().orElse(null);
        if (grant == null) return "—";
        if (actor.getRole() == AccountRole.SISWA && !actor.getId().equals(grant.getStudentAccountId())) throw denied();
        if (actor.getRole() == AccountRole.PENGAJAR) {
            if (!actor.getId().equals(grant.getTeacherAccountId())) throw denied();
            // Owning an old grant is not enough once the connection has ended.
            requireConnectedStudent(actor, grant.getStudentAccountId());
        }
        return repos.accounts().findById(grant.getStudentAccountId())
                .map(UserAccount::getName).orElse("Siswa tidak tersedia");
    }

    /** Builds the progress report for one student from the records the caller is allowed to see. */
    public ProgressReport progress(String token, String studentId) {
        return progress(loadStudentData(token, studentId));
    }

    private static ProgressReport progress(StudentData data) {
        List<Subject> subjectList = data.subjects();
        List<LearningTask> taskList = data.tasks();
        List<LearningGoal> goalList = data.goals();
        List<Evaluation> evaluationList = data.evaluations();
        List<LearningMaterial> materialList = data.materials();
        List<StudySession> sessionList = data.sessions();
        LocalDate today = LocalDate.now();

        Map<String, String> subjectNames = new LinkedHashMap<>();
        subjectList.forEach(subject -> subjectNames.put(subject.getId(), subject.getName()));

        List<ProgressReport.SubjectProgress> perSubject = new ArrayList<>();
        for (Subject subject : subjectList) {
            List<LearningTask> subjectTasks = taskList.stream().filter(t -> subject.getId().equals(t.getSubjectId())).toList();
            List<Evaluation> subjectEvaluations = evaluationList.stream().filter(e -> subject.getId().equals(e.getSubjectId())).toList();
            perSubject.add(new ProgressReport.SubjectProgress(
                    subject.getId(), subject.getName(),
                    subjectTasks.size(), (int) subjectTasks.stream().filter(LearningTask::isCompleted).count(),
                    subjectEvaluations.size(),
                    subjectEvaluations.stream().mapToDouble(Evaluation::getPercentage).average().orElse(0)));
        }

        return new ProgressReport(
                subjectList.size(), materialList.size(), sessionList.size(),
                taskList.size(), (int) taskList.stream().filter(LearningTask::isCompleted).count(),
                (int) taskList.stream().filter(t -> t.isOverdue(today)).count(),
                goalList.size(), (int) goalList.stream().filter(LearningGoal::isAchieved).count(),
                evaluationList.size(),
                evaluationList.stream().mapToDouble(Evaluation::getPercentage).average().orElse(0),
                (int) perSubject.stream().filter(subject -> subject.evaluationCount() > 0).count(),
                perSubject);
    }

    private <T> List<T> list(String token, String studentId, String type, Repository<T> repository) {
        UserAccount actor = requireStudentScope(token, studentId);
        return granted(actor, studentId, type, repository);
    }

    /**
     * Records granted to the student (and, for a teacher, granted by that teacher), resolved by
     * an INNER JOIN in SQLite. The previous implementation loaded the whole table for every
     * student and filtered in Java, so page cost grew with total application data and one
     * corrupt row of another student could break a legitimate list.
     */
    private <T> List<T> granted(UserAccount actor, String studentId, String type, Repository<T> repository) {
        String teacherFilter = actor.getRole() == AccountRole.PENGAJAR ? actor.getId() : null;
        if (repository instanceof id.edu.homeschool.repository.SqliteRepository<T> sqlite) {
            return List.copyOf(sqlite.findGranted(type, studentId, teacherFilter));
        }
        java.util.Set<String> allowed = new java.util.HashSet<>();
        for (LearningAccessGrant grant : grants()) {
            if (type.equals(grant.getResourceType())
                    && studentId.equals(grant.getStudentAccountId())
                    && (teacherFilter == null || grant.getTeacherAccountId().equals(teacherFilter))) {
                allowed.add(grant.getResourceId());
            }
        }
        if (allowed.isEmpty()) return List.of();
        return repository.findAll().stream()
                .filter(value -> allowed.contains(idOf(value)))
                .toList();
    }

    private static String idOf(Object value) {
        if (value instanceof Subject subject) return subject.getId();
        if (value instanceof LearningMaterial material) return material.getId();
        if (value instanceof LearningTask task) return task.getId();
        if (value instanceof StudySession session) return session.getId();
        if (value instanceof Evaluation evaluation) return evaluation.getId();
        if (value instanceof LearningGoal goal) return goal.getId();
        return null;
    }

    /** Every record kind of one student, read with a single authorisation check. */
    private record StudentData(List<Subject> subjects, List<LearningMaterial> materials, List<LearningTask> tasks,
            List<StudySession> sessions, List<Evaluation> evaluations, List<LearningGoal> goals) { }

    private StudentData loadStudentData(String token, String studentId) {
        UserAccount actor = requireStudentScope(token, studentId);
        return new StudentData(
                granted(actor, studentId, TYPE_SUBJECT, repos.subjects()),
                granted(actor, studentId, TYPE_MATERIAL, repos.materials()),
                granted(actor, studentId, TYPE_TASK, repos.tasks()),
                granted(actor, studentId, TYPE_SESSION, repos.sessions()),
                granted(actor, studentId, TYPE_EVALUATION, repos.evaluations()),
                granted(actor, studentId, TYPE_GOAL, repos.goals()));
    }

    /**
     * Allows a student to read their own data and a teacher to read a connected student. The
     * same guard is used by the list queries and by the live search endpoints.
     */
    private UserAccount requireStudentScope(String token, String studentId) {
        UserAccount actor = sessions.requireAccount(token);
        if (actor.getRole() == AccountRole.PENGAJAR) {
            requireConnectedStudent(actor, studentId);
        } else if (actor.getRole() != AccountRole.SISWA || !actor.getId().equals(studentId)) {
            throw denied();
        }
        return actor;
    }

    private <T> T save(String token, String studentId, String type, String id,
            Repository<T> repository, T value) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Data wajib diisi.");
        UserAccount teacher = requireTeacherForStudent(token, studentId);
        boolean recordExists = repository.findById(id).isPresent();
        LearningAccessGrant existing = grants().stream()
                .filter(g -> type.equals(g.getResourceType()) && id.equals(g.getResourceId()))
                .findFirst().orElse(null);
        if (existing == null && recordExists) {
            throw new SecurityException("ID data tersebut sudah digunakan oleh data lama dan tidak dapat ditautkan otomatis.");
        }
        if (existing != null && (!existing.getTeacherAccountId().equals(teacher.getId())
                || !existing.getStudentAccountId().equals(studentId))) {
            throw denied();
        }
        // One transaction for record + grant: a failed grant write can no longer leave an
        // orphan record that this same method then rejects forever as an already-used id.
        LearningAccessGrant grant = existing == null
                ? new LearningAccessGrant(type, id, teacher.getId(), studentId) : null;
        return repos.saveRecordAndGrant(repository, value, grant);
    }

    private void requireSubject(String token, String studentId, String subjectId) {
        if (subjects(token, studentId).stream().noneMatch(s -> s.getId().equals(subjectId))) {
            throw new IllegalArgumentException("Mata pelajaran belum terdaftar untuk siswa ini.");
        }
    }

    private UserAccount requireTeacherForStudent(String token, String studentId) {
        UserAccount teacher = require(token, AccountRole.PENGAJAR);
        requireConnectedStudent(teacher, studentId);
        return teacher;
    }

    /** The teacher must have an active connection with the student. */
    private void requireConnectedStudent(UserAccount teacher, String studentId) {
        if (studentId == null || studentId.isBlank()) throw denied();
        boolean active = repos.connections().findAll().stream().anyMatch(c ->
                c.getStatus() == id.edu.homeschool.model.ConnectionStatus.ACTIVE
                && c.getTeacherAccountId().equals(teacher.getId()) && c.getStudentAccountId().equals(studentId));
        if (!active) throw denied();
        // An ACTIVE connection row alone is not enough when the student account was disabled
        // or is not a student account at all.
        UserAccount student = repos.accounts().findById(studentId).orElse(null);
        if (student == null || student.getRole() != AccountRole.SISWA
                || student.getStatus() != id.edu.homeschool.model.AccountStatus.ACTIVE) {
            throw denied();
        }
    }

    private UserAccount require(String token, AccountRole role) {
        UserAccount actor = sessions.requireAccount(token);
        if (actor.getRole() != role) throw denied();
        return actor;
    }

    private List<LearningAccessGrant> grants() { return repos.learningAccessGrants().findAll(); }

    private static SecurityException denied() { return new SecurityException("Anda tidak memiliki akses untuk data ini."); }
}
