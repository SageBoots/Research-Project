import java.awt.*;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/**
 * WrapLayout
 * ----------
 * A FlowLayout that also reports the height its wrapped lines need. A plain FlowLayout wraps
 * components onto a new line when a row is too narrow, but still asks for the height of a
 * single line, so the wrapped components end up outside the panel and cannot be seen or
 * clicked. With WrapLayout the panel grows a line taller instead, so every control stays
 * on screen however narrow the window is.
 *
 * The width it wraps at is the panel's own width once it has been laid out (or its nearest
 * sized ancestor before that). After the window is resized, revalidate the panel so the
 * height is worked out again for the new width (MainGUI does this from a resize listener).
 */
public class WrapLayout extends FlowLayout
{
    public WrapLayout(int align, int hgap, int vgap)
    {
        super(align, hgap, vgap);
    }

    @Override
    public Dimension preferredLayoutSize(Container target)
    {
        return layoutSize(target, true);
    }

    @Override
    public Dimension minimumLayoutSize(Container target)
    {
        Dimension d = layoutSize(target, false);
        d.width -= getHgap() + 1;
        return d;
    }

    private Dimension layoutSize(Container target, boolean preferred)
    {
        synchronized (target.getTreeLock())
        {
            // the width to wrap at: this panel's, or the first ancestor that has been sized
            Container sized = target;
            while (sized.getSize().width == 0 && sized.getParent() != null) sized = sized.getParent();
            int targetWidth = sized.getSize().width;
            if (targetWidth == 0) targetWidth = Integer.MAX_VALUE;

            int hgap = getHgap(), vgap = getVgap();
            Insets insets = target.getInsets();
            int horizontal = insets.left + insets.right + hgap * 2;
            int maxWidth = targetWidth - horizontal;

            Dimension dim = new Dimension(0, 0);
            int rowWidth = 0, rowHeight = 0;
            for (Component m : target.getComponents())
            {
                if (!m.isVisible()) continue;
                Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                if (rowWidth > 0 && rowWidth + hgap + d.width > maxWidth)
                {
                    addRow(dim, rowWidth, rowHeight);
                    rowWidth = 0;
                    rowHeight = 0;
                }
                if (rowWidth > 0) rowWidth += hgap;
                rowWidth += d.width;
                rowHeight = Math.max(rowHeight, d.height);
            }
            addRow(dim, rowWidth, rowHeight);
            dim.width += horizontal;
            dim.height += insets.top + insets.bottom + vgap * 2;

            // inside a scroll pane, do not make it scroll sideways
            if (SwingUtilities.getAncestorOfClass(JScrollPane.class, target) != null && target.isValid())
                dim.width -= hgap + 1;
            return dim;
        }
    }

    private void addRow(Dimension dim, int rowWidth, int rowHeight)
    {
        dim.width = Math.max(dim.width, rowWidth);
        if (dim.height > 0) dim.height += getVgap();
        dim.height += rowHeight;
    }
}
