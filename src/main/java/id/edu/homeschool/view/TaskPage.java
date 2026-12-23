package id.edu.homeschool.view;

import id.edu.homeschool.model.LearningTask;
import id.edu.homeschool.model.Subject;
import id.edu.homeschool.service.LearningWorkspaceService;
import id.edu.homeschool.view.design.DataTable;
import id.edu.homeschool.view.design.DetailDialog;
import id.edu.homeschool.view.design.Dialogs;
import id.edu.homeschool.view.design.FormDialog;
import id.edu.homeschool.view.design.Theme;
import id.edu.homeschool.view.design.Ui;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComponent;

/** Tugas page: assignments with a due date, the target student and the full instructions. */
public final class TaskPage extends LearningTablePage<LearningTask> {

    final TaskStatusSummary statusSummary;

    public TaskPage(Workspace workspace) {
        super(workspace, "Tugas",
                "Tugas yang perlu diselesaikan beserta tenggat, target siswa, dan status pengerjaannya.",
                new String[]{"Tugas", "Mata pelajaran", "Siswa", "Tenggat", "Status"},
                current -> current.learning().tasks(current.session().token(), current.studentId()),
                (current, task) -> new Object[]{task.getTitle(),
                        Lookups.subjectName(current, task.getSubjectId()),
                        current.studentName(), Lookups.date(task.getDueDate()), task.getStatusLabel()},
                "Belum ada tugas",
                "Tambahkan tugas pertama agar siswa tahu apa yang perlu diselesaikan.");
        table.setColumnRenderer(3, DataTable.dateRenderer());
        table.setColumnRenderer(4, DataTable.statusRenderer());
        // The search box on this page runs a live LIKE query through Service -> DAO -> SQLite.
        table.enableServerSearch(keyword -> workspace.hasScope()
                ? workspace.learning().searchTasks(workspace.session().token(), workspace.studentId(), keyword)
                : List.of());
        table.addFilter("Mata pelajaran", () -> Lookups.subjectNames(workspace),
                task -> Lookups.subjectName(workspace, task.getSubjectId()));

        statusSummary = new TaskStatusSummary(workspace);
        remove(header);
        javax.swing.JPanel top = Ui.transparent(new java.awt.BorderLayout(0, Theme.SPACE_3));
        top.add(header, java.awt.BorderLayout.NORTH);
        top.add(statusSummary, java.awt.BorderLayout.CENTER);
        add(top, java.awt.BorderLayout.NORTH);
        refresh();
    }

    @Override public void refresh() {
        super.refresh();
        // The summary counts the rows the table just loaded instead of querying them again.
        // With an active server search those rows are only the matches, while the summary
        // must keep counting every task, so it loads its own list in that case.
        if (statusSummary != null) {
            statusSummary.refresh(table.searchText().isBlank() ? loadedItems() : null);
        }
    }

    @Override protected void contributeActions(DataTable<LearningTask> table) {
        JButton view = Ui.button("Lihat tugas", Ui.Variant.SECONDARY);
        view.addActionListener(event -> showDetail());
        table.addAction(view);
        if (workspace.isStudent()) {
            JButton toggle = Ui.button("Tandai selesai", Ui.Variant.SECONDARY);
            toggle.setToolTipText("Menandai tugas selesai atau membukanya kembali");
            table.table().getSelectionModel().addListSelectionListener(event -> {
                LearningTask selected = selectedRecord();
                toggle.setText(selected != null && selected.isCompleted()
                        ? "Tandai belum selesai" : "Tandai selesai");
            });
            toggle.addActionListener(event -> toggleCompletion());
            addToolbarAction(toggle);
        }
    }

    /** Opens the instruction sheet of the selected assignment. */
    private void showDetail() {
        LearningTask selected = selectedRecord();
        if (selected == null) {
            Dialogs.info(this, "Belum ada pilihan", "Pilih satu tugas pada tabel sebelum membuka detailnya.");
            return;
        }
        List<JComponent> badges = new ArrayList<>();
        badges.add(Ui.badge(selected.getStatusLabel(), Theme.statusOf(selected.getStatusLabel())));
        if (workspace.isDemo(LearningWorkspaceService.TYPE_TASK, selected.getId())) badges.add(Ui.tag("Data demo"));
        DetailDialog.show(this, selected.getTitle(),
                "Mata pelajaran " + Lookups.subjectName(workspace, selected.getSubjectId()),
                DetailDialog.sections(
                        new DetailDialog.Section("Instruksi", selected.getInstructions()),
                        new DetailDialog.Section("Tenggat", Lookups.date(selected.getDueDate())),
                        new DetailDialog.Section("Siswa target", workspace.studentName()),
                        new DetailDialog.Section("Status", selected.getStatusLabel())),
                badges);
    }

    private void toggleCompletion() {
        LearningTask selected = selectedRecord();
        if (selected == null) {
            Dialogs.info(this, "Belum ada pilihan", "Pilih satu tugas pada tabel sebelum menandai statusnya.");
            return;
        }
        try {
            boolean next = !selected.isCompleted();
            workspace.learning().setTaskCompleted(workspace.session().token(), selected.getId(), next);
            Dialogs.success(this, "Status tugas diperbarui",
                    next ? "Tugas ditandai selesai." : "Tugas dikembalikan ke daftar yang belum selesai.");
            refresh();
        } catch (RuntimeException exception) {
            Dialogs.error(this, "Status tugas tidak dapat diubah", Dialogs.friendly(exception));
        }
    }

    @Override protected String entityName() { return "Tugas"; }

    @Override protected String resourceType() { return LearningWorkspaceService.TYPE_TASK; }

    @Override protected List<FormDialog.Field> formFields(LearningTask current) {
        List<Subject> subjects = workspace.learning().subjects(workspace.session().token(), workspace.studentId());
        if (subjects.isEmpty()) throw new IllegalStateException("Buat mata pelajaran terlebih dahulu.");
        Subject selected = current == null ? subjects.getFirst()
                : subjects.stream().filter(subject -> subject.getId().equals(current.getSubjectId())).findFirst().orElse(subjects.getFirst());
        return FormDialog.fields(
                FormDialog.Field.text("title", "Judul tugas", current == null ? "" : current.getTitle()),
                FormDialog.Field.choice("subject", "Mata pelajaran", subjects, selected),
                FormDialog.Field.text("due", "Tenggat (YYYY-MM-DD)",
                        current == null ? LocalDate.now().plusDays(7).toString() : current.getDueDate().toString()),
                FormDialog.Field.multiline("instructions", "Instruksi tugas",
                        current == null ? "" : current.getInstructions(), 6));
    }

    @Override protected void persist(LearningTask existing, Map<String, Object> values) {
        Subject subject = FormDialog.choice(values, "subject");
        String title = FormDialog.text(values, "title");
        LocalDate due = parseDate(FormDialog.text(values, "due"), "Tenggat");
        String instructions = FormDialog.text(values, "instructions");
        if (subject == null) throw new IllegalArgumentException("Mata pelajaran wajib dipilih.");
        LearningTask record = new LearningTask(title, subject.getId(), due, instructions);
        if (existing != null) {
            record.setId(existing.getId());
            record.setCompleted(existing.isCompleted());
        }
        workspace.learning().saveTask(workspace.session().token(), workspace.studentId(), record);
    }
}
