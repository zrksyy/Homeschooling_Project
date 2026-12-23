package id.edu.homeschool.repository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/** Creates and owns the application's local SQLite database. */
public final class DatabaseManager implements AutoCloseable {
    public static final String DATABASE_FILE = "homeschooling.db";
    private final Path databaseFile;
    private final String jdbcUrl;

    public DatabaseManager(Path dataDirectory) {
        Path directory = Objects.requireNonNull(dataDirectory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(directory);
        } catch (java.io.IOException exception) {
            throw new RepositoryException("Direktori basis data tidak dapat dibuat.", exception);
        }
        databaseFile = directory.resolve(DATABASE_FILE);
        jdbcUrl = "jdbc:sqlite:" + databaseFile;
        initializeSchema();
    }

    public Path getDatabaseFile() {
        return databaseFile;
    }

    /**
     * Opens a short lived connection. Only cheap, per-connection settings are applied here: the
     * journal mode is persistent in the database file, so it is switched to WAL once while the
     * schema is created instead of on every single query (which used to cost a file lock and a
     * round trip for each of the hundreds of reads a page refresh performs).
     */
    public Connection getConnection() {
        Connection connection = null;
        try {
            connection = DriverManager.getConnection(jdbcUrl);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA busy_timeout = 5000");
                // NORMAL is the recommended level for WAL: commits no longer fsync every time.
                statement.execute("PRAGMA synchronous = NORMAL");
            }
            connection.setAutoCommit(true);
            return connection;
        } catch (SQLException exception) {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                    // The connection was never handed out, so a failed close needs no handling.
                }
            }
            throw new RepositoryException("Koneksi SQLite tidak dapat dibuka.", exception);
        }
    }

    /** Work that runs on one connection inside a single transaction. */
    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    /**
     * Runs {@code work} in one SQLite transaction: commit on success, rollback on any failure,
     * so multi-table writes (a learning record plus its access grant) can never half-apply and
     * leave an orphan record that later saves reject forever.
     */
    public <T> T inTransaction(SqlWork<T> work) {
        Connection connection = getConnection();
        try {
            connection.setAutoCommit(false);
            T result = work.run(connection);
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException exception) {
            try {
                connection.rollback();
            } catch (SQLException rollbackFailure) {
                exception.addSuppressed(rollbackFailure);
            }
            if (exception instanceof RuntimeException runtime) throw runtime;
            throw new RepositoryException("Perubahan tidak dapat disimpan; transaksi dibatalkan.", exception);
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // The connection is closed right after, so there is nothing to repair.
            }
            try {
                connection.close();
            } catch (SQLException ignored) {
                // A short lived connection that is already gone needs no further action.
            }
        }
    }

    public boolean migrationComplete(String name) {
        try (Connection connection = getConnection();
             java.sql.PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM app_migrations WHERE name = ? AND status = 'complete'")) {
            statement.setString(1, name);
            try (java.sql.ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException exception) {
            throw new RepositoryException("Status migrasi basis data tidak dapat dibaca.", exception);
        }
    }

    public void markMigrationComplete(String name) {
        try (Connection connection = getConnection();
             java.sql.PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO app_migrations(name,status,completed_at,error) VALUES(?, 'complete', ?, NULL) "
                     + "ON CONFLICT(name) DO UPDATE SET status='complete', completed_at=excluded.completed_at, error=NULL")) {
            statement.setString(1, name);
            statement.setString(2, java.time.Instant.now().toString());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new RepositoryException("Status migrasi basis data tidak dapat disimpan.", exception);
        }
    }

    private void initializeSchema() {
        String sql = """
                CREATE TABLE IF NOT EXISTS app_migrations (
                  name TEXT PRIMARY KEY,
                  status TEXT NOT NULL,
                  completed_at TEXT,
                  error TEXT
                );
                CREATE TABLE IF NOT EXISTS accounts (
                  id TEXT PRIMARY KEY,
                  name TEXT NOT NULL,
                  email TEXT NOT NULL UNIQUE,
                  password_hash TEXT NOT NULL,
                  role TEXT NOT NULL CHECK(role IN ('PENGAJAR','SISWA')),
                  status TEXT NOT NULL CHECK(status IN ('ACTIVE','DISABLED')),
                  education_level TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS profile (
                  id TEXT PRIMARY KEY,
                  name TEXT NOT NULL,
                  email TEXT NOT NULL DEFAULT '',
                  phone TEXT NOT NULL DEFAULT '',
                  birth_date TEXT,
                  education_level TEXT NOT NULL DEFAULT '',
                  learning_preferences TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS students (
                  id TEXT PRIMARY KEY,
                  name TEXT NOT NULL,
                  email TEXT NOT NULL DEFAULT '',
                  phone TEXT NOT NULL DEFAULT '',
                  birth_date TEXT,
                  education_level TEXT NOT NULL DEFAULT '',
                  learning_preferences TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS teachers (
                  id TEXT PRIMARY KEY,
                  name TEXT NOT NULL,
                  email TEXT NOT NULL DEFAULT '',
                  phone TEXT NOT NULL DEFAULT '',
                  expertise TEXT NOT NULL,
                  qualifications TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS subjects (
                  id TEXT PRIMARY KEY,
                  name TEXT NOT NULL,
                  description TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS materials (
                  id TEXT PRIMARY KEY,
                  subject_id TEXT NOT NULL,
                  title TEXT NOT NULL,
                  type TEXT NOT NULL,
                  location TEXT NOT NULL,
                  notes TEXT NOT NULL DEFAULT '',
                  objectives TEXT NOT NULL DEFAULT '',
                  content TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS study_sessions (
                  id TEXT PRIMARY KEY,
                  student_id TEXT NOT NULL,
                  teacher_id TEXT NOT NULL,
                  subject_id TEXT NOT NULL,
                  date TEXT NOT NULL,
                  start_time TEXT NOT NULL,
                  duration_minutes INTEGER NOT NULL,
                  notes TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS tasks (
                  id TEXT PRIMARY KEY,
                  subject_id TEXT NOT NULL,
                  title TEXT NOT NULL,
                  due_date TEXT NOT NULL,
                  completed INTEGER NOT NULL DEFAULT 0,
                  instructions TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS task_progress_history (
                  id TEXT PRIMARY KEY,
                  task_id TEXT NOT NULL,
                  student_account_id TEXT NOT NULL,
                  action TEXT NOT NULL CHECK(action IN ('COMPLETED','REOPENED')),
                  note TEXT NOT NULL DEFAULT '',
                  recorded_at TEXT NOT NULL,
                  FOREIGN KEY(task_id) REFERENCES tasks(id) ON DELETE CASCADE,
                  FOREIGN KEY(student_account_id) REFERENCES accounts(id) ON DELETE CASCADE
                );
                CREATE TABLE IF NOT EXISTS goals (
                  id TEXT PRIMARY KEY,
                  title TEXT NOT NULL,
                  target_date TEXT NOT NULL,
                  achieved INTEGER NOT NULL DEFAULT 0
                );
                CREATE TABLE IF NOT EXISTS evaluations (
                  id TEXT PRIMARY KEY,
                  subject_id TEXT NOT NULL,
                  date TEXT NOT NULL,
                  score REAL NOT NULL,
                  maximum_score REAL NOT NULL,
                  notes TEXT NOT NULL DEFAULT ''
                );
                CREATE TABLE IF NOT EXISTS teacher_invitations (
                  id TEXT PRIMARY KEY,
                  teacher_account_id TEXT NOT NULL,
                  code_hash TEXT NOT NULL UNIQUE,
                  created_at TEXT NOT NULL,
                  expires_at TEXT NOT NULL,
                  used_at TEXT,
                  status TEXT NOT NULL CHECK(status IN ('ACTIVE','USED','REVOKED','EXPIRED')),
                  FOREIGN KEY(teacher_account_id) REFERENCES accounts(id) ON DELETE RESTRICT
                );
                CREATE TABLE IF NOT EXISTS teacher_connection_requests (
                  id TEXT PRIMARY KEY,
                  student_account_id TEXT NOT NULL,
                  teacher_account_id TEXT NOT NULL,
                  invitation_id TEXT NOT NULL,
                  status TEXT NOT NULL CHECK(status IN ('PENDING','APPROVED','REJECTED')),
                  created_at TEXT NOT NULL,
                  updated_at TEXT NOT NULL,
                  FOREIGN KEY(student_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
                  FOREIGN KEY(teacher_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
                  FOREIGN KEY(invitation_id) REFERENCES teacher_invitations(id) ON DELETE RESTRICT
                );
                CREATE TABLE IF NOT EXISTS teacher_student_connections (
                  id TEXT PRIMARY KEY,
                  student_account_id TEXT NOT NULL,
                  teacher_account_id TEXT NOT NULL,
                  status TEXT NOT NULL CHECK(status IN ('ACTIVE','REVOKED','ENDED')),
                  created_at TEXT NOT NULL,
                  updated_at TEXT,
                  FOREIGN KEY(student_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
                  FOREIGN KEY(teacher_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
                  UNIQUE(student_account_id,teacher_account_id)
                );
                CREATE TABLE IF NOT EXISTS learning_access_grants (
                  id TEXT PRIMARY KEY,
                  resource_type TEXT NOT NULL,
                  resource_id TEXT NOT NULL,
                  teacher_account_id TEXT NOT NULL,
                  student_account_id TEXT NOT NULL,
                  FOREIGN KEY(teacher_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
                  FOREIGN KEY(student_account_id) REFERENCES accounts(id) ON DELETE RESTRICT,
                  UNIQUE(resource_type,resource_id)
                );
                CREATE TABLE IF NOT EXISTS demo_accounts (
                  account_id TEXT PRIMARY KEY,
                  FOREIGN KEY(account_id) REFERENCES accounts(id) ON DELETE CASCADE
                );
                CREATE TABLE IF NOT EXISTS demo_resources (
                  resource_type TEXT NOT NULL,
                  resource_id TEXT NOT NULL,
                  PRIMARY KEY(resource_type,resource_id)
                );
                CREATE TABLE IF NOT EXISTS seeded_students (
                  account_id TEXT PRIMARY KEY,
                  FOREIGN KEY(account_id) REFERENCES accounts(id) ON DELETE CASCADE
                );
                CREATE TABLE IF NOT EXISTS seeded_teachers (
                  account_id TEXT PRIMARY KEY,
                  FOREIGN KEY(account_id) REFERENCES accounts(id) ON DELETE CASCADE
                );
                CREATE INDEX IF NOT EXISTS idx_materials_subject ON materials(subject_id);
                CREATE INDEX IF NOT EXISTS idx_sessions_student ON study_sessions(student_id);
                CREATE INDEX IF NOT EXISTS idx_sessions_subject ON study_sessions(subject_id);
                CREATE INDEX IF NOT EXISTS idx_tasks_subject ON tasks(subject_id);
                CREATE INDEX IF NOT EXISTS idx_task_history_task ON task_progress_history(task_id);
                CREATE INDEX IF NOT EXISTS idx_task_history_student ON task_progress_history(student_account_id,recorded_at);
                CREATE INDEX IF NOT EXISTS idx_evaluations_subject ON evaluations(subject_id);
                CREATE INDEX IF NOT EXISTS idx_requests_teacher_status ON teacher_connection_requests(teacher_account_id,status);
                CREATE INDEX IF NOT EXISTS idx_requests_student ON teacher_connection_requests(student_account_id);
                CREATE INDEX IF NOT EXISTS idx_connections_student_status ON teacher_student_connections(student_account_id,status);
                CREATE INDEX IF NOT EXISTS idx_connections_teacher_status ON teacher_student_connections(teacher_account_id,status);
                CREATE INDEX IF NOT EXISTS idx_grants_resource ON learning_access_grants(resource_type,resource_id);
                CREATE INDEX IF NOT EXISTS idx_grants_student ON learning_access_grants(student_account_id);
                """;
        try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
            // WAL is stored in the database file, so it only has to be requested once.
            statement.execute("PRAGMA journal_mode = WAL");
            for (String ddl : sql.split(";")) {
                if (!ddl.strip().isEmpty()) statement.execute(ddl);
            }
        } catch (SQLException exception) {
            throw new RepositoryException("Skema SQLite tidak dapat diinisialisasi.", exception);
        }
    }

    @Override
    public void close() {
        // Connections are short-lived and closed by their callers.
    }
}
