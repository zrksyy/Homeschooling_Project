package id.edu.homeschool.view;

import id.edu.homeschool.model.LearningTask;
import id.edu.homeschool.model.Subject;
import id.edu.homeschool.service.UserSession;
import id.edu.homeschool.support.TestEnvironment;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The task and task-history pages must search as the user types, with no button press. */
class LiveSearchPageTest {

    @TempDir Path temp;
    private TestEnvironment environment;
    private UserSession teacher;
    private UserSession student;

    @BeforeEach void setUp() {
        environment = new TestEnvironment(temp);
        teacher = environment.registerTeacher("Pengajar Satu", "guru1@uji.test", "GuruPassword2040");
        student = environment.registerStudent("Siswa Satu", "siswa@uji.test", "SiswaPassword2040", "SMA");
        environment.connect(teacher, student);
        Subject math = environment.learning.saveSubject(teacher.token(), student.accountId(),
                new Subject("Matematika", "Aljabar"));
        environment.learning.saveTask(teacher.token(), student.accountId(),
                new LearningTask("Latihan Aljabar", math.getId(), LocalDate.now().plusDays(2)));
        environment.learning.saveTask(teacher.token(), student.accountId(),
                new LearningTask("Membaca Teks", math.getId(), LocalDate.now().plusDays(3)));
    }

    @Test void typingInTheTaskSearchFieldFiltersTheDatabaseRowsImmediately() {
        AppShell shell = new AppShell(new Workspace(environment.auth, environment.connections,
                environment.learning, teacher), () -> { });
        shell.showPage("tasks");
        TaskPage page = (TaskPage) shell.page("tasks");
        assertEquals(2, page.table.table().getRowCount());

        page.table.search("aljabar");
        assertEquals(1, page.table.table().getRowCount());
        assertEquals("Latihan Aljabar", page.table.table().getValueAt(0, 0));

        page.table.search("tidak ada");
        assertEquals(0, page.table.table().getRowCount());

        page.table.search("");
        assertEquals(2, page.table.table().getRowCount());
    }

    @Test void clearingTheHistorySearchRestoresEveryRow() {
        LearningTask task = environment.learning.tasks(teacher.token(), student.accountId()).stream()
                .filter(value -> value.getTitle().equals("Latihan Aljabar")).findFirst().orElseThrow();
        environment.learning.setTaskCompleted(student.token(), task.getId(), true);

        AppShell shell = new AppShell(new Workspace(environment.auth, environment.connections,
                environment.learning, teacher), () -> { });
        shell.showPage("history");
        TaskHistoryPage page = (TaskHistoryPage) shell.page("history");
        assertEquals(1, page.table.table().getRowCount());

        page.table.search("aljabar");
        assertEquals(1, page.table.table().getRowCount());
        page.table.search("tidak ada");
        assertEquals(0, page.table.table().getRowCount());
        page.table.search("");
        assertEquals(1, page.table.table().getRowCount());
    }
}
