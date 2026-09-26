import java.awt.Color;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * RadarChart
 * ----------
 * The data behind a radar chart: one spoke per scalar analyzer data point (the same data
 * points BasicAnalyzer reports and GameProfiler profiles, see AnalysisDataPoints) and one
 * series per program or category of programs.
 *
 * Which spokes are shown follows the AnalysisConfig: a data point appears only while its
 * AnalysisConfig flag is ticked. Every data point is computed with all groups on, so ticking
 * or unticking a group only changes the view, and per-line/per-token rates stay correct.
 *
 * Scale: each spoke runs from the 5th percentile (centre) to the 95th percentile (rim) of
 * that data point across the reference corpus (the whole BASIC Programs corpus), so charts
 * made at different times share one scale. A program series plots its own value; a category
 * series plots the average position of its programs on each spoke, like a profile.
 */
public class RadarChart
{
    public enum Kind { PROGRAM, GAMES, NON_GAMES, WHOLE_CORPUS, FOLDER }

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

    /** One program, or the average of a category of programs. */
    public static final class Series
    {
        final String name;
        final Kind kind;
        final int programCount;
        final double[] raw;      // per data point: the value, or the category mean (NaN = n/a)
        final double[] scaled;   // per data point: spoke position, or the category's mean position
        final int[] defined;     // per data point: programs with a value

        Series(String name, Kind kind, int programCount, int size)
        {
            this.name = name;
            this.kind = kind;
            this.programCount = programCount;
            this.raw = new double[size];
            this.scaled = new double[size];
            this.defined = new int[size];
        }

        public String getName() { return name; }
        public Kind getKind() { return kind; }
        public int getProgramCount() { return programCount; }

        /** Legend label, e.g. "Games (14 programs)". */
        public String label()
        {
            return kind == Kind.PROGRAM ? name : name + " (" + programCount + " program" + (programCount == 1 ? "" : "s") + ")";
        }
    }

    /**
     * Series colour and line style follow the entity, never its position in the chart:
     * a validated 5-hue subset of the categorical palette (passes all-pairs CVD and
     * normal-vision separation for overlapping shapes), with a dash pattern and marker
     * shape per series as secondary encoding.
     */
    static Color colorFor(Kind kind)
    {
        switch (kind)
        {
            case PROGRAM:      return new Color(0x2a78d6); // blue
            case GAMES:        return new Color(0x1baf7a); // aqua
            case NON_GAMES:    return new Color(0x4a3aa7); // violet
            case WHOLE_CORPUS: return new Color(0x008300); // green
            default:           return new Color(0xeda100); // yellow (folder)
        }
    }

    static final int PERCENTILE_LOW = 5;
    static final int PERCENTILE_HIGH = 95;

    private final Axis[] scales;          // per data point; null for distribution data points
    private final List<Series> series;
    private final String scaleDescription;

    private RadarChart(Axis[] scales, List<Series> series, String scaleDescription)
    {
        this.scales = scales;
        this.series = Collections.unmodifiableList(series);
        this.scaleDescription = scaleDescription;
    }

    public List<Series> getSeries() { return series; }
    public String getScaleDescription() { return scaleDescription; }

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
        StringBuilder sb = new StringBuilder("Radar chart: ");
        for (int i = 0; i < series.size(); i++)
        {
            if (i > 0) sb.append(i == series.size() - 1 ? " vs " : ", ");
            sb.append(series.get(i).name);
        }
        return sb.toString();
    }

    // =====================================================================================
    // Building a chart
    // =====================================================================================

    /** What to put on a chart. */
    public static final class Request
    {
        String programName;         // null = no program series
        String programSource;
        boolean games, nonGames, wholeCorpus;
        Path folder;                // null = no folder category

        public Request program(String name, String source) { this.programName = name; this.programSource = source; return this; }
        public Request games(boolean on) { this.games = on; return this; }
        public Request nonGames(boolean on) { this.nonGames = on; return this; }
        public Request wholeCorpus(boolean on) { this.wholeCorpus = on; return this; }
        public Request folder(Path dir) { this.folder = dir; return this; }

        public boolean isEmpty()
        {
            return programName == null && !games && !nonGames && !wholeCorpus && folder == null;
        }
    }

    /** Analyzes the requested program/categories and scales them against the corpus. */
    public static RadarChart build(Request request, Path corpusDirectory) throws Exception
    {
        List<GameProfiler.Program> corpus = GameProfiler.corpusFor(corpusDirectory);

        List<String> names = new ArrayList<>();
        List<Kind> kinds = new ArrayList<>();
        List<List<GameProfiler.Program>> members = new ArrayList<>();

        if (request.programName != null)
        {
            AnalysisMetrics metrics = GameProfiler.analyzeSource(request.programSource);
            names.add(request.programName);
            kinds.add(Kind.PROGRAM);
            members.add(Collections.singletonList(new GameProfiler.Program(request.programName, "", metrics)));
        }
        if (request.games)
            addCategory(names, kinds, members, "Games", Kind.GAMES, filter(corpus, GameProfiler.GAME));
        if (request.nonGames)
            addCategory(names, kinds, members, "Non-games", Kind.NON_GAMES, filter(corpus, GameProfiler.NOT_GAME));
        if (request.wholeCorpus)
            addCategory(names, kinds, members, "Whole corpus", Kind.WHOLE_CORPUS, corpus);
        if (request.folder != null)
        {
            String folderName = request.folder.getFileName() == null ? request.folder.toString()
                              : request.folder.getFileName().toString();
            addCategory(names, kinds, members, "Folder: " + folderName, Kind.FOLDER,
                        GameProfiler.loadCorpus(request.folder));
        }

        // Reference for the spoke scales: the whole corpus, or (without one) the charted programs.
        List<GameProfiler.Program> reference = corpus;
        String scaleDescription = String.format("Each spoke runs from the %dth (centre) to the %dth percentile (rim) "
                + "of that data point across the %d-program corpus.", PERCENTILE_LOW, PERCENTILE_HIGH, corpus.size());
        if (reference.isEmpty())
        {
            reference = new ArrayList<>();
            for (List<GameProfiler.Program> m : members) reference.addAll(m);
            scaleDescription = String.format("No corpus found: each spoke runs from the %dth to the %dth percentile "
                    + "of the %d charted programs.", PERCENTILE_LOW, PERCENTILE_HIGH, reference.size());
        }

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

        List<Series> series = new ArrayList<>();
        for (int s = 0; s < names.size(); s++)
        {
            List<GameProfiler.Program> programs = members.get(s);
            Series out = new Series(names.get(s), kinds.get(s), programs.size(), n);
            for (int i = 0; i < n; i++)
            {
                if (scales[i] == null) { out.raw[i] = Double.NaN; out.scaled[i] = Double.NaN; continue; }
                double rawSum = 0, scaledSum = 0;
                int count = 0;
                for (GameProfiler.Program p : programs)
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
            series.add(out);
        }
        return new RadarChart(scales, series, scaleDescription);
    }

    private static void addCategory(List<String> names, List<Kind> kinds, List<List<GameProfiler.Program>> members,
                                    String name, Kind kind, List<GameProfiler.Program> programs)
    {
        if (programs.isEmpty()) throw new IllegalStateException("No programs found for " + name + ".");
        names.add(name);
        kinds.add(kind);
        members.add(programs);
    }

    private static List<GameProfiler.Program> filter(List<GameProfiler.Program> corpus, String label)
    {
        List<GameProfiler.Program> out = new ArrayList<>();
        for (GameProfiler.Program p : corpus) if (label.equals(p.label)) out.add(p);
        return out;
    }

    private static double[] values(List<GameProfiler.Program> programs, int dataPoint)
    {
        return programs.stream().mapToDouble(p -> p.scalars[dataPoint]).filter(v -> !Double.isNaN(v)).toArray();
    }

    /** Linear-interpolated percentile of sorted values (0 when empty). */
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
        StringBuilder csv = new StringBuilder("spoke,analysis_config_flag,data_point,scale_centre,scale_rim");
        for (Series s : series)
        {
            csv.append(',').append(csvEscape(s.label() + " raw"));
            csv.append(',').append(csvEscape(s.label() + " scaled"));
            if (s.kind != Kind.PROGRAM) csv.append(',').append(csvEscape(s.name + " programs with a value"));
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
                if (s.kind != Kind.PROGRAM) csv.append(',').append(s.defined[a.dataPoint]);
            }
            csv.append('\n');
        }
        return csv.toString();
    }

    public void writeCsv(Path file, AnalysisConfig config) throws IOException
    {
        Files.writeString(file, toCsv(config), StandardCharsets.UTF_8);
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
