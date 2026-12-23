package id.edu.homeschool.dao;

import id.edu.homeschool.model.LearningTask;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Read-only DAO for searching the task master table. The search joins the ownership grant so a
 * student only matches their own tasks and a teacher only matches the tasks they shared.
 */
public final class TaskDao {
    private final DatabaseManager database;

    public TaskDao(DatabaseManager database) {
        this.database = Objects.requireNonNull(database);
    }

    /**
     * Finds tasks of one student where the title, instruction, or subject name contains the
     * keyword. The comparison is executed by SQLite with LIKE and a PreparedStatement.
     *
     * @param teacherAccountId when not null, only tasks shared by that teacher are returned
     */
    public List<LearningTask> searchForStudent(String studentAccountId, String teacherAccountId,
            String keyword) {
        if (studentAccountId == null || studentAccountId.isBlank()) {
            throw new IllegalArgumentException("Siswa wajib diisi untuk mencari tugas.");
        }
        String term = keyword == null ? "" : keyword.trim();
        StringBuilder sql = new StringBuilder("""
                SELECT t.id, t.subject_id, t.title, t.due_date, t.completed, t.instructions
                FROM tasks t
                JOIN learning_access_grants g
                  ON g.resource_type = 'task' AND g.resource_id = t.id
                LEFT JOIN subjects s ON s.id = t.subject_id
                WHERE g.student_account_id = ?
                """);
        if (teacherAccountId != null && !teacherAccountId.isBlank()) {
            sql.append(" AND g.teacher_account_id = ?");
        }
        if (!term.isEmpty()) {
            sql.append("""
                     AND (t.title LIKE ? ESCAPE '\\'
                          OR t.instructions LIKE ? ESCAPE '\\'
                          OR s.name LIKE ? ESCAPE '\\')
                    """);
        }
        sql.append(" ORDER BY t.due_date ASC, t.title ASC");

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int index = 1;
            statement.setString(index++, studentAccountId);
            if (teacherAccountId != null && !teacherAccountId.isBlank()) {
                statement.setString(index++, teacherAccountId);
            }
            if (!term.isEmpty()) {
                String pattern = "%" + escapeLike(term) + "%";
                statement.setString(index++, pattern);
                statement.setString(index++, pattern);
                statement.setString(index, pattern);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<LearningTask> tasks = new ArrayList<>();
                while (result.next()) tasks.add(map(result));
                return tasks;
            }
        } catch (SQLException | RuntimeException exception) {
            throw new DaoException("Tugas tidak dapat dicari di SQLite.", exception);
        }
    }

    private static LearningTask map(ResultSet result) throws SQLException {
        LearningTask task = new LearningTask(
                result.getString("title"),
                result.getString("subject_id"),
                LocalDate.parse(result.getString("due_date")),
                result.getString("instructions"));
        task.setId(result.getString("id"));
        task.setCompleted(result.getInt("completed") != 0);
        return task;
    }

    /** Escapes LIKE wildcards so a literal % or _ is searched as typed. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
