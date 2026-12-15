import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
 * Small multiples: a side-by-side chart with two or more graphs (RadarChart.isSmallMultiples)
 * is drawn as a grid of panels, one per graph, each titled with what it shows and holding
 * only that one graph -- the current program, a program file, a category, an author, a
 * folder or the whole corpus. Every panel uses the same spokes and scales, so shapes
 * compare directly.
 *
 * Heading and predicted type: a chart about one program (the current program, or a single
 * program file) is headed with that program's name. Every single program's predicted type
 * (its best-fitting corpus category and the runners-up, as fit bars with the 0.5 match
 * mark) is shown in a card at the top right; side by side, each program's prediction sits
 * at the foot of its own panel instead.
 *
 * Zoom: the mouse wheel zooms the plot about the pointer, dragging pans it, and a
 * double-click fits it again (zoomIn/zoomOut/resetView do the same for buttons). In small
 * multiples every panel zooms and pans together. Only the plot is zoomed -- the title and
 * legend stay put, and text and line widths keep their size so a zoomed-in centre stays
 * crisp. Exports always show the whole, un-zoomed chart.
 *
 * One graph on its own: clicking a side-by-side panel, or a legend entry that names one
 * shape, shows that shape by itself at full size (RadarChart.only: same spokes and scales,
 * no reference shapes; a single program keeps its prediction card). "Back to all graphs"
 * at the top, or Esc, returns to the whole chart with its zoom and scroll position; the
 * Left and Right arrow keys step through the other graphs. While a graph is shown on its
 * own, getShownChart() and the PNG export are that graph; getChart() is still the whole
 * chart. Listeners get a "focusedSeries" property change when the shown graph changes.
 *
 * Busy overlays: pointing at a legend row brings that shape forward -- drawn last, thicker
 * and filled -- and fades the other shapes, so one of up to twelve overlaid shapes can be
 * followed round the chart. Exports are never faded.
 *
 * Shared values: with setHighlightShared(true), every spoke on which all the single programs
 * on the chart (SHARED_MIN_PROGRAMS or more) have exactly the same value is highlighted -- a
 * red band along the spoke, its label in red, a ring where a shared non-zero value sits, a
 * legend row, and in exports the value next to the spoke in the key. Such a data point does
 * not tell those programs apart.
 *
 * Normalised view: with setNormalised(true), every spoke is standardised the way the
 * predictor measures distance (RadarChart.Normalisation): the dashed ring is the corpus mean,
 * each ring one within-category spread, so equal gaps on the chart cost the predictor the same.
 */
public class RadarChartPanel extends JComponent implements Scrollable
{
    // Chart chrome (light surface) -- text never uses series colours.
    private static final Color SURFACE = new Color(0xfcfcfb);
    private static final Color INK_PRIMARY = new Color(0x0b0b0b);
    private static final Color INK_SECONDARY = new Color(0x52514e);
    private static final Color INK_MUTED = new Color(0x898781);
    private static final Color GRIDLINE = new Color(0xe1e0d9);
    private static final Color BASELINE = new Color(0xc3c2b7);
    private static final Color CARD = new Color(0xf4f3ef);
    private static final Color BAR_OTHER = new Color(0xb9b8b0);

    /** Spokes are labelled by name up to this many; beyond it they are numbered. */
    static final int NAMED_SPOKE_LIMIT = 16;
    /** Markers are drawn while neighbouring spokes are at least this far apart at the rim (px). */
    static final double MARKER_SPACING = 48;
    /** Size of the marker at each point of a shape (and in the legend), small so the outline reads first. */
    static final double MARKER_SIZE = 5, LEGEND_MARKER_SIZE = 6;
    /** Height of a small-multiples panel title. */
    static final int PANEL_TITLE_HEIGHT = 22;
    /** Small-multiples panels are kept at least this wide on screen; the view scrolls when they do not fit. */
    static final int MIN_PANEL_WIDTH = 250;
    /** Predicted-type card at the top right, and the strip at the foot of a program file's panel. */
    static final int PRED_CARD_W = 300, PRED_CARD_H = 112, PANEL_PRED_H = 60;
    /** Runners-up shown with the predicted type. */
    static final int PRED_ROWS = 3;

    /** Height of the "Back to all graphs" bar above the heading while one graph is shown on its own. */
    static final int FOCUS_BAR_H = 36;

    private RadarChart chart;          // the chart being drawn: the whole chart, or one graph on its own
    private RadarChart fullChart;      // the chart as set by setChart
    private RadarChart.Series focused; // the series of fullChart shown on its own, or null
    private AnalysisConfig config;
    private String message = "No radar chart yet. Pick the series above and press Generate.";

    // the whole chart's view, restored when going back from one graph
    private double savedZoom = 1.0, savedPanX, savedPanY;
    private Point savedScroll;

    // clickable regions of the last on-screen paint
    private final List<Rectangle> legendHits = new ArrayList<>();
    private final List<RadarChart.Series> legendHitSeries = new ArrayList<>();
    private Rectangle backButton;
    private RadarChart.Series hoverFacet;   // side-by-side panel under the pointer
    private RadarChart.Series emphasised;   // shape whose legend row is under the pointer (drawn forward)
    private boolean onScreen;               // the paint in progress is the on-screen one (not an export)
    private boolean hoverBack;
    private Timer clickTimer;               // a single click on a panel waits to see whether it is a double-click

    /** Highlight colour for spokes whose value every charted program shares (no series uses red). */
    static final Color HIGHLIGHT = new Color(0xd7263d);
    /** Shared values are highlighted when at least this many single programs are charted. */
    static final int SHARED_MIN_PROGRAMS = 3;
    private boolean highlightShared;
    private boolean normalised;             // normalised view (when the chart has one)
    private String heading;                 // replaces the chart's own title when set (exports)
    private Map<Integer, Double> shared = Collections.emptyMap();   // data point -> shared value, as last painted

    /** One plot: the whole chart, or one category panel of small multiples. */
    private static final class Cell
    {
        final List<RadarChart.Series> series;   // drawn in this plot
        final RadarChart.Series facet;          // the panel's category; null for a single chart
        Rectangle frame, clip;                  // whole panel / region the zoomed plot is clipped to
        double fitCentreX, fitCentreY, fitRadius;
        double centreX, centreY, radius;        // after zoom/pan, as last painted

        Cell(List<RadarChart.Series> series, RadarChart.Series facet)
        {
            this.series = series;
            this.facet = facet;
        }
    }

    // geometry of the last paint, for tooltips and zoom
    private List<Cell> cells = new ArrayList<>();
    private double centreX, centreY, radius;   // the plot being drawn
    private List<RadarChart.Axis> lastAxes = new ArrayList<>();

    // zoom and pan of the on-screen plot; 1.0 = fit to the panel
    static final double MIN_ZOOM = 0.5;
    static final double MAX_ZOOM = 12.0;
    static final double ZOOM_STEP = 1.25;
    private double zoom = 1.0, panX = 0, panY = 0;
    private Rectangle plotBounds = new Rectangle();    // region holding the plot(s)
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
                updateHover(e.getPoint());
            }

            @Override
            public void mouseMoved(MouseEvent e)
            {
                updateHover(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e)
            {
                if (hoverFacet != null || hoverBack || emphasised != null)
                {
                    hoverFacet = null;
                    hoverBack = false;
                    emphasised = null;
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e)
            {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                if (e.getClickCount() == 2)
                {
                    if (clickTimer != null) clickTimer.stop();   // a double-click fits, it does not open the panel
                    resetView();
                    return;
                }
                if (e.getClickCount() != 1) return;
                requestFocusInWindow();                          // for Esc and the arrow keys
                if (focused != null)
                {
                    if (backButton != null && backButton.contains(e.getPoint())) showAll();
                    return;
                }
                RadarChart.Series legend = legendSeriesAt(e.getPoint());
                if (legend != null)
                {
                    focusOn(legend);
                    return;
                }
                RadarChart.Series panel = panelAt(e.getPoint());
                if (panel != null)
                {
                    if (clickTimer != null) clickTimer.stop();
                    clickTimer = new Timer(doubleClickInterval(), ev -> focusOn(panel));
                    clickTimer.setRepeats(false);
                    clickTimer.start();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);

        // keys while the chart has the keyboard focus (it takes it when clicked)
        setFocusable(true);
        InputMap keys = getInputMap(WHEN_FOCUSED);
        keys.put(KeyStroke.getKeyStroke("ESCAPE"), "showAll");
        keys.put(KeyStroke.getKeyStroke("LEFT"), "previousGraph");
        keys.put(KeyStroke.getKeyStroke("RIGHT"), "nextGraph");
        getActionMap().put("showAll", new AbstractAction()
        {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { showAll(); }
        });
        getActionMap().put("previousGraph", new AbstractAction()
        {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { step(-1); }
        });
        getActionMap().put("nextGraph", new AbstractAction()
        {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { step(1); }
        });
        // the rest of the mouse's work from the keyboard: Enter opens the first graph, + - 0 zoom, Shift+arrows pan
        keys.put(KeyStroke.getKeyStroke("ENTER"), "openGraph");
        for (String k : new String[] {"PLUS", "EQUALS", "shift EQUALS", "ADD"}) keys.put(KeyStroke.getKeyStroke(k), "zoomIn");
        for (String k : new String[] {"MINUS", "SUBTRACT"}) keys.put(KeyStroke.getKeyStroke(k), "zoomOut");
        for (String k : new String[] {"0", "NUMPAD0"}) keys.put(KeyStroke.getKeyStroke(k), "fit");
        keys.put(KeyStroke.getKeyStroke("shift LEFT"), "panLeft");
        keys.put(KeyStroke.getKeyStroke("shift RIGHT"), "panRight");
        keys.put(KeyStroke.getKeyStroke("shift UP"), "panUp");
        keys.put(KeyStroke.getKeyStroke("shift DOWN"), "panDown");
        getActionMap().put("openGraph", keyAction(() -> step(1)));
        getActionMap().put("zoomIn", keyAction(this::zoomIn));
        getActionMap().put("zoomOut", keyAction(this::zoomOut));
        getActionMap().put("fit", keyAction(this::resetView));
        getActionMap().put("panLeft", keyAction(() -> pan(40, 0)));
        getActionMap().put("panRight", keyAction(() -> pan(-40, 0)));
        getActionMap().put("panUp", keyAction(() -> pan(0, 40)));
        getActionMap().put("panDown", keyAction(() -> pan(0, -40)));
        // a ring round the chart while it has the keyboard focus, so it is clear where the keys go
        addFocusListener(new java.awt.event.FocusAdapter()
        {
            @Override public void focusGained(java.awt.event.FocusEvent e) { repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { repaint(); }
        });
    }

    private static Action keyAction(Runnable r)
    {
        return new AbstractAction()
        {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { r.run(); }
        };
    }

    /** Moves the zoomed-in view by (dx, dy) pixels, as dragging does. */
    private void pan(double dx, double dy)
    {
        if (zoom <= 1.0 + 1e-9) return;           // nothing to move while the whole chart fits
        panX += dx;
        panY += dy;
        clampPan();
        repaint();
    }

    /** The platform's double-click interval, so a double-click to fit never opens a panel first. */
    private static int doubleClickInterval()
    {
        Object v = Toolkit.getDefaultToolkit().getDesktopProperty("awt.multiClickInterval");
        int ms = v instanceof Integer ? (Integer) v : 400;
        return Math.max(200, Math.min(600, ms));
    }

    /** Hand cursor over what can be clicked, and the side-by-side panel under the pointer outlined. */
    private void updateHover(Point p)
    {
        RadarChart.Series facet = focused == null ? panelAt(p) : null;
        boolean back = focused != null && backButton != null && backButton.contains(p);
        RadarChart.Series legend = focused == null ? legendSeriesAt(p) : null;
        boolean clickable = back || facet != null || legend != null;
        setCursor(Cursor.getPredefinedCursor(clickable ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        if (facet != hoverFacet || back != hoverBack || legend != emphasised)
        {
            hoverFacet = facet;
            hoverBack = back;
            emphasised = legend;
            repaint();
        }
    }

    /** The side-by-side panel at p (title and prediction strip included), or null. */
    private RadarChart.Series panelAt(Point p)
    {
        if (chart == null || focused != null || !chart.isSmallMultiples()) return null;
        for (Cell c : cells) if (c.facet != null && c.frame.contains(p)) return c.facet;
        return null;
    }

    /** The series named by the legend row at p, when it names one shape; null otherwise. */
    private RadarChart.Series legendSeriesAt(Point p)
    {
        for (int i = 0; i < legendHits.size(); i++) if (legendHits.get(i).contains(p)) return legendHitSeries.get(i);
        return null;
    }

    // =====================================================================================
    // Shared values
    // =====================================================================================

    /** Highlights the spokes on which every single program on the chart has the same value. */
    public void setHighlightShared(boolean on)
    {
        highlightShared = on;
        repaint();
    }

    public boolean isHighlightShared() { return highlightShared; }

    // =====================================================================================
    // Normalised view
    // =====================================================================================

    /** Draws the spokes standardised as the predictor measures distance (see RadarChart.Normalisation). */
    public void setNormalised(boolean on)
    {
        boolean old = normalised;
        normalised = on;
        repaint();
        firePropertyChange("normalised", old, on);
    }

    public boolean isNormalised() { return normalised; }

    /** The normalised view is on and the chart can draw it. */
    public boolean isNormalisedShown() { return normalised && chart != null && chart.getNormalisation() != null; }

    /** Where a series is drawn on a data point's spoke in the current view, 0 .. 1 (NaN = n/a). */
    private double radiusOf(RadarChart.Series se, int dataPoint)
    {
        return chart.radius(se, dataPoint, isNormalisedShown());
    }

    /** A heading to use instead of the chart's title when no single program heads it (null = the title). */
    public void setHeading(String heading)
    {
        this.heading = heading;
        repaint();
    }

    /**
     * The visible data points on which all the single programs of the whole chart (at least
     * SHARED_MIN_PROGRAMS of them) have the same, defined value, with that value; empty while
     * highlighting is off. A graph shown on its own keeps the whole chart's highlights.
     */
    public Map<Integer, Double> sharedValues()
    {
        Map<Integer, Double> out = new LinkedHashMap<>();
        if (!highlightShared || fullChart == null) return out;
        List<RadarChart.Series> singles = new ArrayList<>();
        for (RadarChart.Series se : fullChart.getSeries()) if (se.isSingleProgram()) singles.add(se);
        if (singles.size() < SHARED_MIN_PROGRAMS) return out;
        for (RadarChart.Axis axis : fullChart.axes(config))
        {
            double first = singles.get(0).raw[axis.dataPoint];
            if (Double.isNaN(first)) continue;
            boolean same = true;
            for (RadarChart.Series se : singles)
            {
                double v = se.raw[axis.dataPoint];
                if (Double.isNaN(v) || Math.abs(v - first) > 1e-9 * Math.max(1.0, Math.abs(first))) { same = false; break; }
            }
            if (same) out.put(axis.dataPoint, first);
        }
        return out;
    }

    /** Number of single programs the shared values are taken over. */
    private int sharedProgramCount()
    {
        if (fullChart == null) return 0;
        int n = 0;
        for (RadarChart.Series se : fullChart.getSeries()) if (se.isSingleProgram()) n++;
        return n;
    }

    // =====================================================================================
    // One graph on its own
    // =====================================================================================

    /** The whole chart as set by setChart (not the one graph shown on its own). */
    public RadarChart getChart() { return fullChart; }

    /** What is on screen: one graph on its own, or the whole chart. */
    public RadarChart getShownChart() { return chart; }

    /** The series of getChart() shown on its own, or null when the whole chart is shown. */
    public RadarChart.Series getFocusedSeries() { return focused; }

    /** Shows one of the chart's graphs by itself, fitted to the panel. */
    public void focusOn(RadarChart.Series s)
    {
        if (fullChart == null || s == null || s == focused || !fullChart.graphs().contains(s)) return;
        RadarChart.Series old = focused;
        if (old == null)
        {
            savedZoom = zoom;
            savedPanX = panX;
            savedPanY = panY;
            savedScroll = getParent() instanceof JViewport ? ((JViewport) getParent()).getViewPosition() : null;
        }
        focused = s;
        chart = fullChart.only(s);
        hoverFacet = null;
        resetView();
        revalidate();
        if (getParent() instanceof JViewport)
            SwingUtilities.invokeLater(() -> ((JViewport) getParent()).setViewPosition(new Point(0, 0)));
        repaint();
        requestFocusInWindow();
        firePropertyChange("focusedSeries", old, s);
    }

    /** Back from one graph to the whole chart, with the zoom and scroll position it had. */
    public void showAll()
    {
        if (focused == null) return;
        RadarChart.Series old = focused;
        focused = null;
        chart = fullChart;
        hoverBack = false;
        double oldZoom = zoom;
        zoom = savedZoom;
        panX = savedPanX;
        panY = savedPanY;
        firePropertyChange("zoom", oldZoom, zoom);
        revalidate();
        Point scroll = savedScroll;
        if (scroll != null && getParent() instanceof JViewport)
            SwingUtilities.invokeLater(() -> ((JViewport) getParent()).setViewPosition(scroll));
        repaint();
        firePropertyChange("focusedSeries", old, null);
    }

    /** While one graph is shown on its own: the previous (-1) or next (+1) graph, wrapping round. */
    public void step(int direction)
    {
        if (fullChart == null) return;
        List<RadarChart.Series> graphs = fullChart.graphs();
        if (focused == null)
        {
            if (!graphs.isEmpty()) focusOn(graphs.get(direction > 0 ? 0 : graphs.size() - 1));
            return;
        }
        int i = graphs.indexOf(focused);
        if (i < 0 || graphs.size() < 2) return;
        focusOn(graphs.get(Math.floorMod(i + direction, graphs.size())));
    }

    /**
     * Shows a chart. A new chart starts fitted, with all its graphs; the same chart again (a
     * change of data points) keeps the view, including a graph shown on its own.
     */
    public void setChart(RadarChart chart, AnalysisConfig config)
    {
        RadarChart.Series old = focused;
        if (chart != fullChart)
        {
            focused = null;
            hoverFacet = null;
            resetView();
        }
        fullChart = chart;
        this.config = config;
        this.chart = focused == null || chart == null ? chart : chart.only(focused);
        revalidate();                         // small multiples may need a taller, scrolling view
        repaint();
        if (old != focused) firePropertyChange("focusedSeries", old, focused);
    }

    public void setMessage(String message)
    {
        RadarChart.Series old = focused;
        this.message = message;
        this.chart = null;
        this.fullChart = null;
        this.focused = null;
        resetView();
        revalidate();
        repaint();
        if (old != null) firePropertyChange("focusedSeries", old, null);
    }

    // =====================================================================================
    // Scrolling: small multiples grow taller than the view instead of shrinking the panels
    // =====================================================================================

    /** Height small multiples need at this width to keep panels MIN_PANEL_WIDTH wide (0 otherwise). */
    private int neededHeight(int width)
    {
        if (chart == null || !chart.isSmallMultiples() || chart.axes(config).size() < 3) return 0;
        int k = chart.facets().size();
        int gridW = width - 40;
        int cols = Math.max(1, Math.min(k, gridW / MIN_PANEL_WIDTH));
        int rows = (int) Math.ceil(k / (double) cols);
        int top = layoutHeader(width, true).top;
        return top + rows * (gridW / cols + PANEL_TITLE_HEIGHT + (anyFilePrediction() ? PANEL_PRED_H : 0)) + 20;
    }

    @Override
    public Dimension getPreferredSize()
    {
        Container parent = getParent();
        if (parent instanceof JViewport && chart != null && chart.isSmallMultiples())
            return new Dimension(parent.getWidth(), Math.max(parent.getHeight(), neededHeight(parent.getWidth())));
        return super.getPreferredSize();
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() { return super.getPreferredSize(); }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
    {
        return Math.max(24, visible.height - 48);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() { return true; }

    @Override
    public boolean getScrollableTracksViewportHeight()
    {
        Container parent = getParent();
        return !(parent instanceof JViewport) || parent.getHeight() >= neededHeight(parent.getWidth());
    }

    // =====================================================================================
    // Zoom and pan
    // =====================================================================================

    /** Current zoom factor (1.0 = fit). Listeners get a "zoom" property change when it moves. */
    public double getZoom() { return zoom; }

    /** Buttons zoom about the centre of every plot. */
    public void zoomIn()  { zoomAt(Double.NaN, Double.NaN, zoom * ZOOM_STEP); }
    public void zoomOut() { zoomAt(Double.NaN, Double.NaN, zoom / ZOOM_STEP); }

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

    /**
     * Zooms so that the plot point under (px, py) stays under it; every panel of small
     * multiples follows. Without a point inside a plot, zooms about each plot's centre.
     */
    private void zoomAt(double px, double py, double newZoom)
    {
        newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, newZoom));
        if (Math.abs(newZoom - zoom) < 1e-9 || cells.isEmpty()) return;
        double ratio = newZoom / zoom;
        Cell cell = Double.isNaN(px) ? null : cellAt(px, py);
        if (cell == null)
        {
            panX *= ratio;
            panY *= ratio;
        }
        else
        {
            double cx = cell.fitCentreX + panX, cy = cell.fitCentreY + panY;
            panX = px - ratio * (px - cx) - cell.fitCentreX;
            panY = py - ratio * (py - cy) - cell.fitCentreY;
        }
        double old = zoom;
        zoom = newZoom;
        clampPan();
        firePropertyChange("zoom", old, zoom);
        repaint();
    }

    /** Keeps part of the chart in view: the centre never moves more than one zoomed radius. */
    private void clampPan()
    {
        double fit = cells.stream().mapToDouble(c -> c.fitRadius).min().orElse(0);
        double limit = Math.max(fit * zoom, 40);
        panX = Math.max(-limit, Math.min(limit, panX));
        panY = Math.max(-limit, Math.min(limit, panY));
    }

    private boolean hasPlot()
    {
        return chart != null && lastAxes.size() >= 3 && !cells.isEmpty();
    }

    private Cell cellAt(double x, double y)
    {
        for (Cell c : cells) if (c.clip.contains(x, y)) return c;
        return null;
    }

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
            if (isFocusOwner())
            {
                // keyboard focus ring, inside the visible part of the panel
                Rectangle v = getVisibleRect();
                g2.setColor(new Color(0x40, 0x31, 0x8d, 150));
                g2.setStroke(new BasicStroke(2f));
                g2.drawRect(v.x + 1, v.y + 1, v.width - 3, v.height - 3);
            }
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
        boolean multi = chart != null && chart.isSmallMultiples();
        int legendRows = chart == null ? 0 : legendEntries().size();
        boolean key = spokes > NAMED_SPOKE_LIMIT || multi;
        int width = key ? 1640 : 1100;
        // heading, subtitle, legend rows and prediction cards, then the key's heading and one 17px row per spoke
        int top = chart == null ? 104 + 18 * legendRows : layoutHeader(width, false).top + 4;
        int keyBottom = top + 32 + spokes * 17 + 24;
        int height = Math.max(1000, key ? keyBottom : 0);
        if (multi)
        {
            // square panels: as many columns as the square root of the panel count
            int k = chart.facets().size();
            int cols = (int) Math.ceil(Math.sqrt(k));
            int rows = (int) Math.ceil(k / (double) cols);
            int cellW = (width - 550 - 40) / cols;
            height = Math.max(keyBottom, top + rows * (cellW + PANEL_TITLE_HEIGHT + (anyFilePrediction() ? PANEL_PRED_H : 0)) + 20);
        }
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
            if (applyView)
            {
                legendHits.clear();
                legendHitSeries.clear();
                backButton = null;
                cells = new ArrayList<>();
            }
            return;
        }

        List<RadarChart.Axis> axes = chart.axes(config);
        int margin = 20;
        shared = sharedValues();
        onScreen = applyView;

        // --- heading: the program's name (or the chart's title), subtitle, legend, prediction cards
        Header header = layoutHeader(width, applyView);
        if (applyView)
        {
            legendHits.clear();
            legendHitSeries.clear();
            backButton = null;
        }
        if (header.bar > 0) drawFocusBar(g2, width, smallFont);

        // one graph on its own is headed with its name, whatever it is
        RadarChart.Series main = headingProgram();
        if (main == null && focused != null) main = chart.getSeries().get(0);
        if (main != null)
        {
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 21));
            g2.setColor(INK_PRIMARY);
            String shown = ellipsize(g2, main.getName(), header.textWidth);
            g2.drawString(shown, margin, header.titleY);
            int nameW = g2.getFontMetrics().stringWidth(shown);
            String by = focused != null && main.getKind() != RadarChart.Kind.PROGRAM ? "  " + main.getDetail()
                      : main.getAuthor() == null ? "" : "  by " + main.getAuthor();
            g2.setFont(bodyFont.deriveFont(13f));
            g2.setColor(INK_SECONDARY);
            if (!by.isEmpty() && header.textWidth - nameW > 60)
                g2.drawString(ellipsize(g2, by, header.textWidth - nameW), margin + nameW, header.titleY);
        }
        else
        {
            g2.setFont(titleFont);
            g2.setColor(INK_PRIMARY);
            g2.drawString(ellipsize(g2, heading != null ? heading : chart.title(), header.textWidth), margin, header.titleY);
        }
        g2.setFont(bodyFont);
        g2.setColor(INK_SECONDARY);
        g2.drawString(ellipsize(g2, axes.size() + " data point" + (axes.size() == 1 ? "" : "s") + " from "
                + chart.groupCount(config) + " AnalysisConfig group" + (chart.groupCount(config) == 1 ? "" : "s")
                + " · " + (isNormalisedShown() ? chart.getNormalisation().description() : chart.getScaleDescription()),
                header.textWidth), margin, header.subtitleY);

        // legend (always, one row per series; small multiples add one row per kind of panel)
        g2.setFont(bodyFont);
        List<Object[]> legend = legendEntries();
        boolean pickable = applyView && focused == null && chart.graphs().size() >= 2;
        for (int s = 0; s < legend.size(); s++)
        {
            // down each column, then across
            int lx = margin + (s / Math.max(1, header.legendRows)) * header.legendColW;
            int ly = header.legendY + 18 * (s % Math.max(1, header.legendRows)) + 12;
            if (legend.get(s)[0] == null) drawSharedSwatch(g2, lx, ly - 4, 34);   // the shared-values row
            else drawSeriesSwatch(g2, (RadarChart.Style) legend.get(s)[0], lx, ly - 4, 34);
            g2.setColor(INK_PRIMARY);
            boolean forward = applyView && emphasised != null && legend.get(s)[2] == emphasised;
            g2.setFont(forward ? bodyFont.deriveFont(Font.BOLD) : bodyFont);
            String text = ellipsize(g2, (String) legend.get(s)[1], header.legendColW - 44 - 8);
            g2.drawString(text, lx + 44, ly);
            g2.setFont(bodyFont);
            if (pickable && legend.get(s)[2] != null)
            {
                // a legend row that names one shape brings it forward on hover and opens it on its own on a click
                legendHits.add(new Rectangle(lx - 4, ly - 13, 44 + g2.getFontMetrics().stringWidth(text) + 8, 18));
                legendHitSeries.add((RadarChart.Series) legend.get(s)[2]);
            }
        }
        for (int b = 0; b < header.cards.size(); b++)
            drawPrediction(g2, header.cardSeries.get(b), header.cards.get(b), false, header.cards.size() > 1);
        int top = header.top;

        if (axes.size() < 3)
        {
            g2.setColor(INK_SECONDARY);
            drawWrapped(g2, axes.isEmpty()
                    ? "No data points selected. Tick analysis groups under Data points… (Analysis Settings) to choose the spokes."
                    : "A radar chart needs at least 3 spokes. Tick more analysis groups under Data points… (Analysis Settings).",
                    margin, top + 20, width - 2 * margin);
            lastAxes = new ArrayList<>();
            cells = new ArrayList<>();
            return;
        }

        // --- plot area(s) (leave room on the right for the key in exports)
        int keyWidth = withKey ? 550 : 0;
        int n = axes.size();
        boolean multi = chart.isSmallMultiples();
        boolean named = !multi && n <= NAMED_SPOKE_LIMIT;
        int gridW = width - keyWidth - 2 * margin;
        int gridH = height - top - margin;
        plotBounds = new Rectangle(0, top, width - keyWidth, Math.max(0, height - top));
        cells = layoutCells(margin, top, gridW, gridH, named ? 118 : (multi ? 22 : 30));
        lastAxes = axes;

        Shape previousClip = g2.getClip();
        for (Cell cell : cells)
        {
            if (cell.facet != null)
            {
                // panel frame and title: the category, and how many programs it averages
                g2.setClip(previousClip);
                boolean hover = applyView && cell.facet == hoverFacet;   // click to open it on its own
                g2.setColor(hover ? INK_MUTED : GRIDLINE);
                g2.setStroke(new BasicStroke(hover ? 1.5f : 1f));
                g2.drawRoundRect(cell.frame.x + 3, cell.frame.y + 2, cell.frame.width - 6, cell.frame.height - 6, 8, 8);
                g2.setFont(titleFont.deriveFont(13f));
                g2.setColor(INK_PRIMARY);
                String name = cell.facet.getName();
                int tx = cell.frame.x + 12, ty = cell.frame.y + 18;
                int room = cell.frame.width - 24;
                String count = "  " + cell.facet.getDetail();
                int countW = g2.getFontMetrics(smallFont).stringWidth(count);
                // the name gets the room it needs, but leaves at least 45% for the subtitle
                // (where a file is from and its author) when both do not fit
                int nameRoom = g2.getFontMetrics().stringWidth(name) + countW <= room ? room
                             : Math.max(room - countW, (int) (room * 0.55));
                String shownName = ellipsizeMiddle(g2, name, nameRoom);   // keeps "_2.txt" so split files stay apart
                g2.drawString(shownName, tx, ty);
                int nameW = g2.getFontMetrics().stringWidth(shownName);
                g2.setFont(smallFont);
                g2.setColor(INK_SECONDARY);
                int countRoom = room - nameW;
                if (countRoom > 40)
                    g2.drawString(ellipsize(g2, count, countRoom), tx + nameW, ty);
            }
            radius = applyView ? cell.fitRadius * zoom : cell.fitRadius;
            centreX = applyView ? cell.fitCentreX + panX : cell.fitCentreX;
            centreY = applyView ? cell.fitCentreY + panY : cell.fitCentreY;
            cell.radius = radius;
            cell.centreX = centreX;
            cell.centreY = centreY;

            // the zoomed plot stays inside its panel, below the title and legend
            g2.setClip(previousClip);
            g2.clip(cell.clip);
            drawPlot(g2, cell, axes, named, smallFont);
            if (cell.facet != null && cell.facet.getPrediction() != null)
            {
                g2.setClip(previousClip);
                drawPrediction(g2, cell.facet, new Rectangle(cell.frame.x + 12, cell.clip.y + cell.clip.height + 2,
                        cell.frame.width - 24, PANEL_PRED_H - 6), true, false);
            }
        }
        g2.setClip(previousClip);

        g2.setFont(smallFont);
        FontMetrics fm = g2.getFontMetrics();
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

        if (withKey) drawKey(g2, axes, width - keyWidth - margin + 30, top, keyWidth - 30, smallFont);
    }

    /**
     * Legend rows as {style, text, series}: every series in an overlay; side by side, one row
     * per kind of panel (the program in the editor, program files, authors, categories, the
     * whole corpus).
     * series is the one shape a row names (clicking it shows that shape on its own), or null.
     */
    private List<Object[]> legendEntries()
    {
        List<Object[]> out = new ArrayList<>();
        if (chart == null) return out;
        if (!chart.isSmallMultiples())
        {
            for (RadarChart.Series se : chart.overlaySeries()) out.add(new Object[] {se.getStyle(), se.label(), se});
            addSharedLegendRow(out);
            return out;
        }
        // side by side: every panel holds one graph, so the legend explains each kind of panel
        // (the program in the editor and the whole corpus name themselves, and open on a click)
        RadarChart.Series program = null, corpus = null;
        boolean files = false, authors = false, groups = false, predicted = false;
        for (RadarChart.Series se : chart.facets())
        {
            switch (se.getKind())
            {
                case PROGRAM: program = se; break;
                case WHOLE_CORPUS: corpus = se; break;
                case FILE: files = true; break;
                case AUTHOR: authors = true; break;
                case PREDICTED: predicted = true; break;
                default: groups = true;
            }
        }
        if (program != null) out.add(new Object[] {program.getStyle(), program.label() + " \u2014 the program in the editor", program});
        if (files) out.add(new Object[] {RadarChart.Style.VIOLET, "A program file (named above its panel, with its author)", null});
        if (authors) out.add(new Object[] {RadarChart.Style.AQUA,
                "An author (named above the panel): average of the corpus programs credited to them", null});
        if (groups || predicted)
        {
            List<String> what = new ArrayList<>();
            if (groups) what.add("a category or folder");
            if (predicted) what.add("a program's predicted type");
            out.add(new Object[] {RadarChart.Style.YELLOW, capitalise(String.join(", or ", what))
                    + " (named above the panel): average of its programs", null});
        }
        if (corpus != null) out.add(new Object[] {corpus.getStyle(), corpus.label(), corpus});
        addSharedLegendRow(out);
        return out;
    }

    /** The legend row for highlighted spokes (style null), when any spoke is highlighted. */
    private void addSharedLegendRow(List<Object[]> out)
    {
        Map<Integer, Double> values = sharedValues();
        if (values.isEmpty()) return;
        out.add(new Object[] {null, "Red spokes: the same value in all " + sharedProgramCount() + " programs ("
                + values.size() + " data point" + (values.size() == 1 ? "" : "s") + ")", null});
    }

    private void drawSharedSwatch(Graphics2D g2, int x, int y, int length)
    {
        g2.setColor(new Color(HIGHLIGHT.getRed(), HIGHLIGHT.getGreen(), HIGHLIGHT.getBlue(), 60));
        g2.fillRoundRect(x, y - 5, length, 10, 4, 4);
        g2.setColor(HIGHLIGHT);
        g2.setStroke(new BasicStroke(2f));
        g2.draw(new Line2D.Double(x, y, x + length, y));
    }

    private static String capitalise(String s)
    {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Where the heading, subtitle, legend and prediction cards go, and where the plots start. */
    private static final class Header
    {
        int titleY, subtitleY, legendY, textWidth, top, bar;
        int legendRows = 0, legendColW;   // a long legend flows down then across, in columns legendColW wide
        final List<Rectangle> cards = new ArrayList<>();
        final List<RadarChart.Series> cardSeries = new ArrayList<>();
    }

    /**
     * Lays out the heading for a chart of the given width. The prediction cards (one per
     * single program; none side by side, where each program's prediction sits in its own
     * panel) stack at the top right, or below the legend when the chart is narrow.
     */
    private Header layoutHeader(int width, boolean screen)
    {
        Header h = new Header();
        int margin = 20;
        boolean bigName = chart != null && (headingProgram() != null || focused != null);
        // on screen, one graph on its own has the "Back to all graphs" bar above its heading
        h.bar = screen && focused != null ? FOCUS_BAR_H : 0;
        h.titleY = margin + h.bar + (bigName ? 20 : 16);
        h.subtitleY = h.titleY + (bigName ? 22 : 20);
        h.legendY = h.subtitleY + 10;

        if (chart != null)
        {
            List<RadarChart.Series> singles = chart.isSmallMultiples() ? Collections.emptyList() : chart.overlaySeries();
            for (RadarChart.Series se : singles) if (se.getPrediction() != null) h.cardSeries.add(se);
        }
        int k = h.cardSeries.size();
        int gap = 10;
        boolean beside = k > 0 && width >= 760;
        int cardCols = k == 0 ? 0 : beside ? (k > 2 && width >= 1240 ? 2 : 1)
                     : Math.max(1, Math.min(k, (width - 2 * margin + gap) / (PRED_CARD_W + gap)));
        int x0 = beside ? width - margin - cardCols * PRED_CARD_W - (cardCols - 1) * gap : margin;
        h.textWidth = beside ? x0 - margin - 16 : width - 2 * margin;

        // the legend: one column while it is short, otherwise as many columns as fit, so an
        // overlay of a dozen shapes does not push the plot off the bottom
        List<Object[]> entries = legendEntries();
        FontMetrics fm = getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        int widest = 0;
        for (Object[] e : entries) widest = Math.max(widest, fm.stringWidth((String) e[1]));
        h.legendColW = Math.min(h.textWidth, widest + 44 + 24);
        int legendCols = entries.size() <= 4 ? 1 : Math.max(1, Math.min(entries.size(), h.textWidth / Math.max(1, h.legendColW)));
        if (legendCols == 1) h.legendColW = h.textWidth;
        h.legendRows = (int) Math.ceil(entries.size() / (double) legendCols);
        int legendBottom = h.legendY + 18 * h.legendRows;

        int bottom = legendBottom;
        int y0 = beside ? margin - 6 + h.bar : legendBottom + 8;
        for (int i = 0; i < k; i++)
        {
            int cx = x0 + (i % cardCols) * (PRED_CARD_W + gap), cy = y0 + (i / cardCols) * (PRED_CARD_H + gap);
            h.cards.add(new Rectangle(cx, cy, PRED_CARD_W, PRED_CARD_H));
            bottom = Math.max(bottom, cy + PRED_CARD_H);
        }
        h.top = bottom + 16;
        return h;
    }

    /**
     * The bar above one graph shown on its own: a "Back to all graphs" button (also Esc) and
     * which graph of how many this is, with the keys that step through the others.
     */
    private void drawFocusBar(Graphics2D g2, int width, Font smallFont)
    {
        int margin = 20;
        Font buttonFont = new Font(Font.SANS_SERIF, Font.BOLD, 12);
        g2.setFont(buttonFont);
        FontMetrics fm = g2.getFontMetrics();
        String label = "←  Back to all graphs";
        Font keyFont = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
        int keyW = g2.getFontMetrics(keyFont).stringWidth("Esc");
        backButton = new Rectangle(margin, 10, fm.stringWidth(label) + 24 + 8 + keyW, 26);
        g2.setColor(hoverBack ? new Color(0xe9e7f6) : CARD);
        g2.fillRoundRect(backButton.x, backButton.y, backButton.width, backButton.height, 8, 8);
        g2.setColor(hoverBack ? new Color(0x40318d) : BASELINE);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(backButton.x, backButton.y, backButton.width, backButton.height, 8, 8);
        g2.setColor(INK_PRIMARY);
        g2.drawString(label, backButton.x + 12, backButton.y + 17);
        g2.setFont(keyFont);                      // its key, in grey after the label
        g2.setColor(Shortcuts.KEY_INK);
        g2.drawString("Esc", backButton.x + 12 + fm.stringWidth(label) + 8, backButton.y + 17);

        List<RadarChart.Series> graphs = fullChart.graphs();
        int i = graphs.indexOf(focused);
        String where = "Graph " + (i + 1) + " of " + graphs.size()
                + (graphs.size() > 1 ? "  ·  ← → for the others" : "") + "  ·  Esc to go back";
        g2.setFont(smallFont);
        g2.setColor(INK_MUTED);
        int x = backButton.x + backButton.width + 14;
        g2.drawString(ellipsize(g2, where, width - x - margin), x, backButton.y + 17);
        g2.setColor(GRIDLINE);
        g2.drawLine(margin, FOCUS_BAR_H + 8, width - margin, FOCUS_BAR_H + 8);
    }

    /**
     * The program whose name heads the chart: the one the chart is about. Side by side every
     * panel is titled with its own program, so the chart keeps its general title.
     */
    private RadarChart.Series headingProgram()
    {
        return chart == null || chart.isSmallMultiples() ? null : chart.mainProgram();
    }

    private boolean anyFilePrediction()
    {
        return chart != null && chart.facets().stream().anyMatch(se -> se.getPrediction() != null);
    }

    /**
     * A program's predicted type: the best-fitting category and the runners-up as fit bars
     * (the predicted one in the predicted shape's colour), with a tick at the 0.5 match mark.
     * compact = the strip at the foot of a program file's panel; otherwise a card.
     */
    private void drawPrediction(Graphics2D g2, RadarChart.Series se, Rectangle r, boolean compact, boolean named)
    {
        RadarChart.Prediction pr = se.getPrediction();
        CategoryProfiler.CategoryScore best = pr.best();
        Font small = new Font(Font.SANS_SERIF, Font.PLAIN, compact ? 10 : 11);
        int x = r.x, w = r.width, y = r.y, rowsTop, rowH = compact ? 13 : 16, labelW = compact ? 76 : 96;
        if (!compact)
        {
            g2.setColor(CARD);
            g2.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            g2.setColor(GRIDLINE);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
            x += 12;
            w -= 24;
            y += 8;
            g2.setFont(small.deriveFont(Font.BOLD));
            g2.setColor(INK_MUTED);
            g2.drawString(ellipsize(g2, "PREDICTED TYPE" + (named ? " \u00b7 " + se.getName() : ""), w), x, y + 11);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));
            g2.setColor(INK_PRIMARY);
            g2.drawString(best.category, x, y + 32);
            int typeW = g2.getFontMetrics().stringWidth(best.category);
            g2.setFont(small);
            g2.setColor(INK_SECONDARY);
            g2.drawString(ellipsize(g2, String.format("  fit %.2f", best.fit)
                    + (best.matches() ? "" : " \u00b7 no category reaches 0.5"), w - typeW), x + typeW, y + 32);
            rowsTop = y + 42;
        }
        else
        {
            g2.setFont(small.deriveFont(Font.BOLD));
            g2.setColor(INK_PRIMARY);
            g2.drawString(ellipsize(g2, "Predicted type: " + best.category + String.format("  (fit %.2f)", best.fit), w), x, y + 10);
            rowsTop = y + 14;
        }

        List<CategoryProfiler.CategoryScore> top = pr.top(PRED_ROWS);
        // the predicted bar takes the colour of the predicted shape on the chart (neutral when it is not charted)
        RadarChart.Style shapeStyle = chart.predictedStyle(se);
        Color topColor = shapeStyle != null ? shapeStyle.color : INK_SECONDARY;
        double scaleMax = Math.max(1.5, Double.isNaN(best.fit) ? 0 : best.fit);
        int trackX = x + labelW + 6, trackW = Math.max(20, w - labelW - 6 - 40);
        g2.setFont(small);
        FontMetrics fm = g2.getFontMetrics();
        for (int k = 0; k < top.size(); k++)
        {
            CategoryProfiler.CategoryScore cs = top.get(k);
            int rowY = rowsTop + k * rowH;
            g2.setColor(k == 0 ? INK_PRIMARY : INK_SECONDARY);
            g2.drawString(ellipsize(g2, cs.category, labelW), x, rowY + fm.getAscent());
            int barY = rowY + (rowH - 7) / 2 + 1;
            g2.setColor(GRIDLINE);
            g2.fillRoundRect(trackX, barY, trackW, 7, 4, 4);
            double f = Double.isNaN(cs.fit) ? 0 : Math.max(0, Math.min(scaleMax, cs.fit)) / scaleMax;
            g2.setColor(k == 0 ? topColor : BAR_OTHER);
            if (f > 0) g2.fillRoundRect(trackX, barY, (int) Math.max(4, Math.round(f * trackW)), 7, 4, 4);
            int tick = trackX + (int) Math.round(CategoryProfiler.MATCH_FIT / scaleMax * trackW);
            g2.setColor(INK_SECONDARY);
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(tick, barY - 2, tick, barY + 8);
            String v = Double.isNaN(cs.fit) ? "n/a" : String.format("%.2f", cs.fit);
            g2.setColor(INK_SECONDARY);
            g2.drawString(v, x + w - fm.stringWidth(v), rowY + fm.getAscent());
        }
        if (!compact)
        {
            g2.setFont(small);
            g2.setColor(INK_MUTED);
            g2.drawString(ellipsize(g2, pr.isHeldOut() ? "Tick = 0.5, a match \u00b7 own listing held out"
                                                         : "Fit to each category profile \u00b7 tick = 0.5, a match", w),
                    x, rowsTop + PRED_ROWS * rowH + 12);
        }
    }

    /** One plot for a single chart, or a grid of panels (one per category) for small multiples. */
    private List<Cell> layoutCells(int x, int y, int w, int h, int labelPad)
    {
        List<Cell> out = new ArrayList<>();
        if (!chart.isSmallMultiples())
        {
            Cell c = new Cell(chart.overlaySeries(), null);
            c.frame = plotBounds;
            c.clip = plotBounds;
            c.fitRadius = Math.max(40, Math.min(w, h) / 2.0 - labelPad);
            c.fitCentreX = x + w / 2.0;
            c.fitCentreY = y + h / 2.0;
            out.add(c);
            return out;
        }

        List<RadarChart.Series> facets = chart.facets();
        int k = facets.size();
        int bestCols = 1;
        double bestSize = -1;
        for (int cols = 1; cols <= k; cols++)
        {
            int rows = (int) Math.ceil(k / (double) cols);
            double size = Math.min(w / cols - 8, h / rows - PANEL_TITLE_HEIGHT - 10);   // the plot's side
            if (size > bestSize + 0.5) { bestSize = size; bestCols = cols; }
        }
        int cols = bestCols;
        int rows = (int) Math.ceil(k / (double) cols);
        int cellW = w / cols, cellH = h / rows;
        for (int i = 0; i < k; i++)
        {
            RadarChart.Series facet = facets.get(i);
            Cell c = new Cell(Collections.singletonList(facet), facet);   // only this one graph in its panel
            c.frame = new Rectangle(x + (i % cols) * cellW, y + (i / cols) * cellH, cellW, cellH);
            int strip = facet.getPrediction() != null ? PANEL_PRED_H : 0;   // the file's predicted type
            c.clip = new Rectangle(c.frame.x + 4, c.frame.y + PANEL_TITLE_HEIGHT + 2,
                                   c.frame.width - 8, c.frame.height - PANEL_TITLE_HEIGHT - 8 - strip);
            c.fitRadius = Math.max(30, Math.min(c.clip.width, c.clip.height) / 2.0 - labelPad);
            c.fitCentreX = c.clip.getCenterX();
            c.fitCentreY = c.clip.getCenterY();
            out.add(c);
        }
        return out;
    }

    /** Rings, spokes, the cell's series and spoke labels, around (centreX, centreY) at radius. */
    private void drawPlot(Graphics2D g2, Cell cell, List<RadarChart.Axis> axes, boolean named, Font smallFont)
    {
        int n = axes.size();

        // rings and spokes (hairlines, recessive); normalised: one ring per spread, the mean dashed
        boolean norm = isNormalisedShown();
        double[] zRings = RadarChart.Normalisation.rings();
        if (norm)
        {
            for (double z : zRings)
            {
                g2.setColor(z == 0 ? BASELINE : GRIDLINE);
                g2.setStroke(z == 0 ? new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[] {5f, 4f}, 0f)
                                    : new BasicStroke(1f));
                g2.draw(ringPath(n, radius * RadarChart.Normalisation.ringRadius(z)));
            }
            g2.setColor(BASELINE);
            g2.setStroke(new BasicStroke(1f));
            g2.draw(ringPath(n, radius));
        }
        else
        {
            for (int r = 1; r <= 4; r++)
            {
                g2.setColor(r == 4 ? BASELINE : GRIDLINE);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(ringPath(n, radius * r / 4.0));
            }
        }
        g2.setColor(GRIDLINE);
        for (int i = 0; i < n; i++)
        {
            Point2D p = point(i, n, radius);
            g2.draw(new Line2D.Double(centreX, centreY, p.getX(), p.getY()));
        }
        g2.setFont(smallFont);
        g2.setColor(INK_MUTED);
        if (radius >= 80)
        {
            if (norm)
            {
                // ring labels: spreads from the corpus mean
                for (double z : zRings)
                    g2.drawString(RadarChart.Normalisation.ringLabel(z), (float) (centreX + 4),
                            (float) (centreY - radius * RadarChart.Normalisation.ringRadius(z) - 3));
            }
            else
            {
                for (int r = 1; r <= 3; r++)
                {
                    // ring labels: share of the spoke's scale (the rim is the 95th percentile, see subtitle)
                    g2.drawString(r * 25 + "%", (float) (centreX + 4), (float) (centreY - radius * r / 4.0 - 3));
                }
            }
        }

        // spokes whose value every charted program shares: a red band along the spoke
        for (int i = 0; i < n; i++)
        {
            if (!shared.containsKey(axes.get(i).dataPoint)) continue;
            double a = angle(i, n), half = Math.min(Math.PI / n * 0.55, 0.12);
            Path2D band = new Path2D.Double();
            band.moveTo(centreX, centreY);
            band.lineTo(centreX + radius * Math.cos(a - half), centreY + radius * Math.sin(a - half));
            band.lineTo(centreX + radius * Math.cos(a + half), centreY + radius * Math.sin(a + half));
            band.closePath();
            g2.setColor(new Color(HIGHLIGHT.getRed(), HIGHLIGHT.getGreen(), HIGHLIGHT.getBlue(), 46));
            g2.fill(band);
            g2.setColor(HIGHLIGHT);
            g2.setStroke(new BasicStroke(1.6f));
            Point2D rim = point(i, n, radius);
            g2.draw(new Line2D.Double(centreX, centreY, rim.getX(), rim.getY()));
        }

        // series: light fill first, then outlines, then markers on top. While a legend row is
        // pointed at, its shape is drawn last, thicker and filled, and the others are faded.
        boolean fade = onScreen && emphasised != null && cell.series.size() > 1 && cell.series.contains(emphasised);
        List<RadarChart.Series> order = new ArrayList<>(cell.series);
        if (fade) { order.remove(emphasised); order.add(emphasised); }
        for (RadarChart.Series se : order)
        {
            if (fade && se != emphasised) continue;
            Path2D shape = seriesPath(se, axes);
            Color c = se.getStyle().color;
            // fills get lighter as shapes pile up, and stop at eight, where they would only muddy the centre
            int alpha = fade ? 50 : order.size() <= 4 ? 26 : order.size() <= 7 ? 16 : 0;
            if (alpha == 0) continue;
            g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha));
            g2.fill(shape);
        }
        for (RadarChart.Series se : order)
        {
            Color c = se.getStyle().color;
            boolean faded = fade && se != emphasised;
            g2.setColor(faded ? new Color(c.getRed(), c.getGreen(), c.getBlue(), 64) : c);
            g2.setStroke(strokeFor(se.getStyle(), fade && !faded ? 3.2f : faded ? 1.4f : 2f));
            g2.draw(seriesPath(se, axes));
        }
        // markers only while spokes are far enough apart (zooming in brings them back)
        if (2 * Math.PI * radius / n >= MARKER_SPACING)
        {
            for (RadarChart.Series se : order)
            {
                if (fade && se != emphasised) continue;
                for (int i = 0; i < n; i++)
                {
                    double v = radiusOf(se, axes.get(i).dataPoint);
                    Point2D p = point(i, n, radius * (Double.isNaN(v) ? 0 : v));
                    drawMarker(g2, se.getStyle(), p.getX(), p.getY(), MARKER_SIZE, Double.isNaN(v));
                }
            }
        }

        // a ring where a shared value away from the centre sits (every shape passes through it)
        for (int i = 0; i < n; i++)
        {
            Double v = shared.get(axes.get(i).dataPoint);
            if (v == null) continue;
            double sc = axes.get(i).scale(v);
            if (norm && !Double.isNaN(sc)) sc = chart.getNormalisation().radius(axes.get(i).dataPoint, sc);
            else if (Double.isNaN(sc) || sc < 0.02) continue;
            if (Double.isNaN(sc)) continue;
            Point2D p = point(i, n, radius * sc);
            g2.setColor(HIGHLIGHT);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new Ellipse2D.Double(p.getX() - 7, p.getY() - 7, 14, 14));
        }

        // spoke labels: names when few, numbers when many (and in small multiples); shared ones in red
        g2.setFont(smallFont);
        FontMetrics fm = g2.getFontMetrics();
        Font boldSmall = smallFont.deriveFont(Font.BOLD);
        for (int i = 0; i < n; i++)
        {
            Point2D p = point(i, n, radius + 10);
            double angle = angle(i, n);
            boolean hi = shared.containsKey(axes.get(i).dataPoint);
            g2.setFont(hi ? boldSmall : smallFont);
            g2.setColor(hi ? HIGHLIGHT : INK_SECONDARY);
            if (named) drawSpokeName(g2, axes.get(i).getName(), p, angle, g2.getFontMetrics());
            else drawCentred(g2, String.valueOf(i + 1), p, angle, g2.getFontMetrics());
        }
        g2.setFont(smallFont);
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
            double v = radiusOf(se, axes.get(i).dataPoint);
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

    static Stroke strokeFor(RadarChart.Style style)
    {
        return strokeFor(style, 2f);
    }

    static Stroke strokeFor(RadarChart.Style style, float width)
    {
        return style.dash == null
                ? new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
                : new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, style.dash, 0f);
    }

    /** Marker shape per series style; hollow when the data point is n/a for that series. */
    static void drawMarker(Graphics2D g2, RadarChart.Style style, double x, double y, double size, boolean hollow)
    {
        double h = size / 2;
        Shape shape;
        switch (style.marker)
        {
            case CIRCLE:
                shape = new Ellipse2D.Double(x - h, y - h, size, size);
                break;
            case SQUARE:
                shape = new Rectangle2D.Double(x - h, y - h, size, size);
                break;
            case TRIANGLE:
            {
                Path2D t = new Path2D.Double();
                t.moveTo(x, y - h - 1); t.lineTo(x + h + 1, y + h); t.lineTo(x - h - 1, y + h); t.closePath();
                shape = t;
                break;
            }
            case DIAMOND:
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
        Color c = style.color;
        // a thin surface ring keeps overlapping markers apart (2px on large markers, 1px on small ones)
        g2.setColor(SURFACE);
        g2.setStroke(new BasicStroke(size >= 8 ? 4f : 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(shape);
        if (hollow)
        {
            g2.fill(shape);
            g2.setColor(c);
            g2.setStroke(new BasicStroke(size >= 8 ? 1.5f : 1.1f));
            g2.draw(shape);
        }
        else
        {
            g2.setColor(c);
            g2.fill(shape);
        }
    }

    private void drawSeriesSwatch(Graphics2D g2, RadarChart.Style style, int x, int y, int length)
    {
        g2.setColor(style.color);
        g2.setStroke(strokeFor(style));
        g2.draw(new Line2D.Double(x, y, x + length, y));
        drawMarker(g2, style, x + length / 2.0, y, LEGEND_MARKER_SIZE, false);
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
        Font bold = font.deriveFont(Font.BOLD);
        for (int i = 0; i < axes.size(); i++)
        {
            RadarChart.Axis a = axes.get(i);
            Double same = shared.get(a.dataPoint);
            g2.setFont(same != null ? bold : font);
            g2.setColor(same != null ? HIGHLIGHT : INK_SECONDARY);
            String num = (i + 1) + ".";
            g2.drawString(num, x, row);
            g2.setColor(same != null ? HIGHLIGHT : INK_PRIMARY);
            // the shared value comes before the group so a long name keeps it when shortened
            String text = a.getName() + (same != null ? "  = " + CategoryProfiler.fmt(same) + " in all" : "")
                    + "  [" + a.getGroup() + "]";
            g2.drawString(ellipsize(g2, text, w - 30), x + 30, row);
            row += 17;
        }
        g2.setFont(font);
    }

    // =====================================================================================
    // Hover: every series' value on the nearest spoke
    // =====================================================================================

    @Override
    public String getToolTipText(MouseEvent e)
    {
        if (chart == null || dragStart != null) return null;
        if (focused != null && backButton != null && backButton.contains(e.getPoint()))
            return "Back to all graphs (Esc)";
        RadarChart.Series legend = legendSeriesAt(e.getPoint());
        if (legend != null) return "<html><b>" + escape(legend.getName()) + "</b> is drawn forward while you point here; "
                + "click to view it on its own</html>";
        RadarChart.Series panel = panelAt(e.getPoint());
        String openHint = panel == null ? null
                : "<span style='color:#898781'>Click to view this panel on its own</span>";
        Cell cell = lastAxes.size() < 3 ? null : cellAt(e.getX(), e.getY());
        double dx = cell == null ? 0 : e.getX() - cell.centreX, dy = cell == null ? 0 : e.getY() - cell.centreY;
        double dist = Math.hypot(dx, dy);
        if (cell == null || dist > cell.radius + 40 || dist < 6)
            return panel == null ? null : "<html>Click to view <b>" + escape(panel.getName()) + "</b> on its own</html>";
        int n = lastAxes.size();
        double a = Math.atan2(dy, dx) + Math.PI / 2;
        if (a < 0) a += 2 * Math.PI;
        int i = (int) Math.round(a / (2 * Math.PI / n)) % n;

        RadarChart.Axis axis = lastAxes.get(i);
        StringBuilder sb = new StringBuilder("<html>");
        if (cell.facet != null) sb.append("<span style='color:#52514e'>Panel: ").append(escape(cell.facet.getName())).append("</span><br>");
        sb.append("<b>").append(i + 1).append(". ").append(escape(axis.getName()))
                .append("</b><br><span style='color:#52514e'>").append(axis.getGroup())
                .append(" · centre ").append(CategoryProfiler.fmt(axis.low))
                .append(", rim ").append(CategoryProfiler.fmt(axis.high)).append("</span><br>");
        if (shared.containsKey(axis.dataPoint))
            sb.append("<span style='color:#d7263d'><b>Same value in all ").append(sharedProgramCount())
              .append(" programs: ").append(CategoryProfiler.fmt(shared.get(axis.dataPoint))).append("</b></span><br>");
        for (RadarChart.Series se : cell.series)
        {
            double raw = se.raw[axis.dataPoint], scaled = se.scaled[axis.dataPoint];
            sb.append(escape(se.getName())).append(": ").append(Double.isNaN(raw) ? "n/a" : CategoryProfiler.fmt(raw));
            if (!Double.isNaN(scaled)) sb.append(String.format(" (%.0f%% of scale", scaled * 100));
            double z = chart.getNormalisation() == null ? Double.NaN : chart.getNormalisation().z(axis.dataPoint, scaled);
            if (!Double.isNaN(scaled)) sb.append(Double.isNaN(z) ? ")" : String.format(java.util.Locale.ROOT, ", %+.2f spreads from the mean)", z));
            sb.append("<br>");
        }
        if (openHint != null) sb.append(openHint);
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

    /** Shortens in the middle, keeping the end (a file's part number and extension) when it has to cut. */
    private static String ellipsizeMiddle(Graphics2D g2, String s, int maxWidth)
    {
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(s) <= maxWidth) return s;
        String tail = s.substring(Math.max(0, s.length() - Math.min(10, s.length() / 3)));
        String dots = "\u2026";
        int end = s.length() - tail.length();
        while (end > 0 && fm.stringWidth(s.substring(0, end) + dots + tail) > maxWidth) end--;
        return end == 0 ? ellipsize(g2, s, maxWidth) : s.substring(0, end) + dots + tail;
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
