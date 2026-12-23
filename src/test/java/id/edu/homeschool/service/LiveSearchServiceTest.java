package id.edu.homeschool.service;

import id.edu.homeschool.model.LearningTask;
import id.edu.homeschool.model.Subject;
import id.edu.homeschool.model.TaskProgressEntry;
import id.edu.homeschool.dao.DaoException;
import id.edu.homeschool.support.TestEnvironment;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Service level coverage for the SQL LIKE search and the atomic task progress transaction. */
class LiveSearchServiceTest {

    @TempDir Path temp;
    private TestEnvironment environment;
    private UserSession teacher;
    private UserSession student;
    private UserSession otherStudent;
    private Subject math;
    private LearningTask algebra;

    @BeforeEach void setUp() {
        environment = new TestEnvironment(temp);
        teacher = environment.registerTeacher("Pengajar Satu", "guru1@uji.test", "GuruPassword2040");
        student = environment.registerStudent("Siswa Satu", "siswa@uji.test", "SiswaPassword2040", "SMA");
        otherStudent = environment.registerStudent("Siswa Dua", "siswa2@uji.test", "SiswaPassword2042", "SMP");
        environment.connect(teacher, student);
        environment.connect(teacher, otherStudent);
        math = environment.learning.saveSubject(teacher.token(), student.accountId(),
                new Subject("Matematika", "Aljabar"));
        algebra = environment.learning.saveTask(teacher.token(), student.accountId(),
                new LearningTask("Latihan Aljabar", math.getId(), LocalDate.now().plusDays(2),
                        "Kerjakan persamaan linear"));
        environment.learning.saveTask(teacher.token(), student.accountId(),
                new LearningTask("Membaca Teks", math.getId(), LocalDate.now().plusDays(3),
                        "Baca bab teks eksplanasi"));
        Subject physics = environment.learning.saveSubject(teacher.token(), otherStudent.accountId(),
                new Subject("Fisika", "Gerak"));
        environment.learning.saveTask(teacher.token(), otherStudent.accountId(),
                new LearningTask("Latihan Fisika", physics.getId(), LocalDate.now().plusDays(1)));
    }

    @Test void liveSearchByTitleSubjectAndInstructionUsesSqlLike() {
        assertEquals(1, environment.learning.searchTasks(teacher.token(), student.accountId(), "aljabar").size());
        assertEquals(2, environment.learning.searchTasks(teacher.token(), student.accountId(), "MATEMATIKA").size());
        assertEquals(1, environment.learning.searchTasks(teacher.token(), student.accountId(), "persamaan").size());
        assertTrue(environment.learning.searchTasks(teacher.token(), student.accountId(), "tidak ada").isEmpty());
    }

    @Test void emptyKeywordRestoresEveryTaskAndOtherStudentsStayPrivate() {
        assertEquals(2, environment.learning.searchTasks(teacher.token(), student.accountId(), "").size());
        assertEquals(2, environment.learning.searchTasks(teacher.token(), student.accountId(), "   ").size());

        List<LearningTask> results = environment.learning.searchTasks(teacher.token(), student.accountId(), "fisika");
        assertTrue(results.isEmpty(), "Tugas milik siswa lain tidak boleh ikut terbaca.");
        assertThrows(SecurityException.class,
                () -> environment.learning.searchTasks(student.token(), otherStudent.accountId(), "fisika"));
    }

    @Test void taskStatusChangeCreatesHistoryThatCanBeSearchedLive() {
        environment.learning.setTaskCompleted(student.token(), algebra.getId(), true);

        List<TaskProgressEntry> all = environment.learning.taskHistory(teacher.token(), student.accountId());
        assertEquals(1, all.size());
        assertEquals("Latihan Aljabar", all.getFirst().getTaskTitle());
        assertEquals("Matematika", all.getFirst().getSubjectName());
        assertEquals("Selesai", all.getFirst().getActionLabel());

        assertEquals(1, environment.learning.searchTaskHistory(teacher.token(), student.accountId(), "aljabar").size());
        assertEquals(1, environment.learning.searchTaskHistory(teacher.token(), student.accountId(), "matematika").size());
        assertTrue(environment.learning.searchTaskHistory(teacher.token(), student.accountId(), "fisika").isEmpty());
        assertEquals(1, environment.learning.searchTaskHistory(teacher.token(), student.accountId(), "").size());
        assertTrue(environment.daos.tasks().findById(algebra.getId()).orElseThrow().isCompleted());
    }

    @Test void failedMasterUpdateRollsBackTheHistoryRow() throws Exception {
        try (Connection connection = environment.daos.database().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TRIGGER fail_task_update
                    BEFORE UPDATE OF completed ON tasks
                    BEGIN
                      SELECT RAISE(ABORT, 'simulasi kegagalan');
                    END
                    """);
        }

        assertThrows(DaoException.class,
                () -> environment.learning.setTaskCompleted(student.token(), algebra.getId(), true));
        assertTrue(environment.daos.taskProgress().findByStudent(student.accountId()).isEmpty(),
                "Riwayat yang sudah di-insert harus dibatalkan oleh rollback.");
        assertFalse(environment.daos.tasks().findById(algebra.getId()).orElseThrow().isCompleted(),
                "Status tugas tidak boleh berubah ketika transaksi gagal.");
    }
}
