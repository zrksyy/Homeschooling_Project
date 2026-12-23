package id.edu.homeschool.ui;

import id.edu.homeschool.model.TaskHistorySummary;
import id.edu.homeschool.model.TaskProgressAction;
import id.edu.homeschool.model.TaskProgressEntry;
import id.edu.homeschool.service.DateRange;
import id.edu.homeschool.service.TaskHistoryExporter;
import id.edu.homeschool.ui.design.DataTable;
import id.edu.homeschool.ui.design.PageHeader;
import id.edu.homeschool.ui.design.StatCard;
import id.edu.homeschool.ui.design.Theme;
import id.edu.homeschool.ui.design.Ui;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * History of task status changes, with these features:
 * <ul>
 *   <li>the table reads names from the master tables (INNER JOIN), not raw IDs;</li>
 *   <li>a date range (YYYY-MM-DD) filters the table and the summary as soon as it is typed;</li>
 *   <li>a student can cancel a completion (a return); the DAO does the write in one transaction;</li>
 *   <li>a summary bar under the table shows COUNT and SUM computed by SQLite for the same rows;</li>
 *   <li>the rows on screen can be exported to CSV or PDF; the service writes the file.</li>
 * </ul>
 */
public final class TaskHistoryPage extends JPanel implements AppShell.Refreshable {

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))
                    .withZone(ZoneId.systemDefault());

    /** Everything the page needs from the rest of the application. */
    public interface Source {
        boolean hasScope();
        boolean canCancel();
        List<TaskProgressEntry> list(String keyword, LocalDate from, LocalDate to);
        TaskHistorySummary summary(String keyword, LocalDate from, LocalDate to);
        void cancel(String historyId);
        void export(String keyword, LocalDate from, LocalDate to, Path target, TaskHistoryExporter.Format format)
                throws IOException;
    }

    private final Source source;
    private final boolean editable;
    final DataTable<TaskProgressEntry> table;
    private final JButton cancelButton = Ui.button("Batalkan penyelesaian", Ui.Variant.DANGER);
    private final JTextField dateFrom = Ui.textField();
    private final JTextField dateTo = Ui.textField();
    private final JLabel filterMessage = Ui.subtle(" ");
    private final JButton exportCsv = Ui.button("Ekspor CSV", Ui.Variant.SECONDARY);
    private final JButton exportPdf = Ui.button("Ekspor PDF", Ui.Variant.SECONDARY);
    private final StatCard totalCard = new StatCard("Total riwayat", "—");
    private final StatCard doneCard = new StatCard("Selisih selesai (filter aktif)", "—");
    private final StatCard cancelledCard = new StatCard("Penyelesaian dibatalkan", "—");

    public TaskHistoryPage(Workspace workspace) {
        this(new WorkspaceSource(workspace));
    }

    /** Used by the application through {@link #TaskHistoryPage(Workspace)} and by the screenshot tool. */
    public TaskHistoryPage(Source source) {
        super(new BorderLayout(0, Theme.SPACE_4));
        this.source = source;
        this.editable = source.canCancel();
        setBackground(Theme.CANVAS);
        setOpaque(false);

        PageHeader header = new PageHeader("Riwayat tugas",
                "Catatan perubahan status tugas yang tersimpan sebagai transaksi basis data.");
        table = new DataTable<>(
                new String[]{"Waktu", "Tugas", "Mata pelajaran", "Aksi", "Catatan", "Siswa"},
                () -> load(""),
                entry -> new Object[]{TIME_FORMAT.format(entry.getRecordedAt()), entry.getTaskTitle(),
                        entry.getSubjectName(), entry.getActionLabel(), entry.getNote(), entry.getStudentName()});
        table.setEmptyState("Belum ada riwayat tugas",
                "Riwayat muncul setelah siswa menandai tugas selesai atau membukanya kembali.");
        table.setColumnRenderer(3, DataTable.statusRenderer());
        // Widths in the order of the columns above; the status and the note need the most room.
        int[] widths = {150, 190, 170, 190, 320, 150};
        for (int column = 0; column < widths.length; column++) {
            table.table().getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
        }
        table.enableServerSearch(this::load);
        table.setHint("Pencarian berjalan langsung dengan query LIKE pada SQLite.");

        if (editable) {
            cancelButton.setEnabled(false);
            cancelButton.setToolTipText("Membatalkan penyelesaian tugas yang dipilih");
            cancelButton.addActionListener(event -> cancelSelected());
            table.addAction(cancelButton);
            table.table().getSelectionModel().addListSelectionListener(event -> updateCancelButton());
        }

        configureDateField(dateFrom, "Dari");
        configureDateField(dateTo, "Sampai");
        exportCsv.setToolTipText("Simpan baris yang tampil ke berkas CSV");
        exportPdf.setToolTipText("Simpan baris yang tampil dan ringkasannya ke berkas PDF");
        exportCsv.addActionListener(event -> exportFile(TaskHistoryExporter.Format.CSV));
        exportPdf.addActionListener(event -> exportFile(TaskHistoryExporter.Format.PDF));

        JPanel filterBar = new JPanel(new BorderLayout(Theme.SPACE_3, 0));
        filterBar.setOpaque(false);
        JPanel dates = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.SPACE_2, 0));
        dates.setOpaque(false);
        dates.add(Ui.muted("Dari"));
        dates.add(dateFrom);
        dates.add(Ui.muted("Sampai"));
        dates.add(dateTo);
        dates.add(filterMessage);
        JPanel exports = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.SPACE_2, 0));
        exports.setOpaque(false);
        exports.add(exportCsv);
        exports.add(exportPdf);
        filterBar.add(dates, BorderLayout.CENTER);
        filterBar.add(exports, BorderLayout.EAST);

        JPanel summary = new JPanel(new GridLayout(1, 3, Theme.SPACE_4, 0));
        summary.setOpaque(false);
        summary.add(totalCard);
        summary.add(doneCard);
        summary.add(cancelledCard);

        JPanel top = new JPanel(new BorderLayout(0, Theme.SPACE_3));
        top.setOpaque(false);
        top.add(header, BorderLayout.NORTH);
        top.add(filterBar, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(table, BorderLayout.CENTER);
        add(summary, BorderLayout.SOUTH);
        refresh();
    }

    private void configureDateField(JTextField field, String caption) {
        field.setToolTipText(caption + " tanggal, format YYYY-MM-DD. Kosongkan untuk tanpa batas.");
        // Glass fields report a zero width by default, so the flow layout needs an explicit size.
        field.setPreferredSize(new java.awt.Dimension(150, Theme.CONTROL_HEIGHT));
        if (field instanceof id.edu.homeschool.ui.design.ModernTextField modern) {
            modern.setPlaceholder("YYYY-MM-DD");
        }
        // Debounced: typing a date fires one event per character, and each refresh runs two
        // SQLite queries (list + COUNT/SUM). Wait until typing pauses before querying.
        javax.swing.Timer debounce = new javax.swing.Timer(200, event -> table.refresh());
        debounce.setRepeats(false);
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { debounce.restart(); }
            @Override public void removeUpdate(DocumentEvent event) { debounce.restart(); }
            @Override public void changedUpdate(DocumentEvent event) { debounce.restart(); }
        });
    }

    /** The date range typed by the user; throws when a date is not in YYYY-MM-DD form. */
    private LocalDate[] currentRange() {
        LocalDate from = DateRange.parse(dateFrom.getText(), "Tanggal awal");
        LocalDate to = DateRange.parse(dateTo.getText(), "Tanggal akhir");
        DateRange.check(from, to);
        return new LocalDate[]{from, to};
    }

    /** Loads the rows and the summary for the same keyword and date range, so both always agree. */
    private List<TaskProgressEntry> load(String keyword) {
        if (!source.hasScope()) {
            updateSummary(new TaskHistorySummary(0, 0, 0));
            return List.of();
        }
        LocalDate[] range;
        try {
            range = currentRange();
        } catch (IllegalArgumentException exception) {
            showFilterMessage(exception.getMessage());
            updateSummary(new TaskHistorySummary(0, 0, 0));
            return List.of();
        }
        showFilterMessage(null);
        List<TaskProgressEntry> rows = source.list(keyword, range[0], range[1]);
        updateSummary(source.summary(keyword, range[0], range[1]));
        return rows;
    }

    private void showFilterMessage(String message) {
        filterMessage.setText(message == null ? " " : message);
        filterMessage.setForeground(message == null ? Theme.TEXT_MUTED : Theme.DANGER);
    }

    private void updateSummary(TaskHistorySummary summary) {
        totalCard.setValue(String.valueOf(summary.totalRows()));
        doneCard.setValue(String.valueOf(summary.currentlyDone()));
        cancelledCard.setValue(String.valueOf(summary.cancelledRows()));
        totalCard.setHint("COUNT dari tabel riwayat");
        doneCard.setHint("SUM: +1 selesai, -1 dibuka kembali");
        cancelledCard.setHint("SUM: baris pembatalan");
    }

    private void updateCancelButton() {
        TaskProgressEntry selected = table.selected();
        cancelButton.setEnabled(selected != null && selected.getAction() == TaskProgressAction.COMPLETED);
    }

    private void cancelSelected() {
        TaskProgressEntry selected = table.selected();
        if (selected == null) return;
        int choice = JOptionPane.showConfirmDialog(this,
                "Batalkan penyelesaian tugas \"" + selected.getTaskTitle() + "\"?\n"
                        + "Tugas akan kembali berstatus belum selesai dan riwayat baru dicatat.",
                "Batalkan penyelesaian", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            source.cancel(selected.getId());
        } catch (RuntimeException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Tidak dapat dibatalkan",
                    JOptionPane.ERROR_MESSAGE);
        }
        table.refresh();
    }

    /** Asks for a file name, then lets the service write the rows currently on screen. */
    private void exportFile(TaskHistoryExporter.Format format) {
        LocalDate[] range;
        try {
            range = currentRange();
        } catch (IllegalArgumentException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Tanggal tidak valid",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        String extension = format == TaskHistoryExporter.Format.CSV ? ".csv" : ".pdf";
        // The native save dialog is used because Swing's file chooser repaints its drive and folder
        // list with stale text when the cursor moves over it, which made the names overlap.
        java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
        java.awt.FileDialog dialog = new java.awt.FileDialog(
                owner instanceof java.awt.Frame frame ? frame : null, "Simpan riwayat tugas", java.awt.FileDialog.SAVE);
        dialog.setFile("riwayat-tugas-" + LocalDate.now() + extension);
        dialog.setFilenameFilter((directory, name) -> name.toLowerCase(Locale.ROOT).endsWith(extension));
        dialog.setVisible(true);
        if (dialog.getFile() == null) return;

        Path target = Path.of(dialog.getDirectory(), dialog.getFile());
        if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(extension)) {
            target = target.resolveSibling(target.getFileName() + extension);
        }
        if (Files.exists(target) && JOptionPane.showConfirmDialog(this,
                "Berkas " + target.getFileName() + " sudah ada. Timpa berkas ini?", "Timpa berkas",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            source.export(table.searchText(), range[0], range[1], target, format);
            JOptionPane.showMessageDialog(this, "Riwayat tersimpan di:\n" + target, "Ekspor berhasil",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | RuntimeException exception) {
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Ekspor gagal",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void refresh() {
        table.setEmptyState(source.hasScope() ? "Belum ada riwayat tugas" : "Belum ada siswa terpilih",
                source.hasScope()
                        ? "Riwayat muncul setelah siswa menandai tugas selesai atau membukanya kembali."
                        : "Pilih siswa pada bagian atas halaman untuk melihat riwayat tugasnya.");
        exportCsv.setEnabled(source.hasScope());
        exportPdf.setEnabled(source.hasScope());
        table.refresh();
        updateCancelButton();
    }

    /** The application's source: every call goes through the service, which checks the session. */
    private static final class WorkspaceSource implements Source {
        private final Workspace workspace;

        WorkspaceSource(Workspace workspace) { this.workspace = workspace; }

        @Override public boolean hasScope() { return workspace.hasScope(); }
        @Override public boolean canCancel() { return workspace.isStudent(); }

        @Override public List<TaskProgressEntry> list(String keyword, LocalDate from, LocalDate to) {
            return workspace.learning().taskHistory(workspace.session().token(), workspace.studentId(),
                    keyword == null || keyword.isBlank() ? null : keyword.trim(), from, to);
        }

        @Override public TaskHistorySummary summary(String keyword, LocalDate from, LocalDate to) {
            return workspace.learning().taskHistorySummary(workspace.session().token(), workspace.studentId(),
                    keyword == null || keyword.isBlank() ? null : keyword.trim(), from, to);
        }

        @Override public void cancel(String historyId) {
            workspace.learning().voidTaskCompletion(workspace.session().token(), historyId);
            // Other pages (dashboard, progress) show the same tasks, so they must reload as well.
            workspace.notifyListeners();
        }

        @Override public void export(String keyword, LocalDate from, LocalDate to, Path target,
                TaskHistoryExporter.Format format) throws IOException {
            workspace.learning().exportTaskHistory(workspace.session().token(), workspace.studentId(),
                    keyword == null || keyword.isBlank() ? null : keyword.trim(), from, to, target, format);
        }
    }
}
