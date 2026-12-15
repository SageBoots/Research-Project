import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;

/**
 * ProgramPicker
 * -------------
 * The file selector for BASIC programs. Instead of a file browser full of folders and
 * non-program files, it lists every BASIC program under the project folder in one table,
 * with the folder it is in next to it ("BASIC Programs › Games"). Typing filters the list
 * by program or folder name.
 *
 * What counts as a program: a file whose first lines are numbered BASIC lines ("10 PRINT")
 * or a machine-code listing ("C000: 20 FD AE ..."), whatever its extension. Hidden files and folders, the analyzer's own folder and
 * "Claude outputs" are skipped. "Browse other files…" falls back to an ordinary file chooser
 * for programs kept anywhere else.
 *
 * Keys: type to filter · ↑ ↓ choose · Enter opens · Esc cancels · Cmd/Ctrl+B browses ·
 * Cmd/Ctrl+F returns to the filter. With multiple selection, Shift+↑↓ extends the selection
 * and Cmd/Ctrl+A selects every program shown.
 */
public final class ProgramPicker extends JDialog
{
    /** Folders never searched: the analyzer itself and generated output. */
    private static final Set<String> SKIPPED = new HashSet<>(Arrays.asList("Claude outputs", "node_modules", "build", "out"));
    private static final Pattern NUMBERED_LINE = Pattern.compile("^\\s*\\d{1,5}\\s*\\S.*");
    /** A machine-code listing line, as typed in with a monitor: "C000: 20 FD AE 20 ...". */
    private static final Pattern HEX_LINE = Pattern.compile("^\\s*[0-9A-Fa-f]{4}\\s*:\\s*([0-9A-Fa-f]{2}\\s+){3,}.*");
    private static final int MAX_DEPTH = 6;

    /** One program: its file and the folder it is in, relative to the project folder. */
    static final class Entry
    {
        final Path path;
        final String name;
        final String folder;

        Entry(Path path, String name, String folder)
        {
            this.path = path;
            this.name = name;
            this.folder = folder;
        }
    }

    private final List<Entry> all;
    private final List<Path> chosen = new ArrayList<>();
    private final JTable table;
    private final TableRowSorter<Model> sorter;
    private final JTextField filter = new JTextField(24);
    private final JLabel count = new JLabel();
    private final boolean multiple;

    /**
     * Shows the selector and returns the chosen programs (none when cancelled).
     *
     * @param base     the project folder to list programs under
     * @param multiple whether several programs can be chosen at once
     * @param current  a program to select at the start (may be null)
     */
    public static List<Path> choose(Window owner, String title, Path base, boolean multiple, Path current)
    {
        ProgramPicker p = new ProgramPicker(owner, title, base, multiple, current);
        p.setVisible(true);
        return p.chosen;
    }

    /** The project folder: the parent of the analyzer's folder (where the program folders sit). */
    public static Path projectFolder()
    {
        Path here = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        return here.getParent() != null ? here.getParent() : here;
    }

    private ProgramPicker(Window owner, String title, Path base, boolean multiple, Path current)
    {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        this.multiple = multiple;
        this.all = findPrograms(base);
        Model model = new Model(all);
        table = new JTable(model);
        sorter = new TableRowSorter<>(model);
        Comparator<String> natural = String.CASE_INSENSITIVE_ORDER;
        sorter.setComparator(0, natural);
        sorter.setComparator(1, natural);
        sorter.setSortKeys(Arrays.asList(new RowSorter.SortKey(1, SortOrder.ASCENDING), new RowSorter.SortKey(0, SortOrder.ASCENDING)));
        table.setRowSorter(sorter);
        table.setSelectionMode(multiple ? ListSelectionModel.MULTIPLE_INTERVAL_SELECTION : ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(Math.max(table.getRowHeight(), 22));
        table.setShowVerticalLines(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(330);
        table.getColumnModel().getColumn(1).setPreferredWidth(330);
        DefaultTableCellRenderer folderCells = new DefaultTableCellRenderer();
        folderCells.setForeground(new Color(0x52514e));
        table.getColumnModel().getColumn(1).setCellRenderer(folderCells);

        // --- top: what this is, and the filter
        JPanel top = new JPanel(new BorderLayout(8, 6));
        top.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        JLabel intro = new JLabel(String.format("<html>Every BASIC program in <b>%s</b>, with the folder it is in. "
                + "Type to filter by program or folder.</html>", escape(String.valueOf(base.getFileName()))));
        top.add(intro, BorderLayout.NORTH);
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JLabel filterLabel = new JLabel("Filter:");
        filterLabel.setLabelFor(filter);
        filterLabel.setDisplayedMnemonic('F');
        filterRow.add(filterLabel);
        filterRow.add(filter);
        filterRow.add(count);
        top.add(filterRow, BorderLayout.SOUTH);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(700, 440));

        // --- buttons
        JButton open = new JButton(multiple ? "Add" : "Open");
        JButton browse = new JButton("Browse other files…");
        JButton cancel = new JButton("Cancel");
        browse.setToolTipText("Choose a program kept somewhere else on disk");
        open.addActionListener(e -> accept());
        cancel.addActionListener(e -> dispose());
        browse.addActionListener(e -> browse(base));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(browse);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(cancel);
        buttons.add(open);
        JPanel south = new JPanel(new BorderLayout());
        south.add(buttons, BorderLayout.NORTH);
        south.add(Shortcuts.hint("Type to filter  ·  ↑ ↓ choose" + (multiple ? " (Shift+↑ ↓ for more)" : "")
                + "  ·  " + Shortcuts.text(Shortcuts.key(KeyEvent.VK_F, Shortcuts.MENU)) + " back to the filter"), BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        // --- keys
        Shortcuts.dialog(this, open, cancel);
        Shortcuts.button(getRootPane(), browse, Shortcuts.key(KeyEvent.VK_B, Shortcuts.MENU));
        Shortcuts.bind(getRootPane(), Shortcuts.key(KeyEvent.VK_F, Shortcuts.MENU), "focus filter", () -> {
            filter.requestFocusInWindow();
            filter.selectAll();
        });
        // in the filter, the arrow keys move through the list and Enter opens
        filter.getInputMap().put(Shortcuts.key(KeyEvent.VK_DOWN, 0), "listDown");
        filter.getInputMap().put(Shortcuts.key(KeyEvent.VK_UP, 0), "listUp");
        filter.getInputMap().put(Shortcuts.key(KeyEvent.VK_PAGE_DOWN, 0), "listPageDown");
        filter.getInputMap().put(Shortcuts.key(KeyEvent.VK_PAGE_UP, 0), "listPageUp");
        filter.getActionMap().put("listDown", action(() -> moveSelection(1)));
        filter.getActionMap().put("listUp", action(() -> moveSelection(-1)));
        filter.getActionMap().put("listPageDown", action(() -> moveSelection(10)));
        filter.getActionMap().put("listPageUp", action(() -> moveSelection(-10)));
        // in the table, Enter opens instead of moving down a row
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(Shortcuts.key(KeyEvent.VK_ENTER, 0), "openChosen");
        table.getInputMap(JComponent.WHEN_FOCUSED).put(Shortcuts.key(KeyEvent.VK_ENTER, 0), "openChosen");
        table.getActionMap().put("openChosen", action(this::accept));
        table.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent e)
            {
                if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) accept();
            }
        });
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener()
        {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { applyFilter(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { applyFilter(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { applyFilter(); }
        });
        table.getSelectionModel().addListSelectionListener(e -> updateCount());

        applyFilter();
        select(current);
        pack();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(getWidth(), screen.width - 40), Math.min(getHeight(), screen.height - 40));
        setLocationRelativeTo(owner);
        addWindowListener(new java.awt.event.WindowAdapter()
        {
            @Override public void windowOpened(java.awt.event.WindowEvent e) { filter.requestFocusInWindow(); }
        });
    }

    private static Action action(Runnable r)
    {
        return new AbstractAction()
        {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); }
        };
    }

    // ---------------------------------------------------------------------------------------
    // Finding the programs
    // ---------------------------------------------------------------------------------------

    /** Every BASIC program under base, sorted by folder and name. */
    static List<Entry> findPrograms(Path base)
    {
        List<Entry> out = new ArrayList<>();
        if (base == null || !Files.isDirectory(base)) return out;
        Path analyzer = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        try
        {
            Files.walkFileTree(base, EnumSet.noneOf(FileVisitOption.class), MAX_DEPTH, new SimpleFileVisitor<Path>()
            {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs)
                {
                    if (dir.equals(base)) return FileVisitResult.CONTINUE;
                    String name = String.valueOf(dir.getFileName());
                    if (name.startsWith(".") || SKIPPED.contains(name) || dir.toAbsolutePath().normalize().equals(analyzer))
                        return FileVisitResult.SKIP_SUBTREE;
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
                {
                    String name = String.valueOf(file.getFileName());
                    if (attrs.isRegularFile() && !name.startsWith(".") && looksLikeProgram(file))
                    {
                        out.add(new Entry(file, displayName(name), folderOf(file, base)));
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc)
                {
                    return FileVisitResult.CONTINUE;
                }
            });
        }
        catch (IOException ignored)
        {
            // whatever was found before the error is still listed
        }
        out.sort(Comparator.comparing((Entry e) -> e.folder, String.CASE_INSENSITIVE_ORDER)
                           .thenComparing(e -> e.name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    /**
     * The folder a program is in, as the selector shows it: relative to the project folder
     * ("BASIC Programs › Games"), or the full folder path for a file outside it.
     */
    public static String folderOf(Path file, Path base)
    {
        Path f = file.toAbsolutePath().normalize();
        Path b = base.toAbsolutePath().normalize();
        if (!f.startsWith(b)) return String.valueOf(f.getParent());
        Path rel = b.relativize(f).getParent();
        return rel == null ? "(project folder)" : String.join(" › ", parts(rel));
    }

    /** The name the selector shows for a program: its file name without .txt or .bas. */
    public static String nameOf(Path file)
    {
        return displayName(String.valueOf(file.getFileName()));
    }

    private static List<String> parts(Path rel)
    {
        List<String> out = new ArrayList<>();
        for (Path p : rel) out.add(p.toString());
        return out;
    }

    /** The file name without a plain-text extension ("Space Invaders.txt" shows as "Space Invaders"). */
    private static String displayName(String fileName)
    {
        String lower = fileName.toLowerCase(Locale.ROOT);
        for (String ext : new String[] {".txt", ".bas"})
            if (lower.endsWith(ext)) return fileName.substring(0, fileName.length() - ext.length());
        return fileName;
    }

    /**
     * A program listing: text whose first non-blank lines are mostly numbered BASIC lines or
     * machine-code lines. Only the start of the file is read.
     */
    static boolean looksLikeProgram(Path file)
    {
        byte[] head = new byte[4096];
        int n;
        try (InputStream in = Files.newInputStream(file))
        {
            n = in.read(head);
        }
        catch (IOException e)
        {
            return false;
        }
        if (n <= 0) return false;
        for (int i = 0; i < n; i++) if (head[i] == 0) return false;          // binary
        String text = new String(head, 0, n, StandardCharsets.ISO_8859_1);
        int lines = 0, numbered = 0;
        for (String line : text.split("\r?\n|\r"))
        {
            if (line.trim().isEmpty()) continue;
            lines++;
            if (NUMBERED_LINE.matcher(line).matches() || HEX_LINE.matcher(line).matches()) numbered++;
            if (lines >= 12) break;
        }
        return numbered >= 1 && numbered * 2 >= lines;
    }

    // ---------------------------------------------------------------------------------------
    // Filtering, selection
    // ---------------------------------------------------------------------------------------

    private void applyFilter()
    {
        String[] words = filter.getText().trim().toLowerCase(Locale.ROOT).split("\\s+");
        sorter.setRowFilter(new RowFilter<Model, Integer>()
        {
            @Override
            public boolean include(RowFilter.Entry<? extends Model, ? extends Integer> e)
            {
                ProgramPicker.Entry p = all.get(e.getIdentifier());
                String hay = (p.name + " " + p.folder).toLowerCase(Locale.ROOT);
                for (String w : words) if (!w.isEmpty() && !hay.contains(w)) return false;
                return true;
            }
        });
        if (table.getRowCount() > 0 && table.getSelectedRow() < 0) table.setRowSelectionInterval(0, 0);
        updateCount();
    }

    private void updateCount()
    {
        int shown = table.getRowCount();
        int selected = table.getSelectedRowCount();
        long folders = all.stream().map(e -> e.folder).distinct().count();
        String s = shown == all.size()
                ? all.size() + " programs in " + folders + " folders"
                : shown + " of " + all.size() + " programs";
        if (multiple && selected > 1) s += " · " + selected + " selected";
        count.setText("   " + s);
    }

    private void moveSelection(int step)
    {
        int rows = table.getRowCount();
        if (rows == 0) return;
        int at = table.getSelectedRow();
        int next = Math.max(0, Math.min(rows - 1, at < 0 ? 0 : at + step));
        table.setRowSelectionInterval(next, next);
        table.scrollRectToVisible(table.getCellRect(next, 0, true));
    }

    private void select(Path current)
    {
        if (current == null) return;
        Path want = current.toAbsolutePath().normalize();
        for (int i = 0; i < all.size(); i++)
        {
            if (!all.get(i).path.toAbsolutePath().normalize().equals(want)) continue;
            int row = table.convertRowIndexToView(i);
            if (row < 0) return;
            table.setRowSelectionInterval(row, row);
            SwingUtilities.invokeLater(() -> table.scrollRectToVisible(table.getCellRect(row, 0, true)));
            return;
        }
    }

    private void accept()
    {
        chosen.clear();
        for (int row : table.getSelectedRows()) chosen.add(all.get(table.convertRowIndexToModel(row)).path);
        if (chosen.isEmpty() && table.getRowCount() == 1) chosen.add(all.get(table.convertRowIndexToModel(0)).path);
        if (chosen.isEmpty()) { Toolkit.getDefaultToolkit().beep(); return; }
        dispose();
    }

    /** An ordinary file chooser, for programs outside the project folder. */
    private void browse(Path base)
    {
        JFileChooser chooser = new JFileChooser(base.toFile());
        chooser.setMultiSelectionEnabled(multiple);
        chooser.setDialogTitle(getTitle());
        chooser.setFileFilter(new javax.swing.filechooser.FileFilter()
        {
            @Override public boolean accept(File f) { return f.isDirectory() || looksLikeProgram(f.toPath()); }
            @Override public String getDescription() { return "BASIC programs"; }
        });
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        chosen.clear();
        if (multiple) for (File f : chooser.getSelectedFiles()) chosen.add(f.toPath().toAbsolutePath().normalize());
        else if (chooser.getSelectedFile() != null) chosen.add(chooser.getSelectedFile().toPath().toAbsolutePath().normalize());
        if (!chosen.isEmpty()) dispose();
    }

    private static String escape(String s)
    {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** The table: program, folder. */
    private static final class Model extends AbstractTableModel
    {
        private final List<Entry> rows;

        Model(List<Entry> rows) { this.rows = rows; }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return 2; }
        @Override public String getColumnName(int c) { return c == 0 ? "Program" : "Folder"; }
        @Override public Object getValueAt(int r, int c) { return c == 0 ? rows.get(r).name : rows.get(r).folder; }
    }
}
