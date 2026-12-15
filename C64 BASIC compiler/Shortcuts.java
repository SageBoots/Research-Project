import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.util.List;

/**
 * Shortcuts
 * ---------
 * Keyboard helpers shared by the windows and dialogs, so the program can be used without a
 * mouse. Shortcuts use the platform's menu key: Cmd on a Mac, Ctrl on Windows and Linux
 * (MENU below), so the same letters work everywhere and match the menus that show them.
 */
public final class Shortcuts
{
    private Shortcuts() {}

    /** Cmd on a Mac, Ctrl elsewhere. */
    public static final int MENU = menuMask();
    public static final int SHIFT = KeyEvent.SHIFT_DOWN_MASK;

    private static int menuMask()
    {
        try
        {
            return Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        }
        catch (HeadlessException e)
        {
            return KeyEvent.CTRL_DOWN_MASK;
        }
    }

    public static KeyStroke key(int keyCode, int modifiers)
    {
        return KeyStroke.getKeyStroke(keyCode, modifiers);
    }

    /** How a shortcut is written for the user: "⌘⇧P" on a Mac, "Ctrl+Shift+P" elsewhere. */
    public static String text(KeyStroke ks)
    {
        if (ks == null) return "";
        boolean mac = mac();
        int m = ks.getModifiers();
        String keyName = keyName(ks.getKeyCode());
        if (mac)
        {
            StringBuilder sb = new StringBuilder();
            if ((m & KeyEvent.CTRL_DOWN_MASK) != 0) sb.append('⌃');
            if ((m & KeyEvent.ALT_DOWN_MASK) != 0) sb.append('⌥');
            if ((m & KeyEvent.SHIFT_DOWN_MASK) != 0) sb.append('⇧');
            if ((m & KeyEvent.META_DOWN_MASK) != 0) sb.append('⌘');
            return sb.append(keyName).toString();
        }
        StringBuilder sb = new StringBuilder();
        if ((m & KeyEvent.CTRL_DOWN_MASK) != 0) sb.append("Ctrl+");
        if ((m & KeyEvent.META_DOWN_MASK) != 0) sb.append("Meta+");
        if ((m & KeyEvent.ALT_DOWN_MASK) != 0) sb.append("Alt+");
        if ((m & KeyEvent.SHIFT_DOWN_MASK) != 0) sb.append("Shift+");
        return sb.append(keyName).toString();
    }

    private static boolean mac()
    {
        return System.getProperty("os.name", "").toLowerCase().contains("mac");
    }

    private static String keyName(int code)
    {
        switch (code)
        {
            case KeyEvent.VK_COMMA: return ",";
            case KeyEvent.VK_EQUALS: return "=";
            case KeyEvent.VK_MINUS: return "−";
            case KeyEvent.VK_SLASH: return "/";
            case KeyEvent.VK_BACK_SPACE: return mac() ? "⌫" : "Backspace";
            case KeyEvent.VK_ENTER: return mac() ? "↩" : "Enter";
            case KeyEvent.VK_ESCAPE: return "Esc";
            default: return KeyEvent.getKeyText(code);
        }
    }

    // ---- the shortcut shown on the control itself -----------------------------------------

    private static final String PLAIN = "Shortcuts.plainText";
    /** The colour of a shortcut written beside a control's text. */
    public static final Color KEY_INK = new Color(0x7d7b74);

    /** Writes the shortcut after a control's text in grey, e.g. "Open  ⌘O". */
    public static void show(AbstractButton b, KeyStroke ks)
    {
        show(b, text(ks));
    }

    /** Writes the given key text (e.g. "Esc") after a control's text in grey. */
    public static void show(AbstractButton b, String keys)
    {
        String plain = plainText(b);
        b.putClientProperty(PLAIN, plain);
        String body = plain.startsWith("<html>") ? plain.substring(6).replace("</html>", "") : escape(plain);
        b.setText("<html><nobr>" + body + "&nbsp;&nbsp;<font color='#7d7b74'>" + escape(keys) + "</font></nobr></html>");
    }

    /** A control's own text, without the shortcut written after it. */
    public static String plainText(AbstractButton b)
    {
        Object p = b.getClientProperty(PLAIN);
        return p instanceof String ? (String) p : b.getText();
    }

    private static String escape(String s)
    {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Runs the action for the key anywhere in the window (unless the focused control uses that key itself). */
    public static void bind(JComponent root, KeyStroke ks, String name, Runnable action)
    {
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, name);
        root.getActionMap().put(name, new AbstractAction()
        {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    /** Adds the shortcut to a control's tooltip, e.g. "Open a program (⌘O)". */
    public static void tip(JComponent c, KeyStroke ks)
    {
        String base = c.getToolTipText();
        if (base == null || base.isEmpty())
            base = c instanceof AbstractButton ? plainText((AbstractButton) c).replace("…", "") : "";
        if (base.startsWith("<html>"))
            c.setToolTipText(base.replace("</html>", "") + "<br><b>Shortcut: " + text(ks) + "</b></html>");
        else
            c.setToolTipText(base + "  (" + text(ks) + ")");
    }

    /** A button's shortcut: clicks it from anywhere in its window, and shows the key beside its text and in its tooltip. */
    public static void button(JComponent root, AbstractButton b, KeyStroke ks)
    {
        bind(root, ks, "click " + plainText(b) + " " + ks, b::doClick);
        tip(b, ks);
        show(b, ks);
    }

    /**
     * Keyboard for a dialog: Enter presses the OK button, Esc the Cancel button (or closes the
     * dialog), and the extra buttons get their own shortcuts.
     */
    public static void dialog(JDialog d, JButton ok, JButton cancel)
    {
        if (ok != null) d.getRootPane().setDefaultButton(ok);
        bind(d.getRootPane(), key(KeyEvent.VK_ESCAPE, 0), "cancel dialog",
                () -> { if (cancel != null) cancel.doClick(); else d.dispose(); });
        if (ok != null) { tip(ok, key(KeyEvent.VK_ENTER, 0)); show(ok, key(KeyEvent.VK_ENTER, 0)); }
        if (cancel != null) { tip(cancel, key(KeyEvent.VK_ESCAPE, 0)); show(cancel, key(KeyEvent.VK_ESCAPE, 0)); }
    }

    /**
     * Up and Down move between the controls of a list (skipping hidden ones), and a control
     * that gets the focus scrolls into view, so a long list of tick boxes can be worked with
     * the arrow keys and Space.
     */
    public static void arrowList(List<? extends JComponent> items)
    {
        for (int i = 0; i < items.size(); i++)
        {
            final int at = i;
            JComponent c = items.get(i);
            c.getInputMap(JComponent.WHEN_FOCUSED).put(key(KeyEvent.VK_DOWN, 0), "nextInList");
            c.getInputMap(JComponent.WHEN_FOCUSED).put(key(KeyEvent.VK_UP, 0), "previousInList");
            c.getActionMap().put("nextInList", new AbstractAction()
            {
                @Override public void actionPerformed(ActionEvent e) { move(items, at, 1); }
            });
            c.getActionMap().put("previousInList", new AbstractAction()
            {
                @Override public void actionPerformed(ActionEvent e) { move(items, at, -1); }
            });
            scrollOnFocus(c);
        }
    }

    private static void move(List<? extends JComponent> items, int from, int step)
    {
        for (int i = from + step; i >= 0 && i < items.size(); i += step)
        {
            JComponent c = items.get(i);
            if (c.isShowing() && c.isEnabled()) { c.requestFocusInWindow(); return; }
        }
    }

    /** Scrolls a control into view when it gets the keyboard focus (inside a scroll pane). */
    public static void scrollOnFocus(JComponent c)
    {
        c.addFocusListener(new FocusAdapter()
        {
            @Override
            public void focusGained(FocusEvent e)
            {
                c.scrollRectToVisible(new Rectangle(0, -4, c.getWidth(), c.getHeight() + 8));
            }
        });
    }

    /** A one-line key hint for the foot of a dialog. */
    public static JLabel hint(String text)
    {
        JLabel l = new JLabel(text);
        l.setForeground(new Color(0x5b6475));
        l.setFont(l.getFont().deriveFont(l.getFont().getSize2D() - 1f));
        l.setBorder(BorderFactory.createEmptyBorder(0, 12, 6, 12));
        return l;
    }
}
