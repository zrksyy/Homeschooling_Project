package id.edu.homeschool.view;

import id.edu.homeschool.model.LearningGoal;
import id.edu.homeschool.service.LearningWorkspaceService;
import id.edu.homeschool.view.design.DataTable;
import id.edu.homeschool.view.design.Dialogs;
import id.edu.homeschool.view.design.FormDialog;
import id.edu.homeschool.view.design.Theme;
import id.edu.homeschool.view.design.Ui;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;

/** Target page: learning goals with a target date. */
public final class GoalPage extends LearningTablePage<LearningGoal> {

    final GoalProgressSummary progressSummary;

    public GoalPage(Workspace workspace) {
        super(workspace, "Target belajar",
                "Sasaran belajar yang ditetapkan beserta tanggal target dan capainya.",
                new String[]{"Target", "Tanggal", "Status"},
                current -> current.learning().goals(current.session().token(), current.studentId()),
                (current, goal) -> new Object[]{goal.getDescription(), Lookups.date(goal.getTargetDate()), goal.getStatusLabel()},
                "Belum ada target",
                "Tetapkan target belajar pertama agar perkembangan siswa dapat diukur.");
        table.setColumnRenderer(1, DataTable.dateRenderer());
        table.setColumnRenderer(2, DataTable.statusRenderer());
        table.addFilter("Status", List.of("Tercapai", "Dalam proses"),
                goal -> goal.getStatusLabel());

        if (workspace.isTeacher()) {
            JButton toggle = Ui.button("Tandai tercapai", Ui.Variant.SECONDARY);
            toggle.setToolTipText("Menandai target yang sudah tercapai atau membatalkannya");
            table.table().getSelectionModel().addListSelectionListener(event -> {
                LearningGoal selected = selectedRecord();
                toggle.setText(selected != null && selected.isAchieved()
                        ? "Batalkan tanda tercapai" : "Tandai tercapai");
            });
            toggle.addActionListener(event -> toggleAchievement());
            addToolbarAction(toggle);
        }

        progressSummary = new GoalProgressSummary(workspace);
        remove(header);
        javax.swing.JPanel top = Ui.transparent(new java.awt.BorderLayout(0, Theme.SPACE_3));
        top.add(header, java.awt.BorderLayout.NORTH);
        top.add(progressSummary, java.awt.BorderLayout.CENTER);
        add(top, java.awt.BorderLayout.NORTH);
        refresh();
    }

    @Override public void refresh() {
        super.refresh();
        if (progressSummary != null) progressSummary.refresh(loadedItems());
    }

    private void toggleAchievement() {
        LearningGoal selected = selectedRecord();
        if (selected == null) {
            Dialogs.info(this, "Belum ada pilihan", "Pilih satu target pada tabel sebelum mengubah statusnya.");
            return;
        }
        try {
            boolean next = !selected.isAchieved();
            workspace.learning().setGoalAchieved(workspace.session().token(), selected.getId(), next);
            Dialogs.success(this, "Status target diperbarui",
                    next ? "Target ditandai sudah tercapai." : "Target dikembalikan ke daftar yang belum tercapai.");
            refresh();
        } catch (RuntimeException exception) {
            Dialogs.error(this, "Status target tidak dapat diubah", Dialogs.friendly(exception));
        }
    }

    @Override protected String entityName() { return "Target"; }

    @Override protected String resourceType() { return LearningWorkspaceService.TYPE_GOAL; }

    @Override protected List<FormDialog.Field> formFields(LearningGoal current) {
        return FormDialog.fields(
                FormDialog.Field.text("description", "Deskripsi target", current == null ? "" : current.getDescription()),
                FormDialog.Field.text("date", "Tanggal target (YYYY-MM-DD)",
                        current == null ? LocalDate.now().plusDays(14).toString() : current.getTargetDate().toString()));
    }

    @Override protected void persist(LearningGoal existing, Map<String, Object> values) {
        String description = FormDialog.text(values, "description");
        LocalDate date = parseDate(FormDialog.text(values, "date"), "Tanggal target");
        // Edit a copy: mutating the table's object before validation/save succeeded left the
        // screen showing unsaved values when the save was rejected.
        LearningGoal record = new LearningGoal(description, date);
        if (existing != null) {
            record.setId(existing.getId());
            record.setAchieved(existing.isAchieved());
        }
        workspace.learning().saveGoal(workspace.session().token(), workspace.studentId(), record);
    }
}
