import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.Highlighter;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;

/**
 * Marks lexical errors directly in the source editor with a red squiggly
 * underline (spell-checker style), driven by the line/column information
 * captured in each LexicalError.
 */
public class ErrorHighlighter
{
    private final JTextPane editor;
    private final Highlighter highlighter;
    private final Highlighter.HighlightPainter painter;

    public ErrorHighlighter(JTextPane editor)
    {
        this.editor = editor;
        this.highlighter = editor.getHighlighter();
        this.painter = new SquigglyUnderlinePainter(Color.RED);
    }

    /**
     * Clears any previous error highlights and marks the given errors.
     */
    public void highlightErrors(List<LexicalError> errors)
    {
        clear();

        if (errors == null || errors.isEmpty()) return;

        Document doc = editor.getDocument();
        Element root = doc.getDefaultRootElement();

        for (LexicalError error : errors)
        {
            int lineIndex = error.getLine() - 1;

            if (lineIndex < 0 || lineIndex >= root.getElementCount()) continue;

            Element line = root.getElement(lineIndex);
            int lineStart = line.getStartOffset();
            int lineEnd = line.getEndOffset();

            int start = clamp(lineStart + error.getStartOffset(), lineStart, lineEnd);
            int end = clamp(lineStart + error.getEndOffset(), lineStart, lineEnd);

            if (end <= start) end = Math.min(start + 1, lineEnd);

            try
            {
                highlighter.addHighlight(start, end, painter);
            }
            catch (BadLocationException e)
            {
                // Skip errors whose offsets no longer line up with the
                // current document rather than breaking the whole run.
            }
        }
    }

    /**
     * Removes all highlights added by this ErrorHighlighter.
     */
    public void clear()
    {
        for (Highlighter.Highlight h : highlighter.getHighlights())
        {
            if (h.getPainter() == painter)
            {
                highlighter.removeHighlight(h);
            }
        }
    }

    private static int clamp(int value, int min, int max)
    {
        return Math.max(min, Math.min(value, max));
    }

    private static class SquigglyUnderlinePainter implements Highlighter.HighlightPainter
    {
        private static final int AMPLITUDE = 2;
        private static final int STEP = 4;

        private final Color color;

        SquigglyUnderlinePainter(Color color)
        {
            this.color = color;
        }

        @Override
        public void paint(Graphics g, int offs0, int offs1, Shape bounds, JTextComponent c)
        {
            try
            {
                Rectangle r0 = c.modelToView(offs0);
                Rectangle r1 = c.modelToView(offs1);

                if (r0 == null || r1 == null) return;

                int y = r0.y + r0.height - 2;
                int xEnd = r1.x;

                g.setColor(color);

                int prevX = r0.x;
                int prevY = y;
                boolean up = true;

                for (int x = r0.x + STEP; x <= xEnd; x += STEP)
                {
                    int yy = up ? y - AMPLITUDE : y + AMPLITUDE;
                    g.drawLine(prevX, prevY, x, yy);
                    prevX = x;
                    prevY = yy;
                    up = !up;
                }

                // Cover the remainder if it didn't land exactly on a step
                if (prevX < xEnd)
                {
                    g.drawLine(prevX, prevY, xEnd, y);
                }
            }
            catch (BadLocationException e)
            {
                // Nothing to paint if offsets fall outside the document
            }
        }
    }
}