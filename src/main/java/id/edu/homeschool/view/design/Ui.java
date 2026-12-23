package id.edu.homeschool.view.design;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;

/** Factory methods for the shared components. Pages compose these instead of restyling Swing defaults. */
public final class Ui {

    public enum Variant { PRIMARY, SECONDARY, GHOST, LINK, DANGER }

    private Ui() { }

    /* ---------- layout helpers ---------- */

    public static JPanel panel(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(Theme.CANVAS);
        // The canvas colour is translucent; claiming opaque would skip repainting what is behind.
        panel.setOpaque(false);
        return panel;
    }

    public static JPanel transparent(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(Theme.CANVAS);
        panel.setOpaque(false);
        return panel;
    }

    public static JPanel row() {
        JPanel panel = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, Theme.SPACE_2, 0));
        panel.setBackground(Theme.CANVAS);
        panel.setOpaque(false);
        return panel;
    }

    /* ---------- surfaces ---------- */

    /** A frosted card used to group related content. */
    public static JPanel card() {
        return card(Theme.GLASS_CARD);
    }

    /** A frosted card with a custom body colour. */
    public static JPanel card(Color background) {
        GlassPanel panel = new GlassPanel(new BorderLayout(0, Theme.SPACE_4));
        panel.setFill(background);
        panel.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_6, Theme.SPACE_6,
                Theme.SPACE_6, Theme.SPACE_6));
        return panel;
    }

    /** A compact frosted card used for small summaries. */
    public static JPanel tile() {
        GlassPanel panel = new GlassPanel(new BorderLayout(0, Theme.SPACE_2));
        panel.setFill(Theme.GLASS_CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(Theme.SPACE_4, Theme.SPACE_4,
                Theme.SPACE_4, Theme.SPACE_4));
        return panel;
    }

    public static Border padding(int top, int left, int bottom, int right) {
        return BorderFactory.createEmptyBorder(top, left, bottom, right);
    }

    /* ---------- text ---------- */

    public static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_13);
        label.setForeground(Theme.TEXT);
        return label;
    }

    public static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_13);
        label.setForeground(Theme.TEXT_MUTED);
        return label;
    }

    public static JLabel subtle(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_12);
        label.setForeground(Theme.TEXT_SUBTLE);
        return label;
    }

    public static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_16_BOLD);
        label.setForeground(Theme.TEXT);
        return label;
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_24);
        label.setForeground(Theme.TEXT);
        return label;
    }

    /** A paragraph that wraps itself to the width that is available. */
    public static WrappingLabel paragraph(String text) {
        return new WrappingLabel(text);
    }

    /** A small pill used for statuses and metadata. */
    public static StatusBadge badge(String text, Theme.StatusStyle style) {
        return new StatusBadge(text, style);
    }

    /** A neutral pill used to mark demo records. */
    public static StatusBadge tag(String text) {
        StatusBadge badge = new StatusBadge(text, new Theme.StatusStyle(Theme.ACCENT, Theme.ACCENT_SOFT, Theme.ACCENT_BORDER));
        badge.setFont(Theme.FONT_10_BOLD);
        return badge.withoutDot();
    }

    /** The heading block used at the top of a card. */
    public static JPanel cardHeader(String title, String description) {
        JPanel head = new JPanel(new BorderLayout(0, 2));
        head.setBackground(Theme.CANVAS);
        head.setOpaque(false);
        head.add(heading(title), BorderLayout.NORTH);
        if (description != null && !description.isBlank()) {
            head.add(subtle(description), BorderLayout.CENTER);
        }
        return head;
    }

    /* ---------- controls ---------- */

    public static JButton button(String text, Variant variant) {
        GlassButton button = new GlassButton(text, variant);
        button.setFont(Theme.FONT_13);
        button.applyPreferredSize();
        return button;
    }

    public static JTextField textField() {
        return new ModernTextField();
    }

    public static JTextField textField(String value) {
        ModernTextField field = new ModernTextField();
        field.setText(value == null ? "" : value);
        return field;
    }

    public static javax.swing.JPasswordField passwordField() {
        return new ModernPasswordField();
    }

    public static <T> JComboBox<T> combo() {
        return new ModernComboBox<>();
    }

    public static JScrollPane scroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        // Solid on purpose: an opaque viewport with a translucent colour leaves old pixels behind.
        scroll.getViewport().setBackground(Theme.TABLE_BASE);
        scroll.getViewport().setOpaque(true);
        scroll.setOpaque(false);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        scroll.getVerticalScrollBar().setOpaque(false);
        scroll.getHorizontalScrollBar().setUI(new ModernScrollBarUI());
        scroll.getHorizontalScrollBar().setOpaque(false);
        scroll.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 10));
        return scroll;
    }

    /** A scroll area that keeps the glass surface of the card visible behind the content. */
    public static JScrollPane scrollTransparent(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.CANVAS);
        // A transparent viewport must not claim to be opaque, otherwise Swing skips repainting the
        // glass behind it and stale content stays visible after the page is rebuilt.
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        scroll.getVerticalScrollBar().setOpaque(false);
        scroll.getHorizontalScrollBar().setUI(new ModernScrollBarUI());
        scroll.getHorizontalScrollBar().setOpaque(false);
        return scroll;
    }

    /**
     * A scroll area for a whole page. The content follows the width of the viewport, so a
     * responsive layout inside it is always computed with the width that is really available.
     */
    public static JScrollPane scrollPage(JComponent content) {
        ScrollablePanel panel = new ScrollablePanel(new BorderLayout());
        panel.setBackground(Theme.CANVAS);
        panel.setOpaque(false);
        panel.add(content, BorderLayout.CENTER);
        return scrollTransparent(panel);
    }

    /* ---------- tables ---------- */

    /** Solid row colours, flattened once so the renderers never paint a translucent fill. */
    private static Color rowEven() {
        return Theme.over(Theme.GLASS_TABLE, Theme.TABLE_BASE);
    }

    private static Color rowOdd() {
        return Theme.over(Theme.GLASS_ROW_ALT, rowEven());
    }
    private static Color rowHoverEven() {
        return Theme.over(Theme.ROW_HOVER, rowEven());
    }
    private static Color rowHoverOdd() {
        return Theme.over(Theme.ROW_HOVER, rowOdd());
    }
    private static Color rowSelectedSolid() {
        return Theme.over(Theme.ROW_SELECTED, rowEven());
    }
    public static Color headerSolid() {
        return Theme.over(Theme.TABLE_HEADER, Theme.TABLE_BASE);
    }

    /** The solid background of a table row; {@code hover} tints the row under the pointer. */
    public static Color rowColor(int row, boolean selected, boolean hover) {
        if (selected) return rowSelectedSolid();
        if (hover) return row % 2 == 0 ? rowHoverEven() : rowHoverOdd();
        return row % 2 == 0 ? rowEven() : rowOdd();
    }

    /** Applies the shared table styling: readable headers, calm rows and a soft selection. */
    public static void styleTable(JTable table) {
        table.setFont(Theme.FONT_13);
        table.setForeground(Theme.TEXT);
        table.setOpaque(true);
        table.setBackground(rowEven());
        table.setSelectionBackground(rowSelectedSolid());
        table.setSelectionForeground(Theme.TEXT);
        table.setGridColor(Theme.over(Theme.alpha(Theme.BORDER, Theme.DARK ? 120 : 210), rowEven()));
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setRowHeight(44);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        table.setFocusable(true);

        javax.swing.table.JTableHeader header = table.getTableHeader();
        header.setFont(Theme.FONT_11_BOLD);
        header.setForeground(Theme.TEXT_MUTED);
        header.setBackground(headerSolid());
        header.setOpaque(true);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.over(Theme.BORDER, headerSolid())));
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(0, 42));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable owner, Object value, boolean selected,
                    boolean focused, int row, int column) {
                super.getTableCellRendererComponent(owner, value, false, false, row, column);
                setFont(Theme.FONT_11_BOLD);
                setForeground(Theme.TEXT_MUTED);
                setBackground(headerSolid());
                setOpaque(true);
                setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
                setBorder(BorderFactory.createEmptyBorder(0, Theme.SPACE_4, 0, Theme.SPACE_4));
                return this;
            }
        });

        // The row under the pointer is tinted so the table reads as interactive. Only the two
        // rows that change are repainted instead of the whole table on every mouse move.
        HoverState hover = new HoverState();
        table.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent event) {
                moveHover(table, hover, table.rowAtPoint(event.getPoint()));
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent event) {
                moveHover(table, hover, -1);
            }
        });

        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable owner, Object value, boolean selected,
                    boolean focused, int row, int column) {
                super.getTableCellRendererComponent(owner, value, selected, false, row, column);
                setFont(Theme.FONT_13);
                setBorder(BorderFactory.createEmptyBorder(0, Theme.SPACE_4, 0, Theme.SPACE_4));
                // The background is always opaque: a translucent one lets the previous text show through.
                setOpaque(true);
                setBackground(rowColor(row, selected, row == hover.row));
                setForeground(Theme.TEXT);
                setText(shorten(owner, column, getText()));
                return this;
            }
        };
        table.setDefaultRenderer(Object.class, renderer);
        for (int column = 0; column < table.getColumnCount(); column++) {
            table.getColumnModel().getColumn(column).setCellRenderer(renderer);
        }
    }

    private static void moveHover(JTable table, HoverState hover, int row) {
        if (row == hover.row) return;
        int previous = hover.row;
        hover.row = row;
        table.putClientProperty(HOVER_ROW, row);
        repaintRow(table, previous);
        repaintRow(table, row);
    }

    private static void repaintRow(JTable table, int row) {
        if (row < 0 || row >= table.getRowCount()) return;
        java.awt.Rectangle bounds = table.getCellRect(row, 0, true);
        bounds.width = table.getWidth();
        table.repaint(bounds);
    }

    /** Client property that carries the row under the pointer, so other renderers can tint it too. */
    static final String HOVER_ROW = "homelearn.hoverRow";

    /** True when the pointer is over the given row of the table. */
    static boolean isHoverRow(JTable table, int row) {
        return table.getClientProperty(HOVER_ROW) instanceof Integer value && value == row;
    }

    /** Holds the row that is currently under the pointer. */
    private static final class HoverState {
        private int row = -1;
    }

    /** Shortens a cell value so a long text ends with an ellipsis instead of being cut off. */
    private static String shorten(JTable table, int column, String text) {
        if (text == null || text.isEmpty() || column >= table.getColumnCount()) return text;
        int width = table.getColumnModel().getColumn(column).getWidth() - Theme.SPACE_4 * 2;
        if (width <= 0) return text;
        FontMetrics metrics = table.getFontMetrics(Theme.FONT_13);
        if (metrics.stringWidth(text) <= width) return text;
        StringBuilder shortened = new StringBuilder(text);
        while (shortened.length() > 1 && metrics.stringWidth(shortened + "…") > width) {
            shortened.setLength(shortened.length() - 1);
        }
        return shortened + "…";
    }

    /* ---------- helpers ---------- */

    /** Wraps a label in a small pill so it can be placed inside a table cell or a header. */
    public static StatusBadge pill(String text, Color foreground, Color background) {
        return new StatusBadge(text, new Theme.StatusStyle(foreground, background));
    }

    /** Builds a caption/value pair used across the detail dialogs and the profile page. */
    public static JPanel definition(String caption, String value) {
        JPanel row = new JPanel(new BorderLayout(0, 3));
        row.setBackground(Theme.CANVAS);
        row.setOpaque(false);
        JLabel label = subtle(caption);
        label.setFont(Theme.FONT_11);
        JLabel content = label(value == null || value.isBlank() ? "—" : value);
        content.setFont(Theme.FONT_14);
        row.add(label, BorderLayout.NORTH);
        row.add(content, BorderLayout.CENTER);
        return row;
    }

    /** Draws the vertical accent bar used to mark the active navigation entry. */
    public static void paintActiveMarker(Graphics graphics, JComponent component, boolean active) {
        if (!active) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setColor(Theme.ACCENT);
        g.fillRoundRect(0, (component.getHeight() - 16) / 2, 3, 16, 3, 3);
        g.dispose();
    }

    /** Adds a hover listener that repaints the component. */
    public static void trackHover(JComponent component, Runnable onEnter, Runnable onExit) {
        component.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent event) { onEnter.run(); }
            @Override public void mouseExited(MouseEvent event) { onExit.run(); }
        });
    }

    /** Formats a list of strings as a readable sentence. */
    public static String join(List<String> values) {
        return values == null || values.isEmpty() ? "—" : String.join(", ", values);
    }

    /** Returns the font metrics of the current UI font. */
    public static FontMetrics metrics(Component component) {
        return component.getFontMetrics(component.getFont());
    }
}
