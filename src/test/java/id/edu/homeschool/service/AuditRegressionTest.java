package id.edu.homeschool.service;

import id.edu.homeschool.model.LearningGoal;
import id.edu.homeschool.model.LearningTask;
import id.edu.homeschool.model.Subject;
import id.edu.homeschool.model.TaskHistorySummary;
import id.edu.homeschool.support.TestEnvironment;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regression tests for the audit fixes: access control, null guards, history and export. */
class AuditRegressionTest {

    @TempDir Path temp;
    private TestEnvironment environment;
    private UserSession teacher;
    private UserSession otherTeacher;
    private UserSession student;

    @BeforeEach void setUp() {
        environment = new TestEnvironment(temp);
        teacher = environment.registerTeacher("Pengajar Satu", "guru1@uji.test", "GuruPassword2040");
        otherTeacher = environment.registerTeacher("Pengajar Dua", "guru2@uji.test", "GuruPassword2041");
        student = environment.registerStudent("Siswa Satu", "siswa@uji.test", "SiswaPassword2040", "SMA");
        environment.connect(teacher, student);
        environment.connect(otherTeacher, student);
    }

    @Test void goalCreationWorksAndRejectsInvalidInput() {
        LearningGoal goal = environment.learning.saveGoal(teacher.token(), student.accountId(),
                new LearningGoal("Menguasai pecahan", LocalDate.now().plusDays(14)));
        assertEquals(1, environment.learning.goals(teacher.token(), student.accountId()).size());
        assertEquals(goal.getId(),
                environment.learning.goals(student.token(), student.accountId()).getFirst().getId());

        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.saveGoal(teacher.token(), student.accountId(), null));
        assertThrows(IllegalArgumentException.class, () -> new LearningGoal("  ", LocalDate.now()));
        assertThrows(IllegalArgumentException.class, () -> new LearningGoal("Target", null));
        // A student cannot create goals, and an unconnected teacher cannot either.
        assertThrows(SecurityException.class, () -> environment.learning.saveGoal(
                student.token(), student.accountId(),
                new LearningGoal("Target siswa", LocalDate.now().plusDays(7))));
        UserSession stranger = environment.registerTeacher("Pengajar Asing", "asing@uji.test", "GuruPassword2042");
        assertThrows(SecurityException.class, () -> environment.learning.saveGoal(
                stranger.token(), student.accountId(),
                new LearningGoal("Target asing", LocalDate.now().plusDays(7))));
    }

    @Test void anotherActiveTeacherCannotToggleSomeoneElsesGoal() {
        LearningGoal goal = environment.learning.saveGoal(teacher.token(), student.accountId(),
                new LearningGoal("Target guru satu", LocalDate.now().plusDays(10)));

        assertThrows(SecurityException.class, () ->
                environment.learning.setGoalAchieved(otherTeacher.token(), goal.getId(), true));
        assertFalse(environment.learning.goals(teacher.token(), student.accountId())
                .getFirst().isAchieved());

        environment.learning.setGoalAchieved(teacher.token(), goal.getId(), true);
        assertTrue(environment.learning.goals(teacher.token(), student.accountId())
                .getFirst().isAchieved());
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.setGoalAchieved(teacher.token(), null, true));
    }

    @Test void targetStudentNameRequiresActiveConnection() {
        LearningGoal goal = environment.learning.saveGoal(teacher.token(), student.accountId(),
                new LearningGoal("Target nama", LocalDate.now().plusDays(10)));
        assertEquals("Siswa Satu", environment.learning.targetStudentName(
                teacher.token(), LearningWorkspaceService.TYPE_GOAL, goal.getId()));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.targetStudentName(teacher.token(), null, goal.getId()));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.targetStudentName(teacher.token(),
                        LearningWorkspaceService.TYPE_GOAL, null));

        environment.connections.removeConnection(teacher.token(), student.accountId());
        assertThrows(SecurityException.class, () -> environment.learning.targetStudentName(
                teacher.token(), LearningWorkspaceService.TYPE_GOAL, goal.getId()));
    }

    @Test void nullValuesFailWithDomainMessagesNotNpe() {
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.saveSubject(teacher.token(), student.accountId(), null));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.saveTask(teacher.token(), student.accountId(), null));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.saveEvaluation(teacher.token(), student.accountId(), null));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.saveSession(teacher.token(), student.accountId(), null));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.delete(teacher.token(), student.accountId(), null, "x"));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.delete(teacher.token(), student.accountId(),
                        LearningWorkspaceService.TYPE_GOAL, null));
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.setTaskCompleted(student.token(), null, true));
    }

    @Test void duplicateCompletionAndDoubleVoidDoNotDuplicateHistory() {
        Subject subject = environment.learning.saveSubject(teacher.token(), student.accountId(),
                new Subject("Matematika", "Aljabar"));
        LearningTask task = environment.learning.saveTask(teacher.token(), student.accountId(),
                new LearningTask("Latihan", subject.getId(), LocalDate.now().plusDays(3), "Kerjakan."));

        environment.learning.setTaskCompleted(student.token(), task.getId(), true);
        environment.learning.setTaskCompleted(student.token(), task.getId(), true);
        assertEquals(1, environment.learning.taskHistory(student.token(), student.accountId()).size());
        assertEquals(1, environment.learning.taskHistorySummary(
                student.token(), student.accountId(), null, null, null).currentlyDone());

        String historyId = environment.learning.taskHistory(student.token(), student.accountId())
                .getFirst().getId();
        environment.learning.voidTaskCompletion(student.token(), historyId);
        assertThrows(IllegalArgumentException.class, () ->
                environment.learning.voidTaskCompletion(student.token(), historyId));
        TaskHistorySummary summary = environment.learning.taskHistorySummary(
                student.token(), student.accountId(), null, null, null);
        assertEquals(2, summary.totalRows());
        assertEquals(0, summary.currentlyDone());
        assertEquals(1, summary.cancelledRows());
    }

    @Test void failedExportKeepsExistingFileAndCsvNeutralisesFormulas() throws Exception {
        Path target = temp.resolve("riwayat.csv");
        Files.writeString(target, "isi lama yang penting", StandardCharsets.UTF_8);

        // A directory as target makes the final move fail after the temp write.
        Path directoryTarget = temp.resolve("folder.csv");
        Files.createDirectory(directoryTarget);
        Files.writeString(directoryTarget.resolve("penjaga.txt"), "jangan hilang", StandardCharsets.UTF_8);
        assertThrows(java.io.IOException.class, () -> TaskHistoryExporter.write(
                directoryTarget, TaskHistoryExporter.Format.CSV, "Riwayat", "", List.of(),
                new TaskHistorySummary(0, 0, 0)));
        assertTrue(Files.exists(directoryTarget.resolve("penjaga.txt")));

        assertThrows(java.io.IOException.class, () -> TaskHistoryExporter.write(
                target, null, "Riwayat", "", List.of(), null));
        assertEquals("isi lama yang penting", Files.readString(target, StandardCharsets.UTF_8));

        assertEquals("'=2+5", TaskHistoryExporter.csvCell("=2+5"));
        assertEquals("'+SUM(A1:A2)", TaskHistoryExporter.csvCell("+SUM(A1:A2)"));
        assertEquals("'-1+1", TaskHistoryExporter.csvCell("-1+1"));
        assertEquals("'@cmd", TaskHistoryExporter.csvCell("@cmd"));
        assertEquals("biasa", TaskHistoryExporter.csvCell("biasa"));
    }

    @Test void extremeHistoryDateDoesNotThrowDateTimeException() {
        assertEquals(null, DateRange.endExclusive(LocalDate.MAX));
        assertThrows(IllegalArgumentException.class, () ->
                DateRange.parse("2026-13-40", "Tanggal akhir"));
        assertThrows(IllegalArgumentException.class, () ->
                DateRange.check(LocalDate.now().plusDays(1), LocalDate.now()));
    }

    @Test void csvAndPdfExportActuallyWriteFiles() throws Exception {
        var entry = new id.edu.homeschool.model.TaskProgressEntry("tugas-1", student.accountId(),
                id.edu.homeschool.model.TaskProgressAction.COMPLETED, "Selesai tepat waktu",
                java.time.Instant.now());
        entry.setTaskTitle("Latihan, bagian 1");
        entry.setSubjectName("Matematika");
        entry.setStudentName("Siswa Satu");

        Path csv = temp.resolve("ekspor.csv");
        TaskHistoryExporter.write(csv, TaskHistoryExporter.Format.CSV, "Riwayat tugas",
                "Semua tanggal", List.of(entry), new TaskHistorySummary(1, 1, 0));
        String csvText = Files.readString(csv, StandardCharsets.UTF_8);
        assertTrue(csvText.contains("\"Latihan, bagian 1\""), "Sel berkoma harus dikutip.");
        assertTrue(csvText.contains("Siswa Satu"));

        Path pdf = temp.resolve("ekspor.pdf");
        TaskHistoryExporter.write(pdf, TaskHistoryExporter.Format.PDF, "Riwayat tugas",
                "Semua tanggal", List.of(entry), new TaskHistorySummary(1, 1, 0));
        byte[] header = Files.readAllBytes(pdf);
        assertTrue(header.length > 500, "PDF harus berisi dokumen OpenPDF yang nyata.");
        assertEquals("%PDF", new String(header, 0, 4, StandardCharsets.US_ASCII));
    }

    @Test void passwordLengthBoundaries12To128() {
        String eleven = "a1".repeat(5) + "a";
        String twelve = "a1".repeat(6);
        String max = "a1".repeat(64);
        String tooLong = max + "a";
        assertThrows(IllegalArgumentException.class, () -> environment.auth.registerStudent(
                "Batas", "batas11@uji.test", eleven.toCharArray(), "SMP"));
        environment.auth.registerStudent("Batas", "batas12@uji.test", twelve.toCharArray(), "SMP");
        environment.auth.registerStudent("Batas", "batas128@uji.test", max.toCharArray(), "SMP");
        assertThrows(IllegalArgumentException.class, () -> environment.auth.registerStudent(
                "Batas", "batas129@uji.test", tooLong.toCharArray(), "SMP"));

        UserSession session = environment.auth.login("batas12@uji.test", twelve.toCharArray());
        environment.auth.changePassword(session.token(), twelve.toCharArray(), max.toCharArray());
        environment.auth.login("batas12@uji.test", max.toCharArray());
    }
}
