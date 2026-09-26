import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * RadarChartPanel
 * ---------------
 * Draws a RadarChart with Java2D: one spoke per visible data point (spoke 1 at the top,
 * clockwise), rings at a quarter, half, three quarters and the rim, and one outlined shape
 * per series with a light fill so overlaps stay readable. Series identity is never colour
 * alone: each series also has its own dash pattern and marker shape, the legend always
 * names them, and a hover tooltip lists every series' raw and scaled value on a spoke.
 *
 * The same drawing code renders the on-screen panel and the PNG export; the export adds a
 * numbered key when the spokes are too many to label by name.
 *
 * Zoom: the mouse wheel zooms the plot about the pointer, dragging pans it, and a
 * double-click fits it again (zoomIn/zoomOut/resetView do the same for buttons). Only the
 * plot is zoomed -- the title and legend stay put, and text and line widths keep their size
 * so a zoomed-in centre stays crisp. Exports always show the whole, un-zoomed chart.
 */
public class RadarChartPanel extends JComponent
{
    // Chart chrome (light surface) -- text never uses series colours.
    private static final Color SURFACE = new Color(0xfcfcfb);
    private static final Color INK_PRIMARY = new Color(0x0b0b0b);
    private static final Color INK_SECONDARY = new Color(0x52514e);
    private static final Color INK_MUTED = new Color(0x898781);
    private static final Color GRIDLINE = new Color(0xe1e0d9);
    private static final Color BASELINE = new Color(0xc3c2b7);

    /** Spokes are labelled by name up to this many; beyond it they are numbered. */
    static final int NAMED_SPOKE_LIMIT = 16;
    /** Markers are drawn up to this many spokes; beyond it lines alone stay legible. */
    static final int MARKER_SPOKE_LIMIT = 32;

    private RadarChart chart;
    private AnalysisConfig config;
    private String message = "No radar chart yet. Pick the series above and press Generate.";

    // geometry of the last paint, for tooltips (after zoom/pan)
    private double centreX, centreY, radius;
    private List<RadarChart.Axis> lastAxes = new ArrayList<>();

    // zoom and pan of the on-screen plot; 1.0 = fit to the panel
    static final double MIN_ZOOM = 0.5;
    static final double MAX_ZOOM = 12.0;
    static final double ZOOM_STEP = 1.25;
    private double zoom = 1.0, panX = 0, panY = 0;
    private double fitCentreX, fitCentreY, fitRadius;  // plot layout before zoom/pan
    private Rectangle plotBounds = new Rectangle();    // region the zoomed plot is clipped to
    private Point dragStart;
    private double dragPanX, dragPanY;

    public RadarChartPanel()
    {
        setOpaque(true);
        setBackground(SURFACE);
        setPreferredSize(new Dimension(640, 560));
        setToolTipText(""); // enables getToolTipText(MouseEvent)

        MouseAdapter mouse = new MouseAdapter()
        {
            @Override
            public void mouseWheelMoved(MouseWheelEvent e)
            {
                if (!hasPlot()) return;
                zoomAt(e.getX(), e.getY(), zoom * Math.pow(1.15, -e.getPreciseWheelRotation()));
            }

            @Override
            public void mousePressed(MouseEvent e)
            {
                if (!hasPlot() || !SwingUtilities.isLeftMouseButton(e) || !plotBounds.contains(e.getPoint())) return;
                dragStart = e.getPoint();
                dragPanX = panX;
                dragPanY = panY;
            }

            @Override
            public void mouseDragged(MouseEvent e)
            {
                if (dragStart == null) return;
                setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                panX = dragPanX + e.getX() - dragStart.x;
                panY = dragPanY + e.getY() - dragStart.y;
                clampPan();
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent e)
            {
                dragStart = null;
                setCursor(Cursor.getDefaultCursor());
            }

            @Override
            public void mouseClicked(MouseEvent e)
            {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) resetView();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
    }

    public void setChart(RadarChart chart, AnalysisConfig config)
    {
        if (chart != this.chart) resetView(); // a new chart starts fitted; a settings change keeps the view
        this.chart = chart;
        this.config = config;
        repaint();
    }

    public void setMessage(String message)
    {
        this.message = message;
        this.chart = null;
        resetView();
        repaint();
    }

    // =====================================================================================
    // Zoom and pan
    // =====================================================================================

    /** Current zoom factor (1.0 = fit). Listeners get a "zoom" property change when it moves. */
    public double getZoom() { return zoom; }

    public void zoomIn()  { zoomAt(plotBounds.getCenterX(), plotBounds.getCenterY(), zoom * ZOOM_STEP); }
    public void zoomOut() { zoomAt(plotBounds.getCenterX(), plotBounds.getCenterY(), zoom / ZOOM_STEP); }

    /** Back to the whole chart fitted in the panel. */
    public void resetView()
    {
        double old = zoom;
        zoom = 1.0;
        panX = 0;
        panY = 0;
        firePropertyChange("zoom", old, zoom);
        repaint();
    }

    /** Zooms so that the plot point under (px, py) stays under it. */
    private void zoomAt(double px, double py, double newZoom)
    {
        newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, newZoom));
        if (Math.abs(newZoom - zoom) < 1e-9 || fitRadius <= 0) return;
        if (!plotBounds.contains(px, py))
        {
            px = plotBounds.getCenterX();
            py = plotBounds.getCenterY();
        }
        double ratio = newZoom / zoom;
        double cx = fitCentreX + panX, cy = fitCentreY + panY;
        panX = px - ratio * (px - cx) - fitCentreX;
        panY = py - ratio * (py - cy) - fitCentreY;
        double old = zoom;
        zoom = newZoom;
        clampPan();
        firePropertyChange("zoom", old, zoom);
        repaint();
    }

    /** Keeps part of the chart in view: the centre never moves more than one zoomed radius. */
    private void clampPan()
    {
        double limit = Math.max(fitRadius * zoom, 40);
        panX = Math.max(-limit, Math.min(limit, panX));
        panY = Math.max(-limit, Math.min(limit, panY));
    }

    private boolean hasPlot()
    {
        return chart != null && lastAxes.size() >= 3;
    }

    public RadarChart getChart() { return chart; }

    // =====================================================================================
    // Painting
    // =====================================================================================

    @Override
    protected void paintComponent(Graphics g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            paintChart(g2, getWidth(), getHeight(), false, true);
        }
        finally
        {
            g2.dispose();
        }
    }

    /** Renders the chart as an image, with a numbered key when spokes are numbered. */
    public BufferedImage renderImage()
    {
        int spokes = chart == null ? 0 : chart.axes(config).size();
        int seriesCount = chart == null ? 0 : chart.getSeries().size();
        boolean key = spokes > NAMED_SPOKE_LIMIT;
        int width = key ? 1640 : 1100;
        // title + subtitle + legend rows, then the key's heading and one 17px row per spoke
        int keyBottom = 104 + 18 * seriesCount + 32 + spokes * 17 + 24;
        int height = Math.max(1000, key ? keyBottom : 0);
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        try
        {
            paintChart(g2, width, height, key, false);
        }
        finally
        {
            g2.dispose();
            repaint(); // restore the on-screen geometry used by tooltips and zoom
        }
        return img;
    }

    private void paintChart(Graphics2D g2, int width, int height, boolean withKey, boolean applyView)
    {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setColor(SURFACE);
        g2.fillRect(0, 0, width, height);

        Font titleFont = new Font(Font.SANS_SERIF, Font.BOLD, 16);
        Font bodyFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        Font smallFont = new Font(Font.SANS_SERIF, Font.PLAIN, 11);

        if (chart == null)
        {
            g2.setFont(bodyFont);
            g2.setColor(INK_SECONDARY);
            drawWrapped(g2, message, 24, 40, width - 48);
            lastAxes = new ArrayList<>();
            return;
        }

        List<RadarChart.Axis> axes = chart.axes(config);
        List<RadarChart.Series> series = chart.getSeries();
        int margin = 20;

        // --- title and subtitle
        g2.setFont(titleFont);
        g2.setColor(INK_PRIMARY);
        int y = margin + g2.getFontMetrics().getAscent();
        g2.drawString(ellipsize(g2, chart.title(), width - 2 * margin), margin, y);
        g2.setFont(bodyFont);
        g2.setColor(INK_SECONDARY);
        y += 20;
        g2.drawString(ellipsize(g2, axes.size() + " data point" + (axes.size() == 1 ? "" : "s") + " from "
                + chart.groupCount(config) + " AnalysisConfig group" + (chart.groupCount(config) == 1 ? "" : "s")
                + " · " + chart.getScaleDescription(), width - 2 * margin), margin, y);

        // --- legend (always, one row per series)
        y += 10;
        g2.setFont(bodyFont);
        for (int s = 0; s < series.size(); s++)
        {
            RadarChart.Series se = series.get(s);
            int ly = y + 18 * s + 12;
            drawSeriesSwatch(g2, se.getKind(), margin, ly - 4, 34);
            g2.setColor(INK_PRIMARY);
            g2.drawString(se.label(), margin + 44, ly);
        }
        int top = y + 18 * series.size() + 16;

        if (axes.size() < 3)
        {
            g2.setColor(INK_SECONDARY);
            drawWrapped(g2, axes.isEmpty()
                    ? "No data points selected. Tick analysis groups under Data points… (Analysis Settings) to choose the spokes."
                    : "A radar chart needs at least 3 spokes. Tick more analysis groups under Data points… (Analysis Settings).",
                    margin, top + 20, width - 2 * margin);
            lastAxes = new ArrayList<>();
            return;
        }

        // --- plot area (leave room on the right for the key in exports)
        int keyWidth = withKey ? 550 : 0;
        boolean named = axes.size() <= NAMED_SPOKE_LIMIT;
        int labelPad = named ? 118 : 30;
        int plotW = width - keyWidth - 2 * margin;
        int plotH = height - top - margin;
        fitRadius = Math.max(40, Math.min(plotW, plotH) / 2.0 - labelPad);
        fitCentreX = margin + plotW / 2.0;
        fitCentreY = top + plotH / 2.0;
        plotBounds = new Rectangle(0, top, width - keyWidth, Math.max(0, height - top));
        radius = applyView ? fitRadius * zoom : fitRadius;
        centreX = applyView ? fitCentreX + panX : fitCentreX;
        centreY = applyView ? fitCentreY + panY : fitCentreY;
        lastAxes = axes;
        int n = axes.size();

        // the zoomed plot stays below the title and legend
        Shape previousClip = g2.getClip();
        g2.clip(plotBounds);

        // rings and spokes (hairlines, recessive)
        for (int r = 1; r <= 4; r++)
        {
            g2.setColor(r == 4 ? BASELINE : GRIDLINE);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(ringPath(n, radius * r / 4.0));
        }
        g2.setColor(GRIDLINE);
        for (int i = 0; i < n; i++)
        {
            Point2D p = point(i, n, radius);
            g2.draw(new Line2D.Double(centreX, centreY, p.getX(), p.getY()));
        }
        g2.setFont(smallFont);
        g2.setColor(INK_MUTED);
        for (int r = 1; r <= 3; r++)
        {
            // ring labels: share of the spoke's scale (the rim is the 95th percentile, see subtitle)
            g2.drawString(r * 25 + "%", (float) (centreX + 4), (float) (centreY - radius * r / 4.0 - 3));
        }

        // series: light fill first, then outlines, then markers on top
        for (RadarChart.Series se : series)
        {
            Path2D shape = seriesPath(se, axes);
            Color c = RadarChart.colorFor(se.getKind());
            g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 26));
            g2.fill(shape);
        }
        for (RadarChart.Series se : series)
        {
            Color c = RadarChart.colorFor(se.getKind());
            g2.setColor(c);
            g2.setStroke(strokeFor(se.getKind()));
            g2.draw(seriesPath(se, axes));
        }
        // markers come back once zooming spreads crowded spokes far enough apart
        if (n <= MARKER_SPOKE_LIMIT * (applyView ? zoom : 1.0))
        {
            for (RadarChart.Series se : series)
            {
                for (int i = 0; i < n; i++)
                {
                    double v = se.scaled[axes.get(i).dataPoint];
                    Point2D p = point(i, n, radius * (Double.isNaN(v) ? 0 : v));
                    drawMarker(g2, se.getKind(), p.getX(), p.getY(), 8, Double.isNaN(v));
                }
            }
        }

        // spoke labels: names when few, numbers when many
        g2.setFont(smallFont);
        g2.setColor(INK_SECONDARY);
        FontMetrics fm = g2.getFontMetrics();
        for (int i = 0; i < n; i++)
        {
            Point2D p = point(i, n, radius + 10);
            double angle = angle(i, n);
            if (named) drawSpokeName(g2, axes.get(i).getName(), p, angle, fm);
            else drawCentred(g2, String.valueOf(i + 1), p, angle, fm);
        }

        if (applyView && Math.abs(zoom - 1.0) > 1e-9)
        {
            String hint = String.format("Zoom %.0f%% \u00b7 drag to pan \u00b7 double-click to fit", zoom * 100);
            int hx = plotBounds.x + plotBounds.width - fm.stringWidth(hint) - margin;
            int hy = plotBounds.y + plotBounds.height - margin;
            g2.setColor(new Color(SURFACE.getRed(), SURFACE.getGreen(), SURFACE.getBlue(), 225));
            g2.fillRoundRect(hx - 6, hy - fm.getAscent() - 4, fm.stringWidth(hint) + 12, fm.getHeight() + 6, 6, 6);
            g2.setColor(INK_SECONDARY);
            g2.drawString(hint, hx, hy);
        }
        g2.setClip(previousClip);

        if (withKey) drawKey(g2, axes, width - keyWidth - margin + 30, top, keyWidth - 30, smallFont);
    }

    private Path2D ringPath(int n, double r)
    {
        Path2D path = new Path2D.Double();
        for (int i = 0; i < n; i++)
        {
            Point2D p = point(i, n, r);
            if (i == 0) path.moveTo(p.getX(), p.getY()); else path.lineTo(p.getX(), p.getY());
        }
        path.closePath();
        return path;
    }

    private Path2D seriesPath(RadarChart.Series se, List<RadarChart.Axis> axes)
    {
        int n = axes.size();
        Path2D path = new Path2D.Double();
        for (int i = 0; i < n; i++)
        {
            double v = se.scaled[axes.get(i).dataPoint];
            Point2D p = point(i, n, radius * (Double.isNaN(v) ? 0 : v));
            if (i == 0) path.moveTo(p.getX(), p.getY()); else path.lineTo(p.getX(), p.getY());
        }
        path.closePath();
        return path;
    }

    private double angle(int i, int n)
    {
        return -Math.PI / 2 + 2 * Math.PI * i / n;
    }

    private Point2D point(int i, int n, double r)
    {
        double a = angle(i, n);
        return new Point2D.Double(centreX + r * Math.cos(a), centreY + r * Math.sin(a));
    }

    static Stroke strokeFor(RadarChart.Kind kind)
    {
        float[] dash;
        switch (kind)
        {
            case PROGRAM:      dash = null; break;
            case GAMES:        dash = new float[]{9f, 4f}; break;
            case NON_GAMES:    dash = new float[]{3f, 3f}; break;
            case WHOLE_CORPUS: dash = new float[]{12f, 3f, 2f, 3f}; break;
            default:           dash = new float[]{6f, 3f, 2f, 3f, 2f, 3f}; break;
        }
        return dash == null
                ? new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                : new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, dash, 0f);
    }

    /** Marker shape per series; hollow when the data point is n/a for that series. */
    static void drawMarker(Graphics2D g2, RadarChart.Kind kind, double x, double y, double size, boolean hollow)
    {
        double h = size / 2;
        Shape shape;
        switch (kind)
        {
            case PROGRAM:
                shape = new Ellipse2D.Double(x - h, y - h, size, size);
                break;
            case GAMES:
                shape = new Rectangle2D.Double(x - h, y - h, size, size);
                break;
            case NON_GAMES:
            {
                Path2D t = new Path2D.Double();
                t.moveTo(x, y - h - 1); t.lineTo(x + h + 1, y + h); t.lineTo(x - h - 1, y + h); t.closePath();
                shape = t;
                break;
            }
            case WHOLE_CORPUS:
            {
                Path2D d = new Path2D.Double();
                d.moveTo(x, y - h - 1); d.lineTo(x + h + 1, y); d.lineTo(x, y + h + 1); d.lineTo(x - h - 1, y); d.closePath();
                shape = d;
                break;
            }
            default:
            {
                Path2D c = new Path2D.Double();
                double a = h * 0.45;
                c.moveTo(x - a, y - h); c.lineTo(x + a, y - h); c.lineTo(x + a, y - a); c.lineTo(x + h, y - a);
                c.lineTo(x + h, y + a); c.lineTo(x + a, y + a); c.lineTo(x + a, y + h); c.lineTo(x - a, y + h);
                c.lineTo(x - a, y + a); c.lineTo(x - h, y + a); c.lineTo(x - h, y - a); c.lineTo(x - a, y - a);
                c.closePath();
                shape = c;
                break;
            }
        }
        Color c = RadarChart.colorFor(kind);
        // 2px surface ring keeps overlapping markers apart
        g2.setColor(SURFACE);
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(shape);
        if (hollow)
        {
            g2.fill(shape);
            g2.setColor(c);
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(shape);
        }
        else
        {
            g2.setColor(c);
            g2.fill(shape);
        }
    }

    private void drawSeriesSwatch(Graphics2D g2, RadarChart.Kind kind, int x, int y, int length)
    {
        g2.setColor(RadarChart.colorFor(kind));
        g2.setStroke(strokeFor(kind));
        g2.draw(new Line2D.Double(x, y, x + length, y));
        drawMarker(g2, kind, x + length / 2.0, y, 8, false);
    }

    private void drawSpokeName(Graphics2D g2, String name, Point2D p, double angle, FontMetrics fm)
    {
        List<String> lines = wrap(name, fm, 108, 2);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        int lineH = fm.getHeight();
        double blockH = lines.size() * lineH;
        double yTop = p.getY() - blockH / 2 + (sin > 0.3 ? blockH / 2 : sin < -0.3 ? -blockH / 2 : 0);
        for (int k = 0; k < lines.size(); k++)
        {
            String line = lines.get(k);
            int w = fm.stringWidth(line);
            double x = cos > 0.3 ? p.getX() : cos < -0.3 ? p.getX() - w : p.getX() - w / 2.0;
            g2.drawString(line, (float) x, (float) (yTop + fm.getAscent() + k * lineH));
        }
    }

    private void drawCentred(Graphics2D g2, String text, Point2D p, double angle, FontMetrics fm)
    {
        double x = p.getX() + Math.cos(angle) * 6 - fm.stringWidth(text) / 2.0;
        double y = p.getY() + Math.sin(angle) * 6 + fm.getAscent() / 2.0 - 1;
        g2.drawString(text, (float) x, (float) y);
    }

    private void drawKey(Graphics2D g2, List<RadarChart.Axis> axes, int x, int y, int w, Font font)
    {
        g2.setFont(font.deriveFont(Font.BOLD));
        g2.setColor(INK_PRIMARY);
        g2.drawString("Spokes", x, y + 12);
        g2.setFont(font);
        FontMetrics fm = g2.getFontMetrics();
        int row = y + 32;
        for (int i = 0; i < axes.size(); i++)
        {
            RadarChart.Axis a = axes.get(i);
            g2.setColor(INK_SECONDARY);
            String num = (i + 1) + ".";
            g2.drawString(num, x, row);
            g2.setColor(INK_PRIMARY);
            String text = ellipsize(g2, a.getName() + "  [" + a.getGroup() + "]", w - 30);
            g2.drawString(text, x + 30, row);
            row += 17;
        }
    }

    // =====================================================================================
    // Hover: every series' value on the nearest spoke
    // =====================================================================================

    @Override
    public String getToolTipText(MouseEvent e)
    {
        if (chart == null || lastAxes.size() < 3 || dragStart != null || !plotBounds.contains(e.getPoint())) return null;
        double dx = e.getX() - centreX, dy = e.getY() - centreY;
        double dist = Math.hypot(dx, dy);
        if (dist > radius + 40 || dist < 6) return null;
        int n = lastAxes.size();
        double a = Math.atan2(dy, dx) + Math.PI / 2;
        if (a < 0) a += 2 * Math.PI;
        int i = (int) Math.round(a / (2 * Math.PI / n)) % n;

        RadarChart.Axis axis = lastAxes.get(i);
        StringBuilder sb = new StringBuilder("<html><b>").append(i + 1).append(". ").append(escape(axis.getName()))
                .append("</b><br><span style='color:#52514e'>").append(axis.getGroup())
                .append(" · centre ").append(GameProfiler.fmt(axis.low))
                .append(", rim ").append(GameProfiler.fmt(axis.high)).append("</span><br>");
        for (RadarChart.Series se : chart.getSeries())
        {
            double raw = se.raw[axis.dataPoint], scaled = se.scaled[axis.dataPoint];
            sb.append(escape(se.getName())).append(": ").append(Double.isNaN(raw) ? "n/a" : GameProfiler.fmt(raw));
            if (!Double.isNaN(scaled)) sb.append(String.format(" (%.0f%% of scale)", scaled * 100));
            sb.append("<br>");
        }
        return sb.append("</html>").toString();
    }

    // =====================================================================================
    // Text helpers
    // =====================================================================================

    private static String escape(String s)
    {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String ellipsize(Graphics2D g2, String s, int maxWidth)
    {
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(s) <= maxWidth) return s;
        String dots = "…";
        int end = s.length();
        while (end > 0 && fm.stringWidth(s.substring(0, end) + dots) > maxWidth) end--;
        return s.substring(0, end) + dots;
    }

    private static List<String> wrap(String text, FontMetrics fm, int maxWidth, int maxLines)
    {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" "))
        {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(candidate) <= maxWidth || line.length() == 0)
            {
                line = new StringBuilder(candidate);
            }
            else
            {
                lines.add(line.toString());
                line = new StringBuilder(word);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        if (lines.size() > maxLines)
        {
            List<String> cut = new ArrayList<>(lines.subList(0, maxLines));
            cut.set(maxLines - 1, cut.get(maxLines - 1) + "…");
            return cut;
        }
        return lines;
    }

    private static void drawWrapped(Graphics2D g2, String text, int x, int y, int width)
    {
        FontMetrics fm = g2.getFontMetrics();
        int lineY = y;
        for (String line : wrap(text, fm, width, 6))
        {
            g2.drawString(line, x, lineY);
            lineY += fm.getHeight();
        }
    }
}
