package id.edu.homeschool.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import id.edu.homeschool.model.TaskHistorySummary;
import id.edu.homeschool.model.TaskProgressEntry;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Writes the task history to a file. This class owns every file operation of the export, so the UI
 * only chooses the path; the file is written here and removed again if the write fails.
 *
 * <p>CSV is written as UTF-8 with a byte-order mark so Excel shows Indonesian letters correctly.
 * PDF uses OpenPDF (com.github.librepdf:openpdf).</p>
 */
public final class TaskHistoryExporter {

    /** The two export formats offered by the history page. */
    public enum Format { CSV, PDF }

    static final String[] HEADERS = {"Waktu", "Tugas", "Mata pelajaran", "Aksi", "Catatan", "Siswa"};
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"))
                    .withZone(ZoneId.systemDefault());

    private TaskHistoryExporter() { }

    /**
     * Writes {@code rows} to {@code target} in the requested format. A failed write leaves no partial
     * file behind.
     */
    public static void write(Path target, Format format, String title, String rangeText,
            List<TaskProgressEntry> rows, TaskHistorySummary summary) throws IOException {
        if (target == null) throw new IOException("Lokasi berkas wajib dipilih.");
        if (format == null) throw new IOException("Format ekspor wajib dipilih.");
        List<TaskProgressEntry> safeRows = rows == null ? List.of() : rows;
        TaskHistorySummary safeSummary = summary == null ? new TaskHistorySummary(0, 0, 0) : summary;
        String safeTitle = title == null ? "Riwayat tugas" : title;
        String safeRange = rangeText == null ? "" : rangeText;
        // Write beside the target first and only move over it after a complete write, so a
        // failed export can never delete or truncate a file the user already had there.
        Path directory = target.toAbsolutePath().getParent();
        Path temporary = Files.createTempFile(directory, ".riwayat-tugas-", ".tmp");
        try {
            if (format == Format.PDF) {
                writePdf(temporary, safeTitle, safeRange, safeRows, safeSummary);
            } else {
                writeCsv(temporary, safeRows);
            }
            try {
                Files.move(temporary, target, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException exception) {  // DocumentException is a RuntimeException in OpenPDF
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanup) {
                exception.addSuppressed(cleanup);
            }
            if (exception instanceof IOException io) {
                throw new IOException("Berkas tidak dapat disimpan: " + io.getMessage(), io);
            }
            throw new IOException("Berkas tidak dapat disimpan: " + exception.getMessage(), exception);
        }
    }

    static void writeCsv(Path target, List<TaskProgressEntry> rows) throws IOException {
        StringBuilder text = new StringBuilder("\uFEFF");
        appendCsvLine(text, List.of(HEADERS));
        for (TaskProgressEntry row : rows) {
            appendCsvLine(text, List.of(
                    TIME.format(row.getRecordedAt()), row.getTaskTitle(), row.getSubjectName(),
                    row.getActionLabel(), row.getNote(), row.getStudentName()));
        }
        Files.writeString(target, text, StandardCharsets.UTF_8);
    }

    private static void appendCsvLine(StringBuilder text, List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) text.append(',');
            text.append(csvCell(values.get(index)));
        }
        text.append("\r\n");
    }

    /** Quotes a value when it holds a comma, a quote or a line break, and doubles any quote inside. */
    static String csvCell(String value) {
        String safe = value == null ? "" : value;
        // Neutralise spreadsheet formula injection: a cell that starts with =, +, - or @
        // (after optional blanks) would otherwise run as a formula when opened in Excel.
        String stripped = safe.stripLeading();
        if (!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0) {
            safe = "'" + safe;
        }
        boolean quote = safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0
                || safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0;
        return quote ? "\"" + safe.replace("\"", "\"\"") + "\"" : safe;
    }

    static void writePdf(Path target, String title, String rangeText, List<TaskProgressEntry> rows,
            TaskHistorySummary summary) throws IOException, DocumentException {
        Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 9);

        Document document = new Document(PageSize.A4.rotate(), 36, 36, 40, 36);
        try (OutputStream out = Files.newOutputStream(target)) {
            PdfWriter.getInstance(document, out);
            document.addTitle(title);
            document.open();
            document.add(new Paragraph(title, heading));
            document.add(new Paragraph(rangeText, FontFactory.getFont(FontFactory.HELVETICA, 10)));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(HEADERS.length);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{14, 20, 16, 14, 26, 12});
            table.setHeaderRows(1);
            for (String header : HEADERS) {
                table.addCell(new PdfPCell(new Phrase(header, bold)));
            }
            for (TaskProgressEntry row : rows) {
                String[] values = {
                        TIME.format(row.getRecordedAt()), row.getTaskTitle(), row.getSubjectName(),
                        row.getActionLabel(), row.getNote(), row.getStudentName()};
                for (String value : values) {
                    table.addCell(new PdfPCell(new Phrase(value == null ? "" : value, normal)));
                }
            }
            document.add(table);
            document.add(new Paragraph(" "));
            document.add(new Paragraph(String.format(Locale.ROOT,
                    "Total riwayat: %d   |   Selisih penyelesaian pada filter: %d   |   Penyelesaian dibatalkan: %d",
                    summary.totalRows(), summary.currentlyDone(), summary.cancelledRows()), bold));
            // Closing the document writes the PDF into the stream; the stream closes after it.
            document.close();
        }
    }
}
