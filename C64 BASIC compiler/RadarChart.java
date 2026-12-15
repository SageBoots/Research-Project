import java.awt.Color;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * RadarChart
 * ----------
 * The data behind a radar chart: one spoke per scalar analyzer data point (the same data
 * points BasicAnalyzer reports and CategoryProfiler profiles, see AnalysisDataPoints) and one
 * series per program or category of programs.
 *
 * Series: the program in the editor (the "current program"), any number of program files
 * (corpus files or listings anywhere on disk), any corpus categories (Games, Floppy, ...),
 * any authors (the corpus programs AuthorDetector credits to them), one hand-picked folder,
 * and the whole corpus. Single programs carry their detected author, shown in the legend
 * and the panel titles.
 *
 * Predicted type: every single program (the current program and each program file) is
 * scored against the corpus category profiles (CategoryProfiler.rankCategories); its
 * prediction is the best-fitting category, with the runners-up. A program from the corpus
 * is scored by profiles built without its own listing. With showPredicted, the predicted
 * category's average shape is charted too (PREDICTED series, its own panel side by side).
 *
 * Layout: OVERLAY draws every series on one chart (up to OVERLAY_LIMIT, each in its own
 * validated colour, dash pattern and marker) for direct comparison. SIDE_BY_SIDE gives every
 * series its own panel ("facets") on the same spokes and scales, and each panel shows only
 * that one graph: the current program, each program file, category, author or folder, and
 * the whole corpus are all panels of their own, so any number can be compared at once.
 *
 * Which spokes are shown follows the AnalysisConfig: a data point appears only while its
 * AnalysisConfig flag is ticked. Every data point is computed with all groups on, so ticking
 * or unticking a group only changes the view, and per-line/per-token rates stay correct.
 *
 * Scale: each spoke runs from the 5th percentile (centre) to the 95th percentile (rim) of
 * that data point across the reference corpus (the whole BASIC Programs corpus), so charts
 * made at different times share one scale. A program series plots its own value; a category
 * series plots the average position of its programs on each spoke, like a profile.
 *
 * Normalised view (Normalisation): the same positions standardised spoke by spoke the way
 * CategoryPredictor measures distance, so a gap on the chart is a gap the predictor penalises.
 */
public class RadarChart
{
    /**
     * PROGRAM = the program in the editor; FILE = a program file added for comparison;
     * AUTHOR = the average of the corpus programs credited to one author; PREDICTED = the
     * average of the category a single program is predicted to be.
     */
    public enum Kind { PROGRAM, FILE, WHOLE_CORPUS, FOLDER, CATEGORY, AUTHOR, PREDICTED }

    /** What a single program is predicted to be: its fit to every category profile, best first. */
    public static final class Prediction
    {
        final List<CategoryProfiler.CategoryScore> ranking;
        final boolean heldOut;      // the program is in the corpus: its listing was left out of the profiles

        Prediction(List<CategoryProfiler.CategoryScore> ranking, boolean heldOut)
        {
            this.ranking = Collections.unmodifiableList(ranking);
            this.heldOut = heldOut;
        }

        /** The predicted type: the best-fitting category. */
        public CategoryProfiler.CategoryScore best() { return ranking.get(0); }
        public String type() { return best().category; }
        public List<CategoryProfiler.CategoryScore> top(int n) { return ranking.subList(0, Math.min(n, ranking.size())); }
        public boolean isHeldOut() { return heldOut; }
    }

    public enum Layout { OVERLAY, SIDE_BY_SIDE }

    public enum Marker { CIRCLE, SQUARE, TRIANGLE, DIAMOND, CROSS }

    /**
     * How a series is drawn. Six hues from the categorical palette that pass the all-pairs
     * CVD and normal-vision checks for overlapping shapes (validate_palette.js --pairs all:
     * blue, aqua, violet, green, yellow, magenta; orange and red are left out, orange because
     * it fails beside yellow and green, red because it marks shared-value spokes). Each hue
     * comes twice -- first with its own dash pattern and marker, then again with a different
     * dash pattern AND marker -- so even twelve overlaid shapes differ by more than colour.
     * The order is the order an overlay hands styles out in: the six hues first, so charts
     * of up to six shapes never repeat a hue. Low-contrast hues are always backed by the
     * legend, the value table and the tooltips.
     */
    public enum Style
    {
        BLUE(0x2a78d6, null, Marker.CIRCLE),
        AQUA(0x1baf7a, new float[] {9f, 4f}, Marker.SQUARE),
        VIOLET(0x4a3aa7, new float[] {3f, 3f}, Marker.TRIANGLE),
        GREEN(0x008300, new float[] {12f, 3f, 2f, 3f}, Marker.DIAMOND),
        YELLOW(0xeda100, new float[] {6f, 3f, 2f, 3f, 2f, 3f}, Marker.CROSS),
        MAGENTA(0xe87ba4, null, Marker.DIAMOND),
        // the same hues again, each with a different dash pattern and marker than above
        BLUE_DOTTED(0x2a78d6, new float[] {3f, 3f}, Marker.SQUARE),
        AQUA_DASH_DOT(0x1baf7a, new float[] {12f, 3f, 2f, 3f}, Marker.TRIANGLE),
        VIOLET_DASHED(0x4a3aa7, new float[] {9f, 4f}, Marker.CIRCLE),
        GREEN_DOTTED(0x008300, new float[] {3f, 3f}, Marker.CROSS),
        YELLOW_SOLID(0xeda100, null, Marker.SQUARE),
        MAGENTA_DASH_DOT_DOT(0xe87ba4, new float[] {6f, 3f, 2f, 3f, 2f, 3f}, Marker.CIRCLE);

        public final Color color;
        public final float[] dash;     // null = solid
        public final Marker marker;

        Style(int rgb, float[] dash, Marker marker)
        {
            this.color = new Color(rgb);
            this.dash = dash;
            this.marker = marker;
        }
    }

    /** Overlay draws at most one series per style: all nine corpus categories fit with the program and the corpus. */
    public static final int OVERLAY_LIMIT = Style.values().length;

    /**
     * Each corpus category always has the same look in an overlay, whatever else is charted
     * (colour follows the category, not its position in the list). The program in the
     * editor keeps blue, the whole corpus green, program files prefer violet and authors
     * aqua, so the categories take the other eight styles and, last, aqua.
     */
    private static final Map<String, Style> CATEGORY_STYLES = new HashMap<>();
    static
    {
        String[] names = {"Application", "Floppy", "Games", "Graphic", "Hardware", "Music", "Printer", "Programming", "Utility"};
        Style[] looks = {Style.MAGENTA, Style.BLUE_DOTTED, Style.YELLOW, Style.AQUA_DASH_DOT, Style.VIOLET_DASHED,
                         Style.GREEN_DOTTED, Style.YELLOW_SOLID, Style.MAGENTA_DASH_DOT_DOT, Style.AQUA};
        for (int i = 0; i < names.length; i++) CATEGORY_STYLES.put(names[i], looks[i]);
    }

    /** A spoke's scale for one data point. */
    public static final class Axis
    {
        final int dataPoint;   // index into AnalysisDataPoints.ALL
        final String group;
        final String name;
        final double low;      // value drawn at the centre
        final double high;     // value drawn at the rim

        Axis(int dataPoint, String group, String name, double low, double high)
        {
            this.dataPoint = dataPoint;
            this.group = group;
            this.name = name;
            this.low = low;
            this.high = high;
        }

        public String getGroup() { return group; }
        public String getName() { return name; }

        /** Position of a raw value on this spoke, 0 (centre) .. 1 (rim); NaN stays NaN. */
        double scale(double raw)
        {
            if (Double.isNaN(raw)) return Double.NaN;
            if (high <= low) return raw > low ? 1.0 : 0.0;
            return Math.max(0.0, Math.min(1.0, (raw - low) / (high - low)));
        }
    }

    /**
     * The normalised view of the spokes. A single program's position on a spoke is often at the
     * very centre or the rim (about half of them are: the value is winsorised at the 5th/95th
     * percentiles, and many data points are zero for most programs), while a category average
     * sits in between, and every spoke gets the same length whatever its spread. The predictor
     * does not see the chart like that: it measures each gap in units of that spoke's pooled
     * within-category spread. This view draws exactly that,
     *
     *     z_j = (x_j - x_j(corpus mean)) / (s_j + s_0)        (CategoryPredictor, steps 2 and 5)
     *
     * with the corpus mean on the dashed ring, one ring step per spread, the centre at
     * Z_CENTRE and the rim at Z_RIM. On a spoke, the gap between a program and a category
     * average, counted in rings, is the standardised distance whose square the predictor adds
     * up; the same gap anywhere on the chart now costs the same.
     */
    public static final class Normalisation
    {
        public static final double Z_CENTRE = -2.0, Z_RIM = 3.0;

        private final double[] mean;     // per data point (index into AnalysisDataPoints.ALL), NaN where none
        private final double[] spread;   // s_j + s_0 per data point, NaN where none
        private final int programs;      // labelled programs the means and spreads come from

        private Normalisation(double[] mean, double[] spread, int programs)
        {
            this.mean = mean;
            this.spread = spread;
            this.programs = programs;
        }

        /** From a trained predictor model: spoke j is data point dataPoints[j]. */
        static Normalisation fromModel(int[] dataPoints, double[] overall, double[] scale, int programs)
        {
            int n = AnalysisDataPoints.ALL.size();
            double[] mean = new double[n], spread = new double[n];
            Arrays.fill(mean, Double.NaN);
            Arrays.fill(spread, Double.NaN);
            for (int j = 0; j < dataPoints.length; j++)
            {
                mean[dataPoints[j]] = overall[j];
                spread[dataPoints[j]] = scale[j];
            }
            return new Normalisation(mean, spread, programs);
        }

        /** The view a prediction is drawn in: the means and spreads of the model that made it. */
        public static Normalisation of(CategoryPredictor.Result r)
        {
            return fromModel(r.dataPoints, r.overall, r.scale, r.trainingPrograms);
        }

        /**
         * The view for a chart: the means and spreads of the predictor trained on every labelled
         * corpus program (the same positions, s_j and s_0 as CategoryPredictor). Null when the
         * corpus has fewer than two labelled categories.
         */
        static Normalisation forCorpus(List<CategoryProfiler.Program> corpus, Axis[] scales)
        {
            int[] dataPoints = CategoryPredictor.scalarDataPoints();
            List<double[]> xs = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (CategoryProfiler.Program p : corpus)
            {
                if (!p.isLabelled()) continue;
                xs.add(CategoryPredictor.positions(p.scalars, scales, dataPoints));
                labels.add(p.category);
            }
            List<String> categories = new ArrayList<>(new TreeSet<>(labels));
            if (categories.size() < 2) return null;
            CategoryPredictor.Model m = CategoryPredictor.train(xs, labels, categories, dataPoints, 0);
            return fromModel(dataPoints, m.overall, m.scale, xs.size());
        }

        /** Standardised position on a data point's spoke: spreads above (+) or below (-) the corpus mean; NaN = n/a. */
        public double z(int dataPoint, double position)
        {
            double m = mean[dataPoint], s = spread[dataPoint];
            if (Double.isNaN(position) || Double.isNaN(m) || !(s > 0)) return Double.NaN;
            return (position - m) / s;
        }

        /** Where a spoke position is drawn in this view, 0 (centre) .. 1 (rim); NaN = n/a. */
        public double radius(int dataPoint, double position)
        {
            double z = z(dataPoint, position);
            return Double.isNaN(z) ? Double.NaN : ringRadius(z);
        }

        /** Radius (0 .. 1) of the ring at z spreads from the corpus mean. */
        public static double ringRadius(double z)
        {
            return Math.max(0.0, Math.min(1.0, (z - Z_CENTRE) / (Z_RIM - Z_CENTRE)));
        }

        /** The rings drawn inside the rim, as spreads from the mean (the dashed one, 0, is the mean). */
        public static double[] rings()
        {
            List<Double> out = new ArrayList<>();
            for (double z = Math.ceil(Z_CENTRE + 1e-9); z < Z_RIM; z++) out.add(z);
            return out.stream().mapToDouble(Double::doubleValue).toArray();
        }

        /** Ring label: "mean" for 0, otherwise a signed number of spreads. */
        public static String ringLabel(double z)
        {
            if (z == 0) return "mean";
            return (z > 0 ? "+" : "−") + CategoryProfiler.fmt(Math.abs(z));
        }

        public String description()
        {
            return String.format(Locale.ROOT, "Normalised: each spoke standardised as the predictor measures distance, "
                    + "(position − corpus mean) / (s_j + s_0) over %d labelled programs; dashed ring = mean, "
                    + "one ring = one spread, centre %s, rim %s.", programs, ringLabel(Z_CENTRE), ringLabel(Z_RIM));
        }
    }

    /** One program, or the average of a category of programs. */
    public static final class Series
    {
        final String name;
        final Kind kind;
        final String detail;     // panel subtitle: where a file is from, or how many programs a category averages
        final String author;     // a single program's detected author(s), or null
        final Prediction prediction;   // a single program's predicted type, or null
        final String predictedCategory; // PREDICTED: the category it averages
        final String note;       // "predicted type of X" / "for X", or null
        Series owner;            // PREDICTED: the single program it was predicted for
        java.nio.file.Path source;   // a single program's file, when it came from one (null for the editor's unsaved text)
        final int programCount;
        final double[] raw;      // per data point: the value, or the category mean (NaN = n/a)
        final double[] scaled;   // per data point: spoke position, or the category's mean position
        final int[] defined;     // per data point: programs with a value
        Style style;             // assigned for the chart's layout

        Series(String name, Kind kind, String detail, String author, Prediction prediction, String predictedCategory,
               String note, int programCount, int size)
        {
            this.note = note;
            this.name = name;
            this.kind = kind;
            this.detail = detail;
            this.author = author;
            this.prediction = prediction;
            this.predictedCategory = predictedCategory;
            this.programCount = programCount;
            this.raw = new double[size];
            this.scaled = new double[size];
            this.defined = new int[size];
        }

        /** Same data, style to be assigned again (for a chart in another layout). */
        Series(Series other)
        {
            this.name = other.name;
            this.kind = other.kind;
            this.detail = other.detail;
            this.author = other.author;
            this.prediction = other.prediction;
            this.predictedCategory = other.predictedCategory;
            this.note = other.note;
            this.programCount = other.programCount;
            this.raw = other.raw;
            this.scaled = other.scaled;
            this.defined = other.defined;
            this.source = other.source;
        }

        public String getName() { return name; }
        public Kind getKind() { return kind; }
        /** Panel subtitle, led by the detected author for a single program: "by H. H. Hagedorn \u00b7 Utility". */
        public String getDetail()
        {
            return (author == null ? "" : "by " + author + " \u00b7 ") + detail + (note == null ? "" : " \u00b7 " + note);
        }

        /** The detected author(s) of a single program, or null. */
        public String getAuthor() { return author; }

        /** A single program's predicted type, or null (no corpus profiles, or not a single program). */
        public Prediction getPrediction() { return prediction; }

        /** The file a single program was read from, or null. */
        public java.nio.file.Path getSource() { return source; }

        /** The raw value of a data point (index into AnalysisDataPoints.ALL), NaN when n/a. */
        public double rawValue(int dataPoint) { return raw[dataPoint]; }

        /** For a PREDICTED series: the program it was predicted for. */
        public Series getOwner() { return owner; }
        public Style getStyle() { return style; }
        public int getProgramCount() { return programCount; }

        /** One program rather than an average over several. */
        public boolean isSingleProgram() { return kind == Kind.PROGRAM || kind == Kind.FILE; }

        /** Legend label, e.g. "Games (21 programs)" or "View BAM.txt \u2014 by Werner Pfeil". */
        public String label()
        {
            if (isSingleProgram()) return author == null ? name : name + " \u2014 by " + author;
            return name + " (" + programCount + " program" + (programCount == 1 ? "" : "s") + ")"
                    + (note == null ? "" : " \u2014 " + note);
        }
    }

    static final int PERCENTILE_LOW = 5;
    static final int PERCENTILE_HIGH = 95;

    private final Axis[] scales;          // per data point; null for distribution data points
    private final List<Series> series;
    private final String scaleDescription;
    private final Layout layout;

    private RadarChart(Axis[] scales, List<Series> series, String scaleDescription, Layout layout)
    {
        this.scales = scales;
        this.series = Collections.unmodifiableList(series);
        this.scaleDescription = scaleDescription;
        this.layout = layout;
        assignStyles();
    }

    public List<Series> getSeries() { return series; }
    public String getScaleDescription() { return scaleDescription; }

    private Normalisation normalisation;  // the normalised view, null without two labelled corpus categories

    /** The normalised view of this chart's spokes, or null when the corpus cannot provide one. */
    public Normalisation getNormalisation() { return normalisation; }

    /**
     * Where a series sits on a data point's spoke, 0 (centre) .. 1 (rim): its scaled position,
     * or in the normalised view its standardised position (Normalisation). NaN = n/a.
     */
    public double radius(Series se, int dataPoint, boolean normalised)
    {
        double v = se.scaled[dataPoint];
        if (!normalised || normalisation == null) return v;
        return normalisation.radius(dataPoint, v);
    }
    public Layout getLayout() { return layout; }

    /**
     * The same chart in another layout (no re-analysis). Throws IllegalStateException when
     * an overlay would need more than OVERLAY_LIMIT series.
     */
    public RadarChart withLayout(Layout newLayout)
    {
        if (newLayout == layout) return this;
        RadarChart out = new RadarChart(scales, copySeries(series), scaleDescription, newLayout);
        out.normalisation = normalisation;
        return out;
    }

    /** Copies of the series with their PREDICTED owners pointing at the copies. */
    private static List<Series> copySeries(List<Series> series)
    {
        Map<Series, Series> copy = new IdentityHashMap<>();
        List<Series> out = new ArrayList<>();
        for (Series s : series) { Series c = new Series(s); copy.put(s, c); out.add(c); }
        for (Series s : series) if (s.owner != null) copy.get(s).owner = copy.get(s.owner);
        return out;
    }

    /**
     * The graphs a viewer can pick to see on their own, in the order they are shown: side by
     * side, one per panel; otherwise every series drawn on the single chart.
     */
    public List<Series> graphs()
    {
        return isSmallMultiples() ? facets() : overlaySeries();
    }

    /**
     * A chart of one of this chart's series by itself: the same spokes and scales (so the shape
     * is unchanged), no reference series, and the colour it had on this chart. A single
     * program keeps its predicted type.
     */
    public RadarChart only(Series s)
    {
        Series copy = new Series(s);
        RadarChart one = new RadarChart(scales, new ArrayList<>(Collections.singletonList(copy)), scaleDescription, Layout.OVERLAY);
        one.normalisation = normalisation;
        if (s.style != null) copy.style = s.style;
        return one;
    }

    /** True when build() had to show the chart side by side because an overlay would need too many series. */
    public boolean wasSwitchedToSideBySide() { return switchedToSideBySide; }
    private boolean switchedToSideBySide;

    /**
     * The program the chart is about, shown as its heading: the current program, or the only
     * program file when there is no current program; null otherwise.
     */
    public Series mainProgram()
    {
        Series only = null;
        int singles = 0;
        for (Series s : series)
        {
            if (s.kind == Kind.PROGRAM) return s;
            if (s.kind == Kind.FILE) { singles++; only = s; }
        }
        return singles == 1 ? only : null;
    }

    /**
     * Styles follow the kind of series where they can: the current program is always blue
     * and the whole corpus always green. Side by side, where every panel holds one graph,
     * program-file panels are violet, author panels aqua and category or folder panels yellow
     * (the panel title names each one). In an overlay every series needs its own style: files
     * prefer violet, authors aqua and categories yellow, then take the next free style.
     */
    private void assignStyles()
    {
        // a predicted category that is already on the chart is not drawn twice and shares its twin's style
        List<Series> drawn = overlaySeries();
        if (isSmallMultiples())
        {
            for (Series s : series) s.style = null;
            for (Series s : drawn) s.style = preferredStyle(s.kind);
            for (Series s : series) if (s.style == null) s.style = twinOf(s, drawn).style;
            return;
        }
        EnumSet<Style> used = EnumSet.noneOf(Style.class);
        for (Series s : series)
        {
            s.style = s.kind == Kind.PROGRAM ? Style.BLUE : s.kind == Kind.WHOLE_CORPUS ? Style.GREEN : null;
            if (s.style != null) used.add(s.style);
        }
        // one chart: every drawn series needs its own style. Categories (and a predicted
        // category) first claim their own fixed look, then files and authors their preferred
        // style, then the rest take the first free style in order.
        for (Series s : drawn)
        {
            Style own = s.style == null ? categoryStyle(s) : null;
            if (own != null && used.add(own)) s.style = own;
        }
        for (Series s : drawn)
        {
            if (s.style != null || categoryStyle(s) != null) continue;
            Style preferred = preferredStyle(s.kind);
            if (used.add(preferred)) s.style = preferred;
        }
        for (Series s : drawn)
        {
            if (s.style != null) continue;
            for (Style alt : Style.values())
                if (s.style == null && used.add(alt)) s.style = alt;
            if (s.style == null)
                throw new IllegalStateException("An overlay can show at most " + OVERLAY_LIMIT + " series so their "
                        + "colours stay distinguishable; this chart has " + drawn.size() + ". Use Side by side.");
        }
        for (Series s : series) if (s.style == null) s.style = twinOf(s, drawn).style;
    }

    /** Series drawn on a single chart: all of them except a predicted category that is already shown. */
    public List<Series> overlaySeries()
    {
        List<Series> out = new ArrayList<>();
        for (Series s : series) if (twinOf(s, out) == null) out.add(s);
        return out;
    }

    /** For a PREDICTED series: an earlier series in shown that charts the same category, or null. */
    private static Series twinOf(Series s, List<Series> shown)
    {
        if (s.kind != Kind.PREDICTED) return null;
        for (Series t : shown)
        {
            if (t == s) continue;
            if (t.kind == Kind.CATEGORY && t.name.equals(s.predictedCategory)) return t;
            if (t.kind == Kind.PREDICTED && t.predictedCategory.equals(s.predictedCategory)) return t;
        }
        return null;
    }

    /**
     * The style of the shape charted for a single program's predicted type (its PREDICTED
     * series, or the requested category it was predicted to be), or null when not charted.
     */
    public Style predictedStyle(Series single)
    {
        for (Series s : series)
        {
            if (s.kind == Kind.PREDICTED && s.owner == single) return s.style;
            if (single.kind == Kind.PROGRAM && s.kind == Kind.CATEGORY && s.note != null) return s.style;
        }
        return null;
    }

    /** Number of series an overlay of this chart would draw. */
    public int overlayCount() { return overlaySeries().size(); }

    /** The look a corpus category always has in an overlay (null for a folder name that is not a category). */
    public static Style categoryStyle(String category)
    {
        return CATEGORY_STYLES.get(category);
    }

    /** A corpus category's (or predicted category's) own overlay style; null for anything else. */
    private static Style categoryStyle(Series s)
    {
        if (s.kind == Kind.CATEGORY) return CATEGORY_STYLES.get(s.name);
        if (s.kind == Kind.PREDICTED) return CATEGORY_STYLES.get(s.predictedCategory);
        return null;
    }

    private static Style preferredStyle(Kind kind)
    {
        switch (kind)
        {
            case PROGRAM: return Style.BLUE;
            case WHOLE_CORPUS: return Style.GREEN;
            case FILE: return Style.VIOLET;
            case AUTHOR: return Style.AQUA;
            default: return Style.YELLOW;   // category, folder, predicted type
        }
    }

    /**
     * The panels when side by side, in chart order: every series, each in a panel of its own
     * and drawn alone in it (a predicted category that is already charted is not repeated).
     */
    public List<Series> facets()
    {
        return overlaySeries();
    }

    /** Side by side with two or more graphs: one panel each, holding only that graph. */
    public boolean isSmallMultiples()
    {
        return layout == Layout.SIDE_BY_SIDE && facets().size() >= 2;
    }

    /** The spokes to draw: scalar data points whose AnalysisConfig flag is on, in report order. */
    public List<Axis> axes(AnalysisConfig config)
    {
        List<Axis> out = new ArrayList<>();
        for (Axis a : scales)
            if (a != null && AnalysisDataPoints.isEnabled(config, a.group)) out.add(a);
        return out;
    }

    /** Number of AnalysisConfig groups contributing spokes. */
    public int groupCount(AnalysisConfig config)
    {
        Set<String> groups = new HashSet<>();
        for (Axis a : axes(config)) groups.add(a.group);
        return groups.size();
    }

    public String title()
    {
        if (isSmallMultiples())
        {
            StringBuilder sb = new StringBuilder("Side by side: ");
            List<Series> facets = facets();
            for (int i = 0; i < facets.size(); i++) sb.append(i == 0 ? "" : ", ").append(facets.get(i).name);
            return sb.toString();
        }
        StringBuilder sb = new StringBuilder("Radar chart: ");
        List<Series> drawn = overlaySeries();
        for (int i = 0; i < drawn.size(); i++)
        {
            if (i > 0) sb.append(i == drawn.size() - 1 ? " vs " : ", ");
            sb.append(drawn.get(i).name);
        }
        return sb.toString();
    }

    // =====================================================================================
    // Building a chart
    // =====================================================================================

    /** What to put on a chart. */
    public static final class Request
    {
        String programName;         // null = no current-program series
        String programSource;
        Path programPath;           // the file the current program was opened from, or null
        // predict every single program's type from the corpus profiles, and also chart each
        // predicted category's average shape (both only while Features.PROFILER is on)
        boolean predict = Features.PROFILER;
        boolean showPredicted = Features.PROFILER;
        boolean wholeCorpus;
        Path folder;                // null = no folder category
        final List<Path> files = new ArrayList<>();          // program files to compare
        final List<String> categories = new ArrayList<>();   // corpus category folders to chart
        final List<String> authors = new ArrayList<>();      // authors whose corpus programs to average
        Layout layout = Layout.OVERLAY;

        public Request program(String name, String source) { this.programName = name; this.programSource = source; return this; }
        public Request programPath(Path path) { this.programPath = path; return this; }
        public Request predictions(boolean on) { this.predict = on; return this; }
        public Request showPredicted(boolean on) { this.showPredicted = on; return this; }
        public Request wholeCorpus(boolean on) { this.wholeCorpus = on; return this; }
        public Request folder(Path dir) { this.folder = dir; return this; }
        public Request files(Collection<Path> paths) { files.clear(); files.addAll(paths); return this; }
        public Request categories(Collection<String> names) { categories.clear(); categories.addAll(names); return this; }
        public Request authors(Collection<String> names) { authors.clear(); authors.addAll(names); return this; }
        public Request layout(Layout l) { this.layout = l; return this; }

        public int seriesCount()
        {
            return (programName != null ? 1 : 0) + files.size() + categories.size() + authors.size()
                    + (folder != null ? 1 : 0) + (wholeCorpus ? 1 : 0);
        }

        public boolean isEmpty() { return seriesCount() == 0; }
    }

    /** One series to build: what it averages and how it is labelled. */
    private static final class Spec
    {
        final String name, detail;
        final Kind kind;
        final List<CategoryProfiler.Program> programs;
        String author, predictedCategory, note;
        Prediction prediction;
        Spec owner;
        Path source;

        Spec(String name, String detail, Kind kind, List<CategoryProfiler.Program> programs)
        {
            if (programs.isEmpty()) throw new IllegalStateException("No programs found for " + name + ".");
            this.name = name;
            this.detail = detail;
            this.kind = kind;
            this.programs = programs;
        }
    }

    /**
     * Analyzes the requested programs and categories, predicts every single program's type
     * from the corpus category profiles, and scales everything against the corpus. An overlay
     * that would need more than OVERLAY_LIMIT series is built side by side instead
     * (wasSwitchedToSideBySide).
     */
    public static RadarChart build(Request request, Path corpusDirectory) throws Exception
    {
        List<CategoryProfiler.Program> corpus = CategoryProfiler.corpusFor(corpusDirectory);
        Path root = corpusDirectory == null ? null : corpusDirectory.toAbsolutePath().normalize();
        Map<Path, CategoryProfiler.Program> byPath = new HashMap<>();
        if (root != null) for (CategoryProfiler.Program p : corpus) byPath.put(root.resolve(p.path).normalize(), p);
        CategoryProfiler.ProfileSet profiles = request.predict && Features.PROFILER && !corpus.isEmpty()
                ? CategoryProfiler.profilesFor(corpusDirectory) : null;
        if (profiles != null && profiles.profiles.isEmpty()) profiles = null;

        List<Spec> specs = new ArrayList<>();
        Spec current = null;
        if (request.programName != null)
        {
            AnalysisMetrics metrics = CategoryProfiler.analyzeSource(request.programSource);
            CategoryProfiler.Program p = new CategoryProfiler.Program(request.programName, metrics);
            current = new Spec(request.programName, "the program in the editor", Kind.PROGRAM, Collections.singletonList(p));
            current.author = authorOf(request.programName, request.programSource);
            current.source = request.programPath;
            CategoryProfiler.Program twin = request.programPath == null ? null
                    : byPath.get(request.programPath.toAbsolutePath().normalize());
            current.prediction = predict(profiles, p, twin);
            specs.add(current);
        }
        addFiles(request.files, root, byPath, profiles, specs);
        // category series use the same labelled programs as the category profiles
        String currentType = current == null || current.prediction == null ? null : current.prediction.type();
        for (String category : request.categories)
        {
            List<CategoryProfiler.Program> programs = inCategory(corpus, category);
            Spec c = new Spec(category, count(programs.size()), Kind.CATEGORY, programs);
            if (category.equals(currentType) && request.showPredicted) c.note = "predicted type";
            specs.add(c);
        }
        // author series average the corpus programs credited to that author
        if (!request.authors.isEmpty())
        {
            Map<String, List<String>> credited = corpusAuthors(corpusDirectory);
            Map<String, CategoryProfiler.Program> byRelative = new HashMap<>();
            for (CategoryProfiler.Program p : corpus) byRelative.put(p.path, p);
            for (String author : request.authors)
            {
                List<CategoryProfiler.Program> programs = new ArrayList<>();
                Set<String> folders = new TreeSet<>();
                for (String path : credited.getOrDefault(author, Collections.emptyList()))
                {
                    CategoryProfiler.Program p = byRelative.get(path);
                    if (p == null) continue;
                    programs.add(p);
                    folders.add(p.category.isEmpty() ? "top level" : p.category);
                }
                specs.add(new Spec("Author: " + author,
                        count(programs.size()) + (folders.isEmpty() ? "" : " in " + String.join(", ", folders)),
                        Kind.AUTHOR, programs));
            }
        }
        if (request.folder != null)
        {
            String folderName = request.folder.getFileName() == null ? request.folder.toString()
                              : request.folder.getFileName().toString();
            List<CategoryProfiler.Program> programs = CategoryProfiler.loadCorpusQuietly(request.folder);
            specs.add(new Spec("Folder: " + folderName, count(programs.size()), Kind.FOLDER, programs));
        }
        // the predicted category's average shape, for every single program with a prediction
        if (request.showPredicted && profiles != null)
        {
            List<Spec> predicted = new ArrayList<>();
            for (Spec single : specs)
            {
                if (single.prediction == null) continue;
                String category = single.prediction.type();
                if (single == current && request.categories.contains(category)) continue;   // already charted
                Spec ps = new Spec(category, count(inCategory(corpus, category).size()), Kind.PREDICTED,
                        inCategory(corpus, category));
                ps.predictedCategory = category;
                ps.note = single == current ? "predicted type" : "predicted type of " + single.name;
                ps.owner = single;
                predicted.add(ps);
            }
            specs.addAll(predicted);
        }
        if (request.wholeCorpus)
            specs.add(new Spec("Whole corpus", count(corpus.size()), Kind.WHOLE_CORPUS, corpus));

        // Reference for the spoke scales: the whole corpus, or (without one) the charted programs.
        List<CategoryProfiler.Program> reference = corpus;
        String scaleDescription = String.format("Each spoke runs from the %dth (centre) to the %dth percentile (rim) "
                + "of that data point across the %d-program corpus.", PERCENTILE_LOW, PERCENTILE_HIGH, corpus.size());
        if (reference.isEmpty())
        {
            reference = new ArrayList<>();
            for (Spec sp : specs) reference.addAll(sp.programs);
            scaleDescription = String.format("No corpus found: each spoke runs from the %dth to the %dth percentile "
                    + "of the %d charted programs.", PERCENTILE_LOW, PERCENTILE_HIGH, reference.size());
        }

        int n = AnalysisDataPoints.ALL.size();
        Axis[] scales = scalesFor(reference);

        List<Series> series = new ArrayList<>();
        Map<Spec, Series> built = new IdentityHashMap<>();
        for (Spec sp : specs)
        {
            Series out = new Series(sp.name, sp.kind, sp.detail, sp.author, sp.prediction, sp.predictedCategory, sp.note,
                                    sp.programs.size(), n);
            out.source = sp.source;
            for (int i = 0; i < n; i++)
            {
                if (scales[i] == null) { out.raw[i] = Double.NaN; out.scaled[i] = Double.NaN; continue; }
                double rawSum = 0, scaledSum = 0;
                int count = 0;
                for (CategoryProfiler.Program p : sp.programs)
                {
                    double v = p.scalars[i];
                    if (Double.isNaN(v)) continue;
                    rawSum += v;
                    scaledSum += scales[i].scale(v);
                    count++;
                }
                out.defined[i] = count;
                out.raw[i] = count == 0 ? Double.NaN : rawSum / count;
                out.scaled[i] = count == 0 ? Double.NaN : scaledSum / count;
            }
            built.put(sp, out);
            series.add(out);
        }
        for (Spec sp : specs) if (sp.owner != null) built.get(sp).owner = built.get(sp.owner);

        // side by side never runs out of styles; an overlay with too many series stays side by side
        RadarChart chart = new RadarChart(scales, series, scaleDescription, Layout.SIDE_BY_SIDE);
        // the normalised view standardises against the corpus, so it needs one (with two or more categories)
        chart.normalisation = reference == corpus ? Normalisation.forCorpus(corpus, scales) : null;
        if (request.layout == Layout.OVERLAY)
        {
            if (chart.overlayCount() <= OVERLAY_LIMIT) chart = chart.withLayout(Layout.OVERLAY);
            else chart.switchedToSideBySide = true;
        }
        return chart;
    }

    /**
     * A single program's predicted type. A program from the corpus (twin: its corpus entry)
     * is scored by profiles built without its listing; any other program by the full profiles.
     */
    private static Prediction predict(CategoryProfiler.ProfileSet profiles, CategoryProfiler.Program target,
                                      CategoryProfiler.Program twin)
    {
        if (profiles == null) return null;
        String heldOut = twin != null && twin.isLabelled() ? twin.listing : null;
        List<CategoryProfiler.CategoryScore> ranking = CategoryProfiler.rankCategories(target, profiles, heldOut);
        if (ranking.isEmpty() || Double.isNaN(ranking.get(0).fit)) return null;
        return new Prediction(ranking, heldOut != null);
    }

    private static String count(int n)
    {
        return n + " program" + (n == 1 ? "" : "s");
    }

    /**
     * One FILE series per program file. Corpus files reuse the corpus analysis; other files
     * are analyzed here. Files with the same name are told apart by their folder.
     */
    private static void addFiles(List<Path> files, Path root, Map<Path, CategoryProfiler.Program> byPath,
                                 CategoryProfiler.ProfileSet profiles, List<Spec> specs)
    {
        if (files.isEmpty()) return;
        Map<String, Integer> nameCount = new HashMap<>();
        for (Path f : files) nameCount.merge(String.valueOf(f.getFileName()), 1, Integer::sum);

        for (Path f : files)
        {
            Path file = f.toAbsolutePath().normalize();
            String name = String.valueOf(file.getFileName());
            boolean inCorpus = root != null && file.startsWith(root);
            Path parent = inCorpus ? root.relativize(file).getParent() : file.getParent();
            String folder = parent == null ? "" : String.valueOf(inCorpus ? parent : parent.getFileName());
            if (nameCount.get(name) > 1 && !folder.isEmpty()) name = folder + "/" + name;
            String detail = inCorpus ? (folder.isEmpty() ? "corpus, top level" : folder) : "outside the corpus";

            CategoryProfiler.Program twin = byPath.get(file);
            CategoryProfiler.Program p = twin;
            if (p == null)
            {
                try
                {
                    p = new CategoryProfiler.Program(name, CategoryProfiler.analyzeFile(file));
                }
                catch (Exception e)
                {
                    throw new IllegalStateException("Could not analyze " + file.getFileName() + ": " + e.getMessage());
                }
            }
            Spec sp = new Spec(name, detail, Kind.FILE, Collections.singletonList(p));
            sp.source = file;
            String text;
            try { text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8); }
            catch (IOException e) { text = ""; }
            sp.author = authorOf(String.valueOf(file.getFileName()), text);
            sp.prediction = predict(profiles, p, twin);
            specs.add(sp);
        }
    }

    // =====================================================================================
    // Authors
    // =====================================================================================

    /** The author(s) AuthorDetector finds credited in a program, joined with " & ", or null. */
    static String authorOf(String fileName, String sourceText)
    {
        try
        {
            List<String> found = AuthorDetector.identifyAuthors(fileName, sourceText);
            return found.isEmpty() ? null : String.join(" & ", found);
        }
        catch (RuntimeException e)
        {
            return null;
        }
    }

    private static final Object AUTHOR_LOCK = new Object();
    private static String cachedAuthorKey;
    private static Map<String, List<String>> cachedAuthors;

    /**
     * Every author credited in the corpus's BASIC programs, in name order, with the corpus
     * paths (relative, as CategoryProfiler.Program.path) of their programs. Reads the files
     * only (no analysis); hex dumps, assembler and byte-identical copies are skipped like
     * in the profiles. Cached until the corpus changes.
     */
    public static Map<String, List<String>> corpusAuthors(Path corpusDirectory) throws IOException
    {
        String key = CategoryProfiler.corpusSignature(corpusDirectory);
        synchronized (AUTHOR_LOCK)
        {
            if (key != null && key.equals(cachedAuthorKey)) return cachedAuthors;
        }
        Map<String, List<String>> out = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (corpusDirectory != null && Files.isDirectory(corpusDirectory))
        {
            List<Path> files;
            try (java.util.stream.Stream<Path> stream = Files.walk(corpusDirectory))
            {
                files = stream.filter(Files::isRegularFile)
                              .filter(p -> !p.getFileName().toString().startsWith("."))
                              .sorted().collect(java.util.stream.Collectors.toList());
            }
            Set<String> seen = new HashSet<>();
            for (Path file : files)
            {
                byte[] bytes = Files.readAllBytes(file);
                if (!seen.add(Arrays.toString(sha256(bytes)))) continue;          // duplicate copy
                if (CategoryProfiler.nonBasicReason(new String(bytes, StandardCharsets.ISO_8859_1)) != null) continue;
                String rel = corpusDirectory.relativize(file).toString();
                try
                {
                    for (String a : AuthorDetector.identifyAuthors(String.valueOf(file.getFileName()),
                                                                    new String(bytes, StandardCharsets.UTF_8)))
                        out.computeIfAbsent(a, k -> new ArrayList<>()).add(rel);
                }
                catch (RuntimeException ignored)
                {
                    // a program the detector cannot read has no credited author
                }
            }
        }
        Map<String, List<String>> result = Collections.unmodifiableMap(out);
        synchronized (AUTHOR_LOCK)
        {
            cachedAuthorKey = key;
            cachedAuthors = result;
        }
        return result;
    }

    private static byte[] sha256(byte[] bytes)
    {
        try { return java.security.MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch (java.security.NoSuchAlgorithmException e) { return bytes; }
    }

    /** The labelled programs of a category, as its profile uses them. */
    private static List<CategoryProfiler.Program> inCategory(List<CategoryProfiler.Program> corpus, String category)
    {
        List<CategoryProfiler.Program> out = new ArrayList<>();
        for (CategoryProfiler.Program p : corpus)
            if (p.isIn(category)) out.add(p);
        return out;
    }

    private static double[] values(List<CategoryProfiler.Program> programs, int dataPoint)
    {
        return programs.stream().mapToDouble(p -> p.scalars[dataPoint]).filter(v -> !Double.isNaN(v)).toArray();
    }

    /** Linear-interpolated percentile of sorted values (0 when empty). */
    /**
     * One spoke scale per scalar data point (null for distributions): centre at the 5th and
     * rim at the 95th percentile of the reference programs, i.e. the value is winsorised at
     * those percentiles and rescaled to 0..1. Shared with CategoryPredictor, so the
     * prediction works on exactly the positions the chart draws.
     */
    static Axis[] scalesFor(List<CategoryProfiler.Program> reference)
    {
        int n = AnalysisDataPoints.ALL.size();
        Axis[] scales = new Axis[n];
        for (int i = 0; i < n; i++)
        {
            AnalysisDataPoints.DataPoint dp = AnalysisDataPoints.ALL.get(i);
            if (dp.isDistribution()) continue;
            double[] values = values(reference, i);
            Arrays.sort(values);
            double low = percentile(values, PERCENTILE_LOW);
            double high = percentile(values, PERCENTILE_HIGH);
            if (high <= low && values.length > 0) high = values[values.length - 1];
            scales[i] = new Axis(i, dp.getGroup(), dp.getName(), low, high);
        }
        return scales;
    }

    static double percentile(double[] sorted, double pct)
    {
        if (sorted.length == 0) return 0.0;
        double pos = (pct / 100.0) * (sorted.length - 1);
        int lo = (int) Math.floor(pos);
        int hi = (int) Math.ceil(pos);
        return sorted[lo] + (sorted[hi] - sorted[lo]) * (pos - lo);
    }

    // =====================================================================================
    // Storage
    // =====================================================================================

    /** The chart's values as CSV: one row per visible spoke, raw and scaled per series. */
    public String toCsv(AnalysisConfig config)
    {
        return toCsv(config, false);
    }

    /**
     * As toCsv(config); with normalised (and a normalised view available) every series also gets
     * its standardised position, in spreads from the corpus mean (Normalisation.z).
     */
    public String toCsv(AnalysisConfig config, boolean normalised)
    {
        boolean z = normalised && normalisation != null;
        StringBuilder csv = new StringBuilder("spoke,analysis_config_flag,data_point,scale_centre,scale_rim");
        for (Series s : series)
        {
            csv.append(',').append(csvEscape(s.label() + " raw"));
            csv.append(',').append(csvEscape(s.label() + " scaled"));
            if (z) csv.append(',').append(csvEscape(s.label() + " spreads from mean"));
            if (!s.isSingleProgram()) csv.append(',').append(csvEscape(s.name + " programs with a value"));
        }
        csv.append('\n');

        int spoke = 1;
        for (Axis a : axes(config))
        {
            csv.append(spoke++).append(',').append(a.group).append(',').append(csvEscape(a.name))
               .append(',').append(number(a.low)).append(',').append(number(a.high));
            for (Series s : series)
            {
                csv.append(',').append(number(s.raw[a.dataPoint]));
                csv.append(',').append(number(s.scaled[a.dataPoint]));
                if (z) csv.append(',').append(number(normalisation.z(a.dataPoint, s.scaled[a.dataPoint])));
                if (!s.isSingleProgram()) csv.append(',').append(s.defined[a.dataPoint]);
            }
            csv.append('\n');
        }
        return csv.toString();
    }

    public void writeCsv(Path file, AnalysisConfig config) throws IOException
    {
        writeCsv(file, config, false);
    }

    public void writeCsv(Path file, AnalysisConfig config, boolean normalised) throws IOException
    {
        Files.writeString(file, toCsv(config, normalised), StandardCharsets.UTF_8);
    }

    private static String number(double d)
    {
        return Double.isNaN(d) ? "" : String.format(Locale.ROOT, "%.6g", d);
    }

    private static String csvEscape(String s)
    {
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }
}
