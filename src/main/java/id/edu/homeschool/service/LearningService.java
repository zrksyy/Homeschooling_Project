package id.edu.homeschool.service;

import id.edu.homeschool.model.Evaluation;
import id.edu.homeschool.model.LearningGoal;
import id.edu.homeschool.model.LearningMaterial;
import id.edu.homeschool.model.LearningTask;
import id.edu.homeschool.model.Pengajar;
import id.edu.homeschool.model.Siswa;
import id.edu.homeschool.model.StudySession;
import id.edu.homeschool.model.Subject;
import id.edu.homeschool.dao.ApplicationDaos;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/** Application logic shared by Swing pages; all persistent access goes through daos. */
public final class LearningService {
    private final ApplicationDaos daos;

    public LearningService(ApplicationDaos daos) { this.daos = Objects.requireNonNull(daos); }
    public ApplicationDaos daos() { return daos; }
    public List<Siswa> students() { return daos.students().findAll(); }
    public Siswa saveStudent(Siswa value) { return daos.students().save(value); }
    public boolean deleteStudent(String id) {
        if (sessions().stream().anyMatch(session -> session.getStudentId().equals(id)))
            throw new IllegalStateException("Siswa masih terhubung dengan jadwal belajar.");
        return daos.students().deleteById(id);
    }
    public List<Pengajar> teachers() { return daos.teachers().findAll(); }
    public Pengajar saveTeacher(Pengajar value) { return daos.teachers().save(value); }
    public boolean deleteTeacher(String id) {
        if (sessions().stream().anyMatch(session -> session.getTeacherId().equals(id)))
            throw new IllegalStateException("Pengajar masih terhubung dengan jadwal belajar.");
        return daos.teachers().deleteById(id);
    }
    public List<Subject> subjects() { return daos.subjects().findAll(); }
    public Subject saveSubject(Subject value) { return daos.subjects().save(value); }
    public boolean deleteSubject(String id) {
        boolean inUse = materials().stream().anyMatch(x -> x.getSubjectId().equals(id))
                || sessions().stream().anyMatch(x -> x.getSubjectId().equals(id))
                || tasks().stream().anyMatch(x -> x.getSubjectId().equals(id))
                || evaluations().stream().anyMatch(x -> x.getSubjectId().equals(id));
        if (inUse) throw new IllegalStateException("Mata pelajaran masih digunakan oleh materi, jadwal, tugas, atau evaluasi.");
        return daos.subjects().deleteById(id);
    }
    public List<LearningMaterial> materials() { return daos.materials().findAll(); }
    public LearningMaterial saveMaterial(LearningMaterial value) { requireSubject(value.getSubjectId()); return daos.materials().save(value); }
    public boolean deleteMaterial(String id) { return daos.materials().deleteById(id); }
    public List<StudySession> sessions() { return daos.sessions().findAll(); }
    public StudySession saveSession(StudySession value) {
        requireSubject(value.getSubjectId());
        requireStudent(value.getStudentId());
        requireTeacher(value.getTeacherId());
        return daos.sessions().save(value);
    }
    public boolean deleteSession(String id) { return daos.sessions().deleteById(id); }
    public List<LearningTask> tasks() { return daos.tasks().findAll(); }
    public LearningTask saveTask(LearningTask value) { requireSubject(value.getSubjectId()); return daos.tasks().save(value); }
    public boolean deleteTask(String id) { return daos.tasks().deleteById(id); }
    public List<LearningGoal> goals() { return daos.goals().findAll(); }
    public LearningGoal saveGoal(LearningGoal value) { return daos.goals().save(value); }
    public boolean deleteGoal(String id) { return daos.goals().deleteById(id); }
    public List<Evaluation> evaluations() { return daos.evaluations().findAll(); }
    public Evaluation saveEvaluation(Evaluation value) { requireSubject(value.getSubjectId()); return daos.evaluations().save(value); }
    public boolean deleteEvaluation(String id) { return daos.evaluations().deleteById(id); }

    public DashboardSummary dashboard() {
        LocalDate today = LocalDate.now();
        List<LearningTask> tasks = tasks();
        List<LearningGoal> goals = goals();
        List<Evaluation> evaluations = evaluations();
        return new DashboardSummary(subjects().size(), students().size(), teachers().size(),
                (int) sessions().stream().filter(x -> today.equals(x.getDate())).count(),
                (int) tasks.stream().filter(x -> !x.isCompleted()).count(),
                (int) tasks.stream().filter(x -> x.isOverdue(today)).count(),
                (int) goals.stream().filter(LearningGoal::isAchieved).count(), goals.size(), averagePercent(evaluations));
    }

    public ProgressSummary progress(String subjectId, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) throw new IllegalArgumentException("Tanggal awal filter tidak boleh melewati tanggal akhir.");
        Predicate<String> matchesSubject = id -> subjectId == null || subjectId.isBlank() || subjectId.equals(id);
        List<LearningTask> tasks = tasks().stream().filter(x -> matchesSubject.test(x.getSubjectId()) && inRange(x.getDueDate(), from, to)).toList();
        List<LearningGoal> goals = goals().stream().filter(x -> inRange(x.getTargetDate(), from, to)).toList();
        List<Evaluation> evaluations = evaluations().stream().filter(x -> matchesSubject.test(x.getSubjectId()) && inRange(x.getDate(), from, to)).toList();
        double averageScore = evaluations.stream().mapToDouble(Evaluation::getScore).average().orElse(0);
        double averageMaximum = evaluations.stream().mapToDouble(Evaluation::getMaximumScore).average().orElse(0);
        return new ProgressSummary((int) tasks.stream().filter(LearningTask::isCompleted).count(), tasks.size(),
                (int) goals.stream().filter(LearningGoal::isAchieved).count(), goals.size(), evaluations.size(),
                averageScore, averageMaximum, averagePercent(evaluations));
    }

    private void requireSubject(String id) {
        if (daos.subjects().findById(id).isEmpty()) throw new IllegalArgumentException("Mata pelajaran yang dipilih tidak ditemukan.");
    }
    private void requireStudent(String id) {
        if (daos.students().findById(id).isEmpty()) throw new IllegalArgumentException("Siswa yang dipilih tidak ditemukan.");
    }
    private void requireTeacher(String id) {
        if (daos.teachers().findById(id).isEmpty()) throw new IllegalArgumentException("Pengajar yang dipilih tidak ditemukan.");
    }
    private static boolean inRange(LocalDate value, LocalDate from, LocalDate to) {
        return value != null && (from == null || !value.isBefore(from)) && (to == null || !value.isAfter(to));
    }
    private static double averagePercent(List<Evaluation> evaluations) {
        return evaluations.stream().mapToDouble(Evaluation::getPercentage).average().orElse(0);
    }
}
