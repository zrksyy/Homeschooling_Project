package id.edu.homeschool.view;

import java.util.ArrayList;
import java.util.List;

/**
 * Small lookups that several pages share. The helpers only read the stored records, so the
 * pages keep showing the same information as before.
 */
final class Lookups {

    private Lookups() { }

    /** The name of a subject, or a readable fallback when it is not available. */
    static String subjectName(Workspace workspace, String subjectId) {
        try {
            String name = workspace.subjectNames().get(subjectId);
            if (name != null) return name;
        } catch (RuntimeException exception) {
            // The subject list is not readable, so the fallback below is used.
        }
        return "Mata pelajaran tidak tersedia";
    }

    /** The distinct names of the subjects of the current scope, used by the column filters. */
    static List<String> subjectNames(Workspace workspace) {
        List<String> names = new ArrayList<>();
        try {
            for (String name : workspace.subjectNames().values()) {
                if (!names.contains(name)) names.add(name);
            }
        } catch (RuntimeException exception) {
            // The options stay empty when the data cannot be read.
        }
        return names;
    }

    /** Formats a moment in the Indonesian date format used by the connection pages. */
    static String moment(java.time.Instant instant) {
        if (instant == null) return "—";
        return java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")
                .withLocale(java.util.Locale.forLanguageTag("id"))
                .withZone(java.time.ZoneId.systemDefault())
                .format(instant);
    }

    /** Formats a date the Indonesian way used across the tables, for example "24 Des 2026". */
    static String date(java.time.LocalDate date) {
        if (date == null) return "—";
        return java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy")
                .withLocale(java.util.Locale.forLanguageTag("id"))
                .format(date);
    }

    /** Formats a percentage with one decimal and the Indonesian decimal comma. */
    static String percent(double value) {
        return String.format(java.util.Locale.forLanguageTag("id"), "%.1f%%", value);
    }

    /** The status of a request as the teacher sees it. */
    static String teacherStatus(id.edu.homeschool.model.ConnectionRequestStatus status) {
        return switch (status) {
            case PENDING -> "Menunggu";
            case APPROVED -> "Disetujui";
            case REJECTED -> "Ditolak";
        };
    }

    /** The status of a request as the student sees it. */
    static String studentStatus(id.edu.homeschool.model.ConnectionRequestStatus status) {
        return switch (status) {
            case PENDING -> "Menunggu";
            case APPROVED -> "Terhubung";
            case REJECTED -> "Ditolak";
        };
    }
}
