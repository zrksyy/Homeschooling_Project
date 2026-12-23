package id.edu.homeschool.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * Parses the date filter typed by the user (YYYY-MM-DD) and turns it into instants for the DAO.
 * The day boundaries follow the computer's time zone, so "19 Desember" means that day on this
 * machine, while the database keeps the instants in UTC.
 */
public final class DateRange {

    private DateRange() { }

    /** Returns the date, or null when the text is blank (meaning: no limit on that side). */
    public static LocalDate parse(String text, String label) {
        if (text == null || text.isBlank()) return null;
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException(label + " harus memakai format YYYY-MM-DD, contoh 2026-12-19.");
        }
    }

    /** Checks that the start is not after the end when both are given. */
    public static void check(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Tanggal awal tidak boleh setelah tanggal akhir.");
        }
    }

    /** The inclusive start instant of {@code from}, or null when there is no lower limit. */
    public static Instant start(LocalDate from) {
        if (from == null) return null;
        try {
            return from.atStartOfDay(ZoneId.systemDefault()).toInstant();
        } catch (java.time.DateTimeException | ArithmeticException exception) {
            throw new IllegalArgumentException("Tanggal awal di luar rentang yang dapat diproses.");
        }
    }

    /**
     * The first instant after {@code to}, or null when there is no upper limit. The largest
     * representable day has no next day, so it is treated as unbounded instead of letting a
     * {@code DateTimeException} escape to the caller (for example the event thread).
     */
    public static Instant endExclusive(LocalDate to) {
        if (to == null || to.equals(LocalDate.MAX)) return null;
        return to.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    /** A readable description for the export header, such as "19-12-2026 s.d. 20-12-2026". */
    public static String describe(LocalDate from, LocalDate to) {
        if (from == null && to == null) return "Semua tanggal";
        if (from == null) return "Sampai " + to;
        if (to == null) return "Mulai " + from;
        return from + " s.d. " + to;
    }
}
