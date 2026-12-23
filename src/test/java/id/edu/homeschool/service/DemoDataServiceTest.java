package id.edu.homeschool.service;

import id.edu.homeschool.model.AccountRole;
import id.edu.homeschool.repository.ApplicationRepositories;
import id.edu.homeschool.repository.DatabaseManager;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The built-in demo curriculum: it must be created once, must not overwrite existing data and
 * must produce valid relationships between subjects, materials, tasks, schedules and evaluations.
 */
class DemoDataServiceTest {

    @TempDir Path temp;
    private ApplicationRepositories repositories;
    private SessionRegistry sessions;
    private AuthService auth;
    private ConnectionService connections;
    private LearningWorkspaceService learning;
    private DemoDataService demo;

    @BeforeEach void setUp() {
        repositories = new ApplicationRepositories(temp);
        sessions = new SessionRegistry(repositories.accounts());
        auth = new AuthService(repositories.accounts(), sessions);
        connections = new ConnectionService(repositories.accounts(), repositories.invitations(),
                repositories.connectionRequests(), repositories.connections(), sessions);
        learning = new LearningWorkspaceService(repositories, sessions);
        demo = new DemoDataService(repositories, auth, connections, learning);
    }

    @Test void seedingCreatesAccountsConnectionsAndLearningRecords() {
        demo.seedIfNeeded();

        assertEquals(3, demo.demoAccounts().stream()
                .filter(account -> account.role() == AccountRole.PENGAJAR).count());
        assertEquals(4, demo.demoAccounts().stream()
                .filter(account -> account.role() == AccountRole.SISWA).count());

        UserSession teacher = auth.login("rani@demo.test", "DemoGuru2024!".toCharArray());
        UserSession student = auth.login("dimas@demo.test", "DemoSiswa2024!".toCharArray());

        // The teacher can reach three connected students.
        assertEquals(3, learning.connectedStudents(teacher.token()).size());

        // The curriculum of the demo student is complete and internally consistent.
        assertEquals(7, learning.subjects(student.token(), student.accountId()).size());
        assertTrue(learning.materials(student.token(), student.accountId()).size() >= 8);
        // Exact counts of Dimas's own plan (the old >=6/6/4 expectations predated the
        // per-student plans and no longer describe the seeded data).
        assertEquals(6, learning.tasks(student.token(), student.accountId()).size());
        assertEquals(4, learning.sessions(student.token(), student.accountId()).size());
        assertEquals(5, learning.evaluations(student.token(), student.accountId()).size());
        assertEquals(3, learning.goals(student.token(), student.accountId()).size());

        // Every material points at a subject that belongs to the same student.
        var subjectIds = learning.subjects(student.token(), student.accountId()).stream()
                .map(id.edu.homeschool.model.Subject::getId).toList();
        learning.materials(student.token(), student.accountId()).forEach(material ->
                assertTrue(subjectIds.contains(material.getSubjectId()),
                        "Materi harus terhubung ke mata pelajaran siswa yang sama."));
        learning.tasks(student.token(), student.accountId()).forEach(task ->
                assertTrue(subjectIds.contains(task.getSubjectId()),
                        "Tugas harus terhubung ke mata pelajaran siswa yang sama."));
        learning.evaluations(student.token(), student.accountId()).forEach(evaluation ->
                assertTrue(subjectIds.contains(evaluation.getSubjectId()),
                        "Evaluasi harus terhubung ke mata pelajaran siswa yang sama."));
    }

    @Test void everyMaterialCarriesUsableContent() {
        demo.seedIfNeeded();
        UserSession student = auth.login("dimas@demo.test", "DemoSiswa2024!".toCharArray());
        List<id.edu.homeschool.model.LearningMaterial> materials =
                learning.materials(student.token(), student.accountId());
        assertFalse(materials.isEmpty());
        for (id.edu.homeschool.model.LearningMaterial material : materials) {
            assertFalse(material.getTitle().isBlank(), "Judul materi wajib diisi.");
            assertFalse(material.getNotes().isBlank(), "Deskripsi materi wajib diisi.");
            assertTrue(material.getObjectives().length() > 40, "Tujuan pembelajaran materi wajib ada.");
            assertTrue(material.getContent().length() > 200, "Isi materi wajib memuat penjelasan dan latihan.");
        }
    }

    @Test void assignmentsCarryInstructionsAndDifferentStatuses() {
        demo.seedIfNeeded();
        UserSession student = auth.login("dimas@demo.test", "DemoSiswa2024!".toCharArray());
        List<id.edu.homeschool.model.LearningTask> tasks =
                learning.tasks(student.token(), student.accountId());
        assertTrue(tasks.stream().anyMatch(task -> task.isCompleted()));
        assertTrue(tasks.stream().anyMatch(task -> !task.isCompleted()));
        assertTrue(tasks.stream().anyMatch(task -> task.isOverdue(LocalDate.now())));
        for (id.edu.homeschool.model.LearningTask task : tasks) {
            assertFalse(task.getInstructions().isBlank(), "Instruksi tugas wajib diisi.");
            assertNotNull(task.getDueDate());
        }
    }

    @Test void seedingIsNotRepeatedAndUserDataIsNotOverwritten() {
        demo.seedIfNeeded();
        int accountsAfterFirstRun = repositories.accounts().findAll().size();
        int subjectsAfterFirstRun = repositories.subjects().findAll().size();

        // The user deletes one demo record and adds a record of their own.
        UserSession teacher = auth.login("rani@demo.test", "DemoGuru2024!".toCharArray());
        UserSession student = auth.login("dimas@demo.test", "DemoSiswa2024!".toCharArray());
        learning.saveSubject(teacher.token(), student.accountId(),
                new id.edu.homeschool.model.Subject("Mata Pelajaran Buatan_User", "Dibuat manual"));
        int subjectsBeforeSecondRun = repositories.subjects().findAll().size();

        demo.seedIfNeeded();

        assertEquals(accountsAfterFirstRun, repositories.accounts().findAll().size(),
                "Akun demo tidak boleh dibuat dua kali.");
        assertEquals(subjectsBeforeSecondRun, repositories.subjects().findAll().size(),
                "Mata pelajaran pengguna tidak boleh ditimpa oleh data demo.");
        assertTrue(subjectsAfterFirstRun < subjectsBeforeSecondRun);
        assertTrue(repositories.subjects().findAll().stream()
                .anyMatch(subject -> subject.getName().equals("Mata Pelajaran Buatan_User")));
    }

    @Test void demoRecordsAreMarkedSoTheyCanBeToldApart() {
        demo.seedIfNeeded();
        UserSession student = auth.login("dimas@demo.test", "DemoSiswa2024!".toCharArray());
        var material = learning.materials(student.token(), student.accountId()).getFirst();
        assertTrue(demo.isDemoResource(LearningWorkspaceService.TYPE_MATERIAL, material.getId()),
                "Materi demo harus ditandai pada berkas penanda.");
        assertTrue(demo.isDemoAccount(student.accountId()), "Akun demo harus ditandai.");
        assertTrue(demo.isDemoResource(LearningWorkspaceService.TYPE_MATERIAL, material.getId()));
        assertTrue(java.nio.file.Files.exists(temp.resolve(DatabaseManager.DATABASE_FILE)));
    }

    @Test void aStudentCannotReachAnotherStudentThroughTheDemoCurriculum() {
        demo.seedIfNeeded();
        UserSession first = auth.login("dimas@demo.test", "DemoSiswa2024!".toCharArray());
        UserSession second = auth.login("nadia@demo.test", "DemoSiswa2024!".toCharArray());
        assertThrows(SecurityException.class,
                () -> learning.tasks(second.token(), first.accountId()),
                "Siswa lain tidak boleh membaca data siswa pertama.");
        assertThrows(SecurityException.class,
                () -> learning.materials(second.token(), first.accountId()));
        assertThrows(SecurityException.class,
                () -> learning.evaluations(second.token(), first.accountId()));
        assertTrue(learning.tasks(first.token(), first.accountId()).size() > 0);
    }

    @Test void demoLearningRecordsAreUniquePerStudent() {
        demo.seedIfNeeded();
        String[] emails = {"dimas@demo.test", "nadia@demo.test", "yusuf@demo.test", "aulia@demo.test"};
        java.util.Set<String> evaluations = new java.util.HashSet<>();
        java.util.Set<String> goals = new java.util.HashSet<>();
        java.util.Set<String> tasks = new java.util.HashSet<>();
        java.util.Set<String> sessions = new java.util.HashSet<>();
        for (String email : emails) {
            UserSession student = auth.login(email, "DemoSiswa2024!".toCharArray());
            String id = student.accountId();
            var subjectNames = learning.subjectNames(student.token(), id);
            for (var evaluation : learning.evaluations(student.token(), id)) {
                String key = subjectNames.get(evaluation.getSubjectId()) + "|" + evaluation.getDate()
                        + "|" + evaluation.getScore() + "|" + evaluation.getMaximumScore()
                        + "|" + evaluation.getNotes();
                assertTrue(evaluations.add(key), "Evaluasi demo tidak boleh sama antar siswa: " + key);
            }
            for (var goal : learning.goals(student.token(), id)) {
                String key = goal.getDescription() + "|" + goal.getTargetDate() + "|" + goal.isAchieved();
                assertTrue(goals.add(key), "Target demo tidak boleh sama antar siswa: " + key);
            }
            for (var task : learning.tasks(student.token(), id)) {
                String key = task.getTitle() + "|" + task.getInstructions();
                assertTrue(tasks.add(key), "Tugas demo tidak boleh sama antar siswa: " + key);
            }
            for (var session : learning.sessions(student.token(), id)) {
                String key = subjectNames.get(session.getSubjectId()) + "|" + session.getDate()
                        + "|" + session.getStartTime() + "|" + session.getDurationMinutes()
                        + "|" + session.getNotes();
                assertTrue(sessions.add(key), "Sesi demo tidak boleh sama antar siswa: " + key);
            }
        }
    }

    @Test void oldIdenticalDemoDataIsRepairedOnceAndUserDataSurvives() throws Exception {
        demo.seedIfNeeded();
        UserSession teacher = auth.login("rani@demo.test", "DemoGuru2024!".toCharArray());
        UserSession nadia = auth.login("nadia@demo.test", "DemoSiswa2024!".toCharArray());
        UserSession dimas = auth.login("dimas@demo.test", "DemoSiswa2024!".toCharArray());

        // Simulate a database seeded by the older shared-list design: Nadia's evaluations are
        // overwritten with Dimas's content and the repair version marker does not exist yet.
        var dimasEvaluations = learning.evaluations(dimas.token(), dimas.accountId());
        var nadiaEvaluations = learning.evaluations(nadia.token(), nadia.accountId());
        for (int i = 0; i < nadiaEvaluations.size(); i++) {
            var copy = nadiaEvaluations.get(i);
            var source = dimasEvaluations.get(i);
            copy.setDate(source.getDate());
            copy.setScores(source.getScore(), source.getMaximumScore());
            copy.setNotes(source.getNotes());
            repositories.evaluations().save(copy);
        }
        // A goal the user created themselves must survive the repair untouched.
        var userGoal = learning.saveGoal(teacher.token(), nadia.accountId(),
                new id.edu.homeschool.model.LearningGoal("Target buatan pengguna Nadia",
                        LocalDate.now().plusDays(20)));
        try (var connection = repositories.database().getConnection();
             var statement = connection.prepareStatement(
                     "DELETE FROM app_migrations WHERE name LIKE 'demo-seed-%'")) {
            statement.executeUpdate();
        }

        new DemoDataService(repositories, auth, connections, learning).seedIfNeeded();

        var repaired = learning.evaluations(nadia.token(), nadia.accountId());
        assertEquals(4, repaired.size());
        assertTrue(repaired.stream().noneMatch(evaluation ->
                        dimasEvaluations.stream().anyMatch(other ->
                                other.getNotes().equals(evaluation.getNotes()))),
                "Evaluasi Nadia harus kembali ke rencananya sendiri, bukan salinan Dimas.");
        assertTrue(learning.goals(nadia.token(), nadia.accountId()).stream()
                        .anyMatch(goal -> goal.getId().equals(userGoal.getId())),
                "Target buatan pengguna tidak boleh dihapus oleh perbaikan demo.");
        int tasksAfterRepair = repositories.tasks().findAll().size();

        // The repair runs once: a second start changes nothing.
        new DemoDataService(repositories, auth, connections, learning).seedIfNeeded();
        assertEquals(tasksAfterRepair, repositories.tasks().findAll().size());
        assertEquals(4, learning.evaluations(nadia.token(), nadia.accountId()).size());
    }
}
