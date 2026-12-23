package id.edu.homeschool.repository;

import id.edu.homeschool.model.TaskProgressAction;
import id.edu.homeschool.model.TaskHistorySummary;
import id.edu.homeschool.model.TaskProgressEntry;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * DAO for the task progress history table. Besides the usual read and search queries it owns
 * the transactional write used when a student changes a task status: the history row is inserted
 * and the master task row is updated on the same connection, then committed or rolled back
 * together so one change can never leave half-written data behind.
 */
public final class TaskProgressDao {
    private final DatabaseManager database;

    public TaskProgressDao(DatabaseManager database) {
        this.database = Objects.requireNonNull(database);
    }

    /** All history rows of one student, newest first. */
    public List<TaskProgressEntry> findByStudent(String studentAccountId) {
        return query(studentAccountId, null, null, null, null);
    }

    /** History rows of a student, limited to tasks shared by one teacher. */
    public List<TaskProgressEntry> findByStudent(String studentAccountId, String teacherAccountId) {
        return query(studentAccountId, teacherAccountId, null, null, null);
    }

    /**
     * History rows of one student whose task title, subject or note contains the keyword.
     * The comparison is done by SQLite with a LIKE query, not in Java.
     */
    public List<TaskProgressEntry> searchByStudent(String studentAccountId, String keyword) {
        return query(studentAccountId, null, keyword, null, null);
    }

    /** Live search over the history rows of tasks shared by one teacher. */
    public List<TaskProgressEntry> searchByStudent(String studentAccountId, String teacherAccountId,
            String keyword) {
        return query(studentAccountId, teacherAccountId, keyword, null, null);
    }

    /**
     * The FROM clause shared by the list and the summary. Every master table is an INNER JOIN, so a
     * row is only returned when its task, subject, student account and access grant all exist, and
     * the names shown in the table always come from those master tables instead of raw IDs.
     */
    private static final String FROM_HISTORY = """
            FROM task_progress_history h
            INNER JOIN tasks t ON t.id = h.task_id
            INNER JOIN subjects s ON s.id = t.subject_id
            INNER JOIN accounts a ON a.id = h.student_account_id
            INNER JOIN learning_access_grants g
              ON g.resource_type = 'task' AND g.resource_id = t.id
             AND g.student_account_id = h.student_account_id
            WHERE h.student_account_id = ?
            """;

    /** Appends the optional teacher and keyword conditions; they are bound by {@link #bindFilter}. */
    private static String filterSql(boolean filterTeacher, boolean hasTerm, boolean hasFrom, boolean hasTo) {
        StringBuilder sql = new StringBuilder();
        if (filterTeacher) sql.append(" AND g.teacher_account_id = ?");
        if (hasTerm) {
            sql.append("""
                     AND (t.title LIKE ? ESCAPE '\\'
                          OR s.name LIKE ? ESCAPE '\\'
                          OR h.note LIKE ? ESCAPE '\\'
                          OR h.action LIKE ? ESCAPE '\\'
                          OR a.name LIKE ? ESCAPE '\\')
                    """);
        }
        // Dates are stored as UTC instants in ISO-8601 text, so a range is a plain text comparison.
        // Only the first 19 characters (yyyy-MM-ddTHH:mm:ss) are compared, so fractions of a second
        // in the stored text cannot change which day a row belongs to.
        if (hasFrom) sql.append(" AND substr(h.recorded_at, 1, 19) >= ?");
        if (hasTo) sql.append(" AND substr(h.recorded_at, 1, 19) < ?");
        return sql.toString();
    }

    private static final java.time.format.DateTimeFormatter UTC_SECONDS =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
                    .withZone(java.time.ZoneOffset.UTC);

    private static String utcSeconds(Instant instant) {
        return UTC_SECONDS.format(instant);
    }

    private static int bindFilter(PreparedStatement statement, int index, String teacherAccountId, String term,
            Instant from, Instant toExclusive) throws SQLException {
        if (teacherAccountId != null && !teacherAccountId.isBlank()) statement.setString(index++, teacherAccountId);
        if (!term.isEmpty()) {
            String pattern = "%" + escapeLike(term) + "%";
            for (int position = 0; position < 5; position++) statement.setString(index++, pattern);
        }
        if (from != null) statement.setString(index++, utcSeconds(from));
        if (toExclusive != null) statement.setString(index++, utcSeconds(toExclusive));
        return index;
    }

    /** History rows of one student within an optional time range; {@code toExclusive} is not included. */
    public List<TaskProgressEntry> findHistory(String studentAccountId, String teacherAccountId, String keyword,
            Instant from, Instant toExclusive) {
        return query(studentAccountId, teacherAccountId, keyword, from, toExclusive);
    }

    private List<TaskProgressEntry> query(String studentAccountId, String teacherAccountId, String keyword,
            Instant from, Instant toExclusive) {
        if (studentAccountId == null || studentAccountId.isBlank()) {
            throw new IllegalArgumentException("Siswa wajib diisi untuk membaca riwayat tugas.");
        }
        String term = keyword == null ? "" : keyword.trim();
        boolean filterTeacher = teacherAccountId != null && !teacherAccountId.isBlank();
        String sql = """
                SELECT h.id, h.task_id, h.student_account_id, h.action, h.note, h.recorded_at,
                       t.title AS task_title, s.name AS subject_name, a.name AS student_name
                """ + FROM_HISTORY + filterSql(filterTeacher, !term.isEmpty(), from != null, toExclusive != null)
                + " ORDER BY h.recorded_at DESC, h.id DESC";

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, studentAccountId);
            bindFilter(statement, 2, teacherAccountId, term, from, toExclusive);
            try (ResultSet result = statement.executeQuery()) {
                List<TaskProgressEntry> entries = new ArrayList<>();
                while (result.next()) entries.add(map(result));
                return entries;
            }
        } catch (SQLException | RuntimeException exception) {
            throw new RepositoryException("Riwayat tugas tidak dapat dibaca dari SQLite.", exception);
        }
    }

    /**
     * COUNT and SUM over the same rows as {@link #query}, so the summary bar always matches the
     * table, including the active keyword.
     */
    public TaskHistorySummary summaryByStudent(String studentAccountId, String teacherAccountId, String keyword) {
        return summaryHistory(studentAccountId, teacherAccountId, keyword, null, null);
    }

    /** COUNT and SUM for the rows of {@link #findHistory} with the same filters. */
    public TaskHistorySummary summaryHistory(String studentAccountId, String teacherAccountId, String keyword,
            Instant from, Instant toExclusive) {
        if (studentAccountId == null || studentAccountId.isBlank()) {
            throw new IllegalArgumentException("Siswa wajib diisi untuk membaca ringkasan.");
        }
        String term = keyword == null ? "" : keyword.trim();
        boolean filterTeacher = teacherAccountId != null && !teacherAccountId.isBlank();
        String sql = """
                SELECT COUNT(*),
                       COALESCE(SUM(CASE WHEN h.action = 'COMPLETED' THEN 1
                                         WHEN h.action = 'REOPENED' THEN -1 ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN h.action = 'REOPENED' AND h.note LIKE 'Dibatalkan%'
                                         THEN 1 ELSE 0 END), 0)
                """ + FROM_HISTORY + filterSql(filterTeacher, !term.isEmpty(), from != null, toExclusive != null);

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, studentAccountId);
            bindFilter(statement, 2, teacherAccountId, term, from, toExclusive);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return new TaskHistorySummary(result.getInt(1), result.getInt(2), result.getInt(3));
            }
        } catch (SQLException | RuntimeException exception) {
            throw new RepositoryException("Ringkasan riwayat tidak dapat dihitung di SQLite.", exception);
        }
    }

    /**
     * Cancels a completion (a return): inserts a REOPENED row that carries the cancellation note and
     * sets the task back to open, in one transaction. The cancellation is only allowed for the most
     * recent history row of a task that is still completed; any other case is rejected before a
     * write, and a failed write is rolled back so the history and the task never disagree.
     */
    public TaskProgressEntry voidCompletion(String historyId, String studentAccountId) {
        Connection connection = null;
        try {
            connection = database.getConnection();
            connection.setAutoCommit(false);

            String taskId;
            long rowid;
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT h.task_id, h.action, h.rowid FROM task_progress_history h
                    WHERE h.id = ? AND h.student_account_id = ?""")) {
                statement.setString(1, historyId);
                statement.setString(2, studentAccountId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) throw new IllegalArgumentException("Riwayat tidak ditemukan.");
                    if (!"COMPLETED".equals(result.getString("action"))) {
                        throw new IllegalArgumentException("Hanya riwayat penyelesaian yang dapat dibatalkan.");
                    }
                    taskId = result.getString("task_id");
                    rowid = result.getLong("rowid");
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT MAX(rowid) FROM task_progress_history WHERE task_id = ?")) {
                statement.setString(1, taskId);
                try (ResultSet result = statement.executeQuery()) {
                    result.next();
                    if (result.getLong(1) != rowid) {
                        throw new IllegalArgumentException("Sudah ada perubahan status setelah riwayat ini.");
                    }
                }
            }

            // Conditional update first: it takes the write lock and only succeeds while the
            // task is still completed, so two concurrent voids cannot both pass the checks
            // above and insert two cancellation rows.
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE tasks SET completed = 0 WHERE id = ? AND completed = 1")) {
                statement.setString(1, taskId);
                if (statement.executeUpdate() != 1) {
                    throw new IllegalArgumentException("Tugas ini sudah tidak dalam status selesai.");
                }
            }

            TaskProgressEntry entry = new TaskProgressEntry(taskId, studentAccountId, TaskProgressAction.REOPENED,
                    TaskProgressEntry.VOID_NOTE_PREFIX + " oleh siswa: penyelesaian dikembalikan.", Instant.now());
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO task_progress_history(id,task_id,student_account_id,action,note,recorded_at)"
                    + " VALUES(?,?,?,?,?,?)")) {
                statement.setString(1, entry.getId());
                statement.setString(2, entry.getTaskId());
                statement.setString(3, entry.getStudentAccountId());
                statement.setString(4, entry.getAction().name());
                statement.setString(5, entry.getNote());
                statement.setString(6, entry.getRecordedAt().toString());
                statement.executeUpdate();
            }

            connection.commit();
            return entry;
        } catch (IllegalArgumentException exception) {
            rollback(connection, exception);
            throw exception;
        } catch (SQLException | RuntimeException exception) {
            rollback(connection, exception);
            throw new RepositoryException("Pembatalan tidak dapat disimpan; perubahan dibatalkan.", exception);
        } finally {
            close(connection);
        }
    }

    /**
     * Updates the completion flag and inserts the matching history row atomically.
     *
     * <p>The update is conditional on the flag actually changing ({@code completed <> ?}).
     * Repeating the same state (double click, stale page, retry) is a no-op that returns
     * {@code null} and writes no duplicate history, which keeps the COUNT/SUM summary honest.
     * The UI toggle always asks for the opposite state, so normal use is unaffected. A missing
     * task is still an error.</p>
     */
    public TaskProgressEntry recordCompletion(String taskId, String studentAccountId,
            boolean completed, String note) {
        TaskProgressEntry entry = new TaskProgressEntry(taskId, studentAccountId,
                completed ? TaskProgressAction.COMPLETED : TaskProgressAction.REOPENED,
                note, Instant.now());
        Connection connection = null;
        try {
            connection = database.getConnection();
            connection.setAutoCommit(false);

            int changed;
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE tasks SET completed = ? WHERE id = ? AND completed <> ?")) {
                statement.setInt(1, completed ? 1 : 0);
                statement.setString(2, entry.getTaskId());
                statement.setInt(3, completed ? 1 : 0);
                changed = statement.executeUpdate();
            }
            if (changed == 0) {
                boolean exists;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT 1 FROM tasks WHERE id = ?")) {
                    statement.setString(1, entry.getTaskId());
                    try (ResultSet result = statement.executeQuery()) {
                        exists = result.next();
                    }
                }
                if (!exists) throw new SQLException("Tugas " + entry.getTaskId() + " tidak ditemukan.");
                connection.commit();
                return null;
            }

            String insert = "INSERT INTO task_progress_history"
                    + "(id,task_id,student_account_id,action,note,recorded_at) VALUES(?,?,?,?,?,?)";
            try (PreparedStatement statement = connection.prepareStatement(insert)) {
                statement.setString(1, entry.getId());
                statement.setString(2, entry.getTaskId());
                statement.setString(3, entry.getStudentAccountId());
                statement.setString(4, entry.getAction().name());
                statement.setString(5, entry.getNote());
                statement.setString(6, entry.getRecordedAt().toString());
                statement.executeUpdate();
            }

            connection.commit();
            return entry;
        } catch (SQLException | RuntimeException exception) {
            rollback(connection, exception);
            throw new RepositoryException("Riwayat tugas tidak dapat disimpan; perubahan dibatalkan.", exception);
        } finally {
            close(connection);
        }
    }

    /** Restores autocommit after a transaction so the pooled-style connection stays reusable. */
    private static void rollback(Connection connection, Exception primary) {
        if (connection == null) return;
        try {
            connection.rollback();
        } catch (SQLException exception) {
            primary.addSuppressed(exception);
        }
    }

    private static void close(Connection connection) {
        if (connection == null) return;
        try {
            connection.setAutoCommit(true);
        } catch (SQLException ignored) {
            // The connection is about to be closed, so there is nothing left to repair.
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            // A short lived connection that is already gone needs no further action.
        }
    }

    private static TaskProgressEntry map(ResultSet result) throws SQLException {
        TaskProgressEntry entry = new TaskProgressEntry(
                result.getString("task_id"),
                result.getString("student_account_id"),
                TaskProgressAction.fromDatabase(result.getString("action")),
                result.getString("note"),
                Instant.parse(result.getString("recorded_at")));
        entry.setId(result.getString("id"));
        entry.setTaskTitle(result.getString("task_title"));
        entry.setSubjectName(result.getString("subject_name"));
        entry.setStudentName(result.getString("student_name"));
        return entry;
    }

    /** Escapes LIKE wildcards so a literal % or _ is searched as typed. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
