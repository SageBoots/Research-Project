import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * GameProfiler
 * ------------
 * Builds a "Game" category profile from the data points BasicAnalyzer extracts, and
 * scores any program against it.
 *
 * Every signal in the profile is a value from AnalysisMetrics -- the same numbers the
 * style-analysis report prints -- computed with every AnalysisConfig group enabled. Counts
 * are divided by the analyzer's own token or line totals so long and short listings are
 * comparable; nothing is measured that the analyzer does not already search for.
 *
 * The frequency maps the analyzer produces (command frequencies, comment and string word
 * dictionaries, variable letter preference) are used as whole distributions: each program
 * gets (cosine similarity to the average game map) - (cosine similarity to the average
 * non-game map).
 *
 * Profile:  for every data point, the mean and spread among the labelled games and the
 *           labelled non-games. Its weight is the standardised difference between the two
 *           group means (|Cohen's d|), so a data point that barely separates the groups
 *           contributes almost nothing, whatever its units.
 * Score:    for every data point, where the program's value sits between the non-game
 *           mean (0) and the game mean (1), clamped to [0, 1]; the score is the
 *           weight-averaged position. Programs at or above the threshold (midpoint of the
 *           two groups' average training scores) are predicted Game.
 *
 * Labels:   every file in the corpus "Games" folder is a game (source-repo ground truth).
 *           The non-game set is a curated list of utilities (LABEL_NOT_GAME). Everything
 *           else in the corpus is unlabelled and only scored.
 */
public class GameProfiler
{
    // =====================================================================================
    // Labelled corpus
    // =====================================================================================

    /** Corpus sub-folder whose files are the confirmed games (positive set). */
    public static final String GAMES_FOLDER = "Games";

    /**
     * Non-game comparison set: utilities chosen by title/content (disk tools, checksummers,
     * editors, terminal programs, hardware tools, BASIC extensions). This is a curated
     * judgement, not source-repo ground truth.
     *
     * Deliberately left out: Floppy Lister.txt and SMON Part 4.txt (hex dumps),
     * Autostart with reverse gear_2.txt (6502 assembly) -- none of them is BASIC, so the
     * analyzer's data points say nothing about them -- and Save machine programs to
     * diskette.xt, a byte-identical duplicate of the .txt file.
     */
    public static final Set<String> LABEL_NOT_GAME = Collections.unmodifiableSet(new TreeSet<>(Arrays.asList(
        "Autostart with reverse gear_1.txt", "Black on white_1.txt", "Black on white_2.txt",
        "Character editor.txt", "Checksum C64", "Checksum VC20",
        "Command extension for Simon's Basic_1.txt", "Command extension for Simon's Basic_2.txt",
        "Command extension for Simon's Basic_3.txt", "Command extension for Simon's Basic_4.txt",
        "Command extension for Simon's Basic_5.txt",
        "Competition Screen page Top programs on one screen - X Equation.txt",
        "Copy program for relative files.txt", "Copy with ease- Super Copy.txt",
        "DATA generator.txt", "Disk designer.txt",
        "Electrical engineering drawing with the VC20", "Family Planning for VC20.txt",
        "File protect.txt", "First aid for the C64 - RENEW.txt", "Floppy Disk Master.txt",
        "Floppy disk magic.txt", "Formatted listing.txt",
        "From screen to cassette floppy disk.txt", "Hex-DATA machine.txt",
        "HiRes under control_1.txt", "HiRes under control_2.txt", "Hypra-Load times four_1.txt",
        "Hypra-Load times four_2.txt", "Hypra-Load times four_3.txt", "Image storage.txt",
        "Internal floppy disk.txt", "KEYS.txt", "Keyboard beep.txt",
        "List and deletion protection made easy.txt", "MSE - Cursor control made easy",
        "MSE - Typing made safe and easy.txt", "More about SYS.txt", "New check number 64.txt",
        "News from Hypra Load Hypra-Perfect.txt", "Newsroom prints in German_1.txt",
        "Newsroom prints in German_2.txt", "Print list.txt", "Printing like a painting.txt",
        "Programmed LISTing LISTX-Y_1.txt", "Programmed LISTing LISTX-Y_2.txt",
        "Programmed LISTing LISTX-Y_3.txt", "RAM floppy.txt",
        "Read Error - Theory and Practice.txt", "Restore for subroutines.txt", "SMON Part 3.txt",
        "Save machine programs to diskette.txt", "Software-based gluing.txt",
        "Supersprite editor.txt", "The perfect disk sorter.txt", "The search for synthetic.txt",
        "Tiny forth compiler.txt", "Top Class Terminal Program_1.txt",
        "Top Class Terminal Program_2.txt", "Top Class Terminal Program_3.txt",
        "Track 18 - Organizing the chaos.txt", "Troubleshooting made easy LIST-STOP.txt",
        "Typing made safe and easy.txt", "User port display.txt", "User port keyboard.txt",
        "VIC - The intelligent program.txt", "View BAM.txt", "Worktool.txt", "toolkit_1.txt",
        "toolkit_2.txt"
    )));

    static final String GAME = "GAME";
    static final String NOT_GAME = "NOT_GAME";

    // =====================================================================================
    // Profile features -- the shared analyzer data points (see AnalysisDataPoints)
    // =====================================================================================

    static final List<AnalysisDataPoints.DataPoint> FEATURES = AnalysisDataPoints.ALL;

    static AnalysisConfig fullConfig()
    {
        return AnalysisDataPoints.fullConfig();
    }

    static List<String> uncoveredConfigFlags()
    {
        return AnalysisDataPoints.uncoveredConfigFlags();
    }

    // =====================================================================================
    // Per-program data
    // =====================================================================================

    static final class Program
    {
        final String path;        // relative to the corpus root (or the editor file name)
        final String title;
        final String label;       // GAME, NOT_GAME or "" (unlabelled)
        final AnalysisMetrics metrics;
        final double[] scalars;                 // per FEATURES index; unused for distributions
        final List<Map<String, Double>> shares; // per FEATURES index; null for scalars
        double score, looScore = Double.NaN;
        boolean looPredictedGame;

        Program(String path, String label, AnalysisMetrics metrics)
        {
            this.path = path;
            this.title = Paths.get(path).getFileName().toString().replaceAll("\\.(txt|xt|bas)$", "");
            this.label = label;
            this.metrics = metrics;
            this.scalars = new double[FEATURES.size()];
            this.shares = new ArrayList<>();
            for (int i = 0; i < FEATURES.size(); i++)
            {
                AnalysisDataPoints.DataPoint ft = FEATURES.get(i);
                if (ft.isDistribution())
                {
                    scalars[i] = Double.NaN;
                    shares.add(normalise(ft.frequencies.of(metrics)));
                }
                else
                {
                    scalars[i] = ft.metric.of(metrics);
                    shares.add(null);
                }
            }
        }

        boolean isGame() { return GAME.equals(label); }
    }

    private static Map<String, Double> normalise(Map<?, Integer> counts)
    {
        double total = 0;
        for (Integer v : counts.values()) total += v;
        Map<String, Double> out = new HashMap<>();
        if (total <= 0) return out;
        for (Map.Entry<?, Integer> e : counts.entrySet())
            out.put(String.valueOf(e.getKey()), e.getValue() / total);
        return out;
    }

    /** Lexes a source file into a temporary token stream and runs BasicAnalyzer over it. */
    static AnalysisMetrics analyzeFile(Path source) throws Exception
    {
        Path xml = Files.createTempFile("c64_profile_", ".xml");
        try
        {
            new Lexer().analyze(source.toString(), xml.toString());
            return BasicAnalyzer.analyze(xml.toString(), source.toString(), fullConfig());
        }
        finally
        {
            Files.deleteIfExists(xml);
        }
    }

    static AnalysisMetrics analyzeSource(String sourceText) throws Exception
    {
        Path source = Files.createTempFile("c64_profile_", ".bas");
        try
        {
            Files.writeString(source, sourceText, StandardCharsets.UTF_8);
            return analyzeFile(source);
        }
        finally
        {
            Files.deleteIfExists(source);
        }
    }

    /** Analyzes every regular file under the corpus directory, labelling games and non-games. */
    static List<Program> loadCorpus(Path corpusDirectory) throws IOException
    {
        List<Program> programs = new ArrayList<>();
        if (corpusDirectory == null || !Files.isDirectory(corpusDirectory)) return programs;

        List<Path> files;
        try (Stream<Path> stream = Files.walk(corpusDirectory))
        {
            files = stream.filter(Files::isRegularFile)
                          .filter(p -> !p.getFileName().toString().startsWith("."))
                          .sorted()
                          .collect(Collectors.toList());
        }
        for (Path file : files)
        {
            Path rel = corpusDirectory.relativize(file);
            String label = rel.getNameCount() > 1 && rel.getName(0).toString().equals(GAMES_FOLDER) ? GAME
                         : rel.getNameCount() == 1 && LABEL_NOT_GAME.contains(rel.toString()) ? NOT_GAME
                         : "";
            try
            {
                programs.add(new Program(rel.toString(), label, analyzeFile(file)));
            }
            catch (Exception ignored)
            {
                // unreadable / unparseable file: leave it out of the profile
            }
        }
        return programs;
    }

    // =====================================================================================
    // The profile: per-feature group statistics, distribution centroids, threshold
    // =====================================================================================

    static final class FeatureStats
    {
        int gameN, nonGameN;
        double gameMean, gameSd, nonGameMean, nonGameSd, effectSize, weight;
    }

    public static final class GameProfile
    {
        final int gameCount, nonGameCount;
        final FeatureStats[] stats = new FeatureStats[FEATURES.size()];
        // distribution features: summed share maps and contributing program counts per group
        final List<Map<String, Double>> gameSums = new ArrayList<>(), nonGameSums = new ArrayList<>();
        final int[] gameSumN = new int[FEATURES.size()], nonGameSumN = new int[FEATURES.size()];
        double threshold;
        double gameMeanScore, nonGameMeanScore;

        GameProfile(int gameCount, int nonGameCount)
        {
            this.gameCount = gameCount;
            this.nonGameCount = nonGameCount;
        }

        /**
         * Full feature vector for a program. For a program that is itself part of the
         * training set, its own share map is left out of its group's centroid, so the
         * distribution features are never measured against a centroid that contains them.
         */
        double[] vector(Program p, boolean isTrainingMember)
        {
            double[] v = new double[FEATURES.size()];
            for (int i = 0; i < v.length; i++)
            {
                if (!FEATURES.get(i).isDistribution()) { v[i] = p.scalars[i]; continue; }
                Map<String, Double> x = p.shares.get(i);
                if (x.isEmpty()) { v[i] = Double.NaN; continue; }
                boolean self = isTrainingMember && !p.label.isEmpty();
                Map<String, Double> g = centroid(gameSums.get(i), gameSumN[i], self && p.isGame() ? x : null);
                Map<String, Double> n = centroid(nonGameSums.get(i), nonGameSumN[i], self && !p.isGame() ? x : null);
                v[i] = (g == null || n == null) ? Double.NaN : cosine(x, g) - cosine(x, n);
            }
            return v;
        }

        /** Weighted average position of each value between the non-game (0) and game (1) means. */
        double score(double[] v)
        {
            double num = 0, den = 0;
            for (int i = 0; i < v.length; i++)
            {
                FeatureStats s = stats[i];
                if (Double.isNaN(v[i]) || s.weight <= 0) continue;
                num += s.weight * position(v[i], s);
                den += s.weight;
            }
            return den == 0 ? 0.0 : num / den;
        }

        double totalWeight()
        {
            double t = 0;
            for (FeatureStats s : stats) t += s.weight;
            return t;
        }
    }

    private static double position(double x, FeatureStats s)
    {
        double t = (x - s.nonGameMean) / (s.gameMean - s.nonGameMean);
        return Math.max(0.0, Math.min(1.0, t));
    }

    private static Map<String, Double> centroid(Map<String, Double> sum, int n, Map<String, Double> exclude)
    {
        int count = n - (exclude != null ? 1 : 0);
        if (count <= 0) return null;
        Map<String, Double> c = new HashMap<>();
        for (Map.Entry<String, Double> e : sum.entrySet())
        {
            double val = e.getValue() - (exclude != null ? exclude.getOrDefault(e.getKey(), 0.0) : 0.0);
            if (val > 1e-12) c.put(e.getKey(), val / count);
        }
        return c;
    }

    private static double cosine(Map<String, Double> a, Map<String, Double> b)
    {
        double dot = 0, na = 0, nb = 0;
        for (Map.Entry<String, Double> e : a.entrySet())
        {
            na += e.getValue() * e.getValue();
            Double o = b.get(e.getKey());
            if (o != null) dot += e.getValue() * o;
        }
        for (double v : b.values()) nb += v * v;
        return (na == 0 || nb == 0) ? 0.0 : dot / Math.sqrt(na * nb);
    }

    /** Calibrates a profile from labelled games and non-games. */
    static GameProfile calibrate(List<Program> games, List<Program> nonGames)
    {
        GameProfile prof = new GameProfile(games.size(), nonGames.size());

        for (int i = 0; i < FEATURES.size(); i++)
        {
            Map<String, Double> gs = new HashMap<>(), ns = new HashMap<>();
            if (FEATURES.get(i).isDistribution())
            {
                for (Program p : games) if (!p.shares.get(i).isEmpty()) { add(gs, p.shares.get(i)); prof.gameSumN[i]++; }
                for (Program p : nonGames) if (!p.shares.get(i).isEmpty()) { add(ns, p.shares.get(i)); prof.nonGameSumN[i]++; }
            }
            prof.gameSums.add(gs);
            prof.nonGameSums.add(ns);
        }

        List<double[]> gv = games.stream().map(p -> prof.vector(p, true)).collect(Collectors.toList());
        List<double[]> nv = nonGames.stream().map(p -> prof.vector(p, true)).collect(Collectors.toList());

        for (int i = 0; i < FEATURES.size(); i++)
        {
            FeatureStats s = new FeatureStats();
            double[] g = column(gv, i), n = column(nv, i);
            s.gameN = g.length;
            s.nonGameN = n.length;
            s.gameMean = mean(g);
            s.nonGameMean = mean(n);
            s.gameSd = sd(g, s.gameMean);
            s.nonGameSd = sd(n, s.nonGameMean);
            double pooled = (g.length + n.length > 2)
                    ? Math.sqrt(((g.length - 1) * sq(s.gameSd) + (n.length - 1) * sq(s.nonGameSd)) / (g.length + n.length - 2))
                    : 0.0;
            boolean usable = g.length >= 2 && n.length >= 2 && pooled > 1e-12
                             && Math.abs(s.gameMean - s.nonGameMean) > 1e-12;
            s.effectSize = usable ? (s.gameMean - s.nonGameMean) / pooled : 0.0;
            s.weight = Math.abs(s.effectSize);
            prof.stats[i] = s;
        }

        double gSum = 0, nSum = 0;
        for (double[] v : gv) gSum += prof.score(v);
        for (double[] v : nv) nSum += prof.score(v);
        prof.gameMeanScore = gv.isEmpty() ? 1.0 : gSum / gv.size();
        prof.nonGameMeanScore = nv.isEmpty() ? 0.0 : nSum / nv.size();
        prof.threshold = (prof.gameMeanScore + prof.nonGameMeanScore) / 2.0;
        return prof;
    }

    private static void add(Map<String, Double> sum, Map<String, Double> x)
    {
        for (Map.Entry<String, Double> e : x.entrySet()) sum.merge(e.getKey(), e.getValue(), Double::sum);
    }

    private static double[] column(List<double[]> rows, int i)
    {
        return rows.stream().mapToDouble(r -> r[i]).filter(d -> !Double.isNaN(d)).toArray();
    }

    private static double mean(double[] a)
    {
        return a.length == 0 ? Double.NaN : DoubleStream.of(a).average().orElse(Double.NaN);
    }

    private static double sd(double[] a, double mean)
    {
        if (a.length < 2) return 0.0;
        double ss = 0;
        for (double v : a) ss += sq(v - mean);
        return Math.sqrt(ss / (a.length - 1));
    }

    private static double sq(double x) { return x * x; }

    /** Per-feature pull of a program toward Game (+) or Not a Game (-), as a share of total weight. */
    static List<Evidence> evidence(GameProfile prof, double[] v)
    {
        double den = 0;
        for (int i = 0; i < v.length; i++) if (!Double.isNaN(v[i]) && prof.stats[i].weight > 0) den += prof.stats[i].weight;
        List<Evidence> out = new ArrayList<>();
        if (den == 0) return out;
        for (int i = 0; i < v.length; i++)
        {
            FeatureStats s = prof.stats[i];
            if (Double.isNaN(v[i]) || s.weight <= 0) continue;
            out.add(new Evidence(FEATURES.get(i), v[i], s, s.weight * (position(v[i], s) - 0.5) / den));
        }
        out.sort((a, b) -> Double.compare(Math.abs(b.pull), Math.abs(a.pull)));
        return out;
    }

    static final class Evidence
    {
        final AnalysisDataPoints.DataPoint feature;
        final double value, pull;
        final FeatureStats stats;

        Evidence(AnalysisDataPoints.DataPoint feature, double value, FeatureStats stats, double pull)
        {
            this.feature = feature;
            this.value = value;
            this.stats = stats;
            this.pull = pull;
        }

        String describe()
        {
            String unit = feature.isDistribution() ? " (similarity to games minus similarity to non-games)" : "";
            return String.format("%s [%s] %s: %s%s  (games avg %s, non-games avg %s)",
                    pull >= 0 ? "+" : "-", feature.group, feature.name, fmt(value), unit,
                    fmt(stats.gameMean), fmt(stats.nonGameMean));
        }
    }

    static String fmt(double d)
    {
        if (Double.isNaN(d)) return "n/a";
        if (d == Math.rint(d) && Math.abs(d) < 1e6) return String.valueOf((long) d);
        if (Math.abs(d) >= 100) return String.format("%.1f", d);
        if (Math.abs(d) >= 1) return String.format("%.2f", d);
        return String.format("%.4f", d);
    }

    // =====================================================================================
    // GUI-facing API
    // =====================================================================================

    public static class TypeClassificationResult
    {
        public final String predictedType;   // "Game" or "Not a Game"; null if undetermined
        public final double score;
        public final double threshold;
        public final boolean determined;
        public final List<String> topSignals;
        final int gameCount, nonGameCount;

        TypeClassificationResult(String predictedType, double score, double threshold, boolean determined,
                                 List<String> topSignals, int gameCount, int nonGameCount)
        {
            this.predictedType = predictedType;
            this.score = score;
            this.threshold = threshold;
            this.determined = determined;
            this.topSignals = topSignals;
            this.gameCount = gameCount;
            this.nonGameCount = nonGameCount;
        }

        static TypeClassificationResult undetermined()
        {
            return new TypeClassificationResult(null, 0, 0, false, Collections.emptyList(), 0, 0);
        }

        public String getDisplayMessage()
        {
            if (!determined || predictedType == null)
                return "Program type could not be determined (labelled comparison corpus not available).";
            StringBuilder sb = new StringBuilder();
            sb.append("Predicted type: ").append(predictedType)
              .append(String.format("  (score %.2f, threshold %.2f)", score, threshold)).append("\n\n");
            sb.append(String.format("Compared against the Game profile built from %d games and %d non-game programs, ",
                    gameCount, nonGameCount))
              .append("using only BasicAnalyzer data points (all AnalysisConfig groups).\n");
            if (!topSignals.isEmpty())
            {
                sb.append("\nStrongest evidence (+ towards Game, - towards Not a Game):\n");
                for (String s : topSignals) sb.append("  ").append(s).append("\n");
            }
            return sb.toString();
        }
    }

    private static final Object CACHE_LOCK = new Object();
    private static String cachedKey;
    private static GameProfile cachedProfile;
    private static String cachedCorpusKey;
    private static List<Program> cachedCorpus;

    /**
     * Every program under a corpus directory, analyzed with all AnalysisConfig groups on and
     * labelled (Games folder / curated non-games / unlabelled). Cached until the corpus changes;
     * shared by the Game profile and the radar charts.
     */
    static List<Program> corpusFor(Path corpusDirectory) throws IOException
    {
        String key = corpusSignature(corpusDirectory);
        synchronized (CACHE_LOCK)
        {
            if (key != null && key.equals(cachedCorpusKey)) return cachedCorpus;
        }
        List<Program> corpus = Collections.unmodifiableList(loadCorpus(corpusDirectory));
        synchronized (CACHE_LOCK)
        {
            cachedCorpusKey = key;
            cachedCorpus = corpus;
        }
        return corpus;
    }

    /** The calibrated profile for a corpus directory, rebuilt only when the corpus changes. */
    static GameProfile profileFor(Path corpusDirectory) throws IOException
    {
        String key = corpusSignature(corpusDirectory);
        synchronized (CACHE_LOCK)
        {
            if (key != null && key.equals(cachedKey)) return cachedProfile;
        }
        List<Program> corpus = corpusFor(corpusDirectory);
        List<Program> games = corpus.stream().filter(Program::isGame).collect(Collectors.toList());
        List<Program> nonGames = corpus.stream().filter(p -> NOT_GAME.equals(p.label)).collect(Collectors.toList());
        GameProfile prof = (games.size() < 2 || nonGames.size() < 2) ? null : calibrate(games, nonGames);
        synchronized (CACHE_LOCK)
        {
            cachedKey = key;
            cachedProfile = prof;
        }
        return prof;
    }

    private static String corpusSignature(Path dir) throws IOException
    {
        if (dir == null || !Files.isDirectory(dir)) return null;
        StringBuilder sb = new StringBuilder(dir.toAbsolutePath().normalize().toString());
        try (Stream<Path> stream = Files.walk(dir))
        {
            for (Path p : (Iterable<Path>) stream.filter(Files::isRegularFile)
                    .filter(f -> !f.getFileName().toString().startsWith(".")).sorted()::iterator)
                sb.append('|').append(p).append(':').append(Files.size(p)).append(':').append(Files.getLastModifiedTime(p).toMillis());
        }
        return sb.toString();
    }

    /** Classify a program's source text against the labelled files found under corpusDirectory. */
    public static TypeClassificationResult classifyProgram(String fileName, String sourceText, Path corpusDirectory)
            throws IOException
    {
        if (sourceText == null || sourceText.trim().isEmpty())
            return TypeClassificationResult.undetermined();

        GameProfile prof = profileFor(corpusDirectory);
        if (prof == null)
            return TypeClassificationResult.undetermined();

        AnalysisMetrics metrics;
        try
        {
            metrics = analyzeSource(sourceText);
        }
        catch (Exception e)
        {
            return TypeClassificationResult.undetermined();
        }

        Program target = new Program(fileName == null ? "editor_program.bas" : fileName, "", metrics);
        double[] v = prof.vector(target, false);
        double sc = prof.score(v);

        List<String> top = evidence(prof, v).stream().limit(6).map(Evidence::describe).collect(Collectors.toList());
        return new TypeClassificationResult(sc >= prof.threshold ? "Game" : "Not a Game", sc, prof.threshold, true,
                top, prof.gameCount, prof.nonGameCount);
    }

    /** Resolves Root/BASIC Programs when C64 BASIC compiler is the current working directory. */
    public static TypeClassificationResult classifyProgram(String fileName, String sourceText) throws IOException
    {
        return classifyProgram(fileName, sourceText, defaultCorpusDirectory());
    }

    static Path defaultCorpusDirectory()
    {
        Path compilerDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        return compilerDir.getParent() != null
                ? compilerDir.getParent().resolve("BASIC Programs")
                : compilerDir.resolve("BASIC Programs");
    }

    // =====================================================================================
    // Batch mode: build the profile, evaluate it, and write game_profile.md + CSV
    // =====================================================================================

    public static void main(String[] args) throws Exception
    {
        Path corpusDir = args.length > 0 ? Paths.get(args[0]) : defaultCorpusDirectory();
        Path outDir = args.length > 1 ? Paths.get(args[1]) : Paths.get(".");
        Files.createDirectories(outDir);

        // The Lexer reports every unrecognised character on stderr; keep batch output readable.
        PrintStream stderr = System.err;
        List<Program> all;
        System.setErr(new PrintStream(OutputStream.nullOutputStream()));
        try { all = loadCorpus(corpusDir); }
        finally { System.setErr(stderr); }

        List<Program> games = all.stream().filter(Program::isGame).collect(Collectors.toList());
        List<Program> nonGames = all.stream().filter(p -> NOT_GAME.equals(p.label)).collect(Collectors.toList());
        if (games.size() < 2 || nonGames.size() < 2)
        {
            System.err.println("Need at least two games (in " + GAMES_FOLDER + "/) and two labelled non-games under " + corpusDir);
            return;
        }

        GameProfile prof = calibrate(games, nonGames);
        for (Program p : all) p.score = prof.score(prof.vector(p, true));

        // Leave-one-out: re-calibrate without each labelled program, then score it as unseen.
        List<Program> labelled = new ArrayList<>(games);
        labelled.addAll(nonGames);
        for (Program held : labelled)
        {
            List<Program> g = games.stream().filter(p -> p != held).collect(Collectors.toList());
            List<Program> n = nonGames.stream().filter(p -> p != held).collect(Collectors.toList());
            GameProfile loo = calibrate(g, n);
            double s = loo.score(loo.vector(held, false));
            held.looScore = s;
            held.looPredictedGame = s >= loo.threshold;
        }

        writeProfileReport(prof, all, games, nonGames, corpusDir, outDir);
        writeClassificationCsv(prof, all, outDir);

        long tp = games.stream().filter(p -> p.score >= prof.threshold).count();
        long tn = nonGames.stream().filter(p -> p.score < prof.threshold).count();
        long ltp = games.stream().filter(p -> p.looPredictedGame).count();
        long ltn = nonGames.stream().filter(p -> !p.looPredictedGame).count();
        System.out.println("Games (" + GAMES_FOLDER + "/): " + games.size() + "   labelled non-games: " + nonGames.size()
                + "   unlabelled: " + (all.size() - games.size() - nonGames.size()));
        System.out.printf("Threshold: %.3f%n", prof.threshold);
        System.out.println("Calibration fit    -- games " + tp + "/" + games.size() + ", non-games " + tn + "/" + nonGames.size());
        System.out.println("Leave-one-out      -- games " + ltp + "/" + games.size() + ", non-games " + ltn + "/" + nonGames.size());
        List<String> uncovered = uncoveredConfigFlags();
        if (!uncovered.isEmpty()) System.out.println("WARNING: AnalysisConfig flags with no profile feature: " + uncovered);
        System.out.println("Wrote " + outDir.resolve("game_profile.md") + " and " + outDir.resolve("game_classification.csv"));
    }

    private static final Map<String, String> GROUP_TITLES = new LinkedHashMap<>();
    static
    {
        GROUP_TITLES.put("lineIntervals", "Line number intervals");
        GROUP_TITLES.put("commandClassification", "Command classification");
        GROUP_TITLES.put("controlFlowMetrics", "Code structure and control flow (parsed)");
        GROUP_TITLES.put("arithmeticOperators", "Arithmetic operators");
        GROUP_TITLES.put("numericConstants", "Numeric constants");
        GROUP_TITLES.put("errorsAndComments", "Errors and comments");
        GROUP_TITLES.put("layoutAndSpacing", "Layout and spacing");
        GROUP_TITLES.put("variableMetrics", "Variable metrics");
        GROUP_TITLES.put("stringLiterals", "String literals");
        GROUP_TITLES.put("petsciiGraphics", "PETSCII graphics");
        GROUP_TITLES.put("documentation", "Documentation");
        GROUP_TITLES.put("ioDeviceTracking", "I/O device tracking");
        GROUP_TITLES.put("codeDensity", "Code density");
        GROUP_TITLES.put("dataPayloadVolume", "DATA payload volume");
        GROUP_TITLES.put("subroutineMapping", "Subroutine mapping");
        GROUP_TITLES.put("memoryManipulation", "Memory manipulation");
    }

    private static String groupTitle(String group)
    {
        return GROUP_TITLES.getOrDefault(group, "Extended check");
    }

    private static void writeProfileReport(GameProfile prof, List<Program> all, List<Program> games,
                                           List<Program> nonGames, Path corpusDir, Path outDir) throws IOException
    {
        double totalWeight = prof.totalWeight();
        long tp = games.stream().filter(p -> p.score >= prof.threshold).count();
        long tn = nonGames.stream().filter(p -> p.score < prof.threshold).count();
        long ltp = games.stream().filter(p -> p.looPredictedGame).count();
        long ltn = nonGames.stream().filter(p -> !p.looPredictedGame).count();
        long scalarCount = FEATURES.stream().filter(ft -> !ft.isDistribution()).count();
        long distCount = FEATURES.size() - scalarCount;

        StringBuilder md = new StringBuilder();
        md.append("# Game category profile\n\n");
        md.append("Generated by `GameProfiler` (run `java GameProfiler [corpusDir] [outDir]`). Every data point below is a value ");
        md.append("`BasicAnalyzer` extracts with all `AnalysisConfig` groups enabled -- the same numbers the Analysis tab reports. ");
        md.append("Nothing is measured that the analyzer does not already search for.\n\n");

        md.append("## How the profile works\n\n");
        md.append(String.format("- **Data points:** %d scalar values plus %d frequency maps, covering all %d `AnalysisConfig` flags. ",
                scalarCount, distCount, FEATURES.stream().map(ft -> ft.group).distinct().count()));
        md.append("Counts are divided by the analyzer's own token total or line count so long and short listings are comparable. ");
        md.append("Each frequency map (command frequencies, comment and string word dictionaries, variable letter preference) ");
        md.append("is compared as a whole: similarity to the average game map minus similarity to the average non-game map.\n");
        md.append("- **Weights:** each data point is weighted by |Cohen's d|, the gap between the game mean and the non-game mean ");
        md.append("in units of their pooled standard deviation. Data points that do not separate the groups get (almost) no weight.\n");
        md.append("- **Score:** for each data point, where the program's value falls between the non-game mean (0) and the game ");
        md.append("mean (1), clamped to [0, 1]; the score is the weighted average of those positions.\n");
        md.append(String.format("- **Threshold:** %.3f, the midpoint between the average training score of the games (%.3f) and of ",
                prof.threshold, prof.gameMeanScore));
        md.append(String.format("the non-games (%.3f). Programs scoring at or above it are predicted Game.\n\n", prof.nonGameMeanScore));

        md.append("## Labelled programs\n\n");
        md.append(String.format("- **Games (%d):** every file in `%s/%s/` -- source-repo ground truth: ", games.size(),
                corpusDir.getFileName(), GAMES_FOLDER));
        md.append(games.stream().map(p -> p.title).collect(Collectors.joining(", "))).append(".\n");
        md.append(String.format("- **Non-games (%d):** a curated list of utilities (disk tools, checksummers, editors, terminal ", nonGames.size()));
        md.append("programs, hardware tools, BASIC extensions) chosen by title and content, not source-repo ground truth. ");
        md.append("See `GameProfiler.LABEL_NOT_GAME`.\n");
        md.append("- **Left out of the non-game set:** `Floppy Lister.txt` and `SMON Part 4.txt` (hex dumps) and ");
        md.append("`Autostart with reverse gear_2.txt` (6502 assembly), because they are not BASIC; `Save machine programs to ");
        md.append("diskette.xt`, a byte-identical duplicate of the `.txt` file.\n\n");

        md.append("## How well it separates games from non-games\n\n");
        md.append("| Evaluation | Games predicted Game | Non-games predicted Not a Game |\n|---|---:|---:|\n");
        md.append(String.format("| Calibration fit (scored by the profile they helped build) | %d/%d | %d/%d |\n",
                tp, games.size(), tn, nonGames.size()));
        md.append(String.format("| Leave-one-out (each program scored by a profile built without it) | %d/%d | %d/%d |\n\n",
                ltp, games.size(), ltn, nonGames.size()));
        md.append("Leave-one-out is the honest estimate of how the profile will do on a program it has not seen.\n\n");

        // --- most discriminating data points
        List<Integer> order = IntStream.range(0, FEATURES.size()).boxed()
                .sorted((a, b) -> Double.compare(prof.stats[b].weight, prof.stats[a].weight))
                .collect(Collectors.toList());
        md.append("## Most discriminating data points\n\n");
        md.append("| AnalysisConfig flag | Data point | Games mean | Non-games mean | Effect size d | Weight share |\n");
        md.append("|---|---|---:|---:|---:|---:|\n");
        for (int k = 0; k < Math.min(12, order.size()); k++)
        {
            int i = order.get(k);
            FeatureStats s = prof.stats[i];
            if (s.weight <= 0) break;
            md.append(featureRow(FEATURES.get(i), s, totalWeight));
        }
        md.append("\nPositive d means the data point is higher in games; negative d means it is higher in non-games.\n\n");

        // --- the whole profile, grouped by AnalysisConfig flag
        md.append("## Full profile by AnalysisConfig group\n\n");
        md.append("`n` is how many programs in each group have a defined value (averages over zero loops, strings, etc. are ");
        md.append("undefined rather than zero).\n\n");
        md.append("| AnalysisConfig flag | Data point | Games mean (sd, n) | Non-games mean (sd, n) | Effect size d | Weight share |\n");
        md.append("|---|---|---:|---:|---:|---:|\n");
        for (int i = 0; i < FEATURES.size(); i++)
        {
            AnalysisDataPoints.DataPoint ft = FEATURES.get(i);
            FeatureStats s = prof.stats[i];
            md.append(String.format("| `%s` | %s%s | %s (%s, %d) | %s (%s, %d) | %s | %s |\n",
                    ft.group, ft.name, ft.isDistribution() ? " *(similarity)*" : "",
                    fmt(s.gameMean), fmt(s.gameSd), s.gameN, fmt(s.nonGameMean), fmt(s.nonGameSd), s.nonGameN,
                    s.weight > 0 ? String.format("%+.2f", s.effectSize) : "0",
                    s.weight > 0 ? String.format("%.1f%%", 100 * s.weight / totalWeight) : "--"));
        }
        List<String> silent = new ArrayList<>();
        for (int i = 0; i < FEATURES.size(); i++)
            if (prof.stats[i].weight <= 0 && prof.stats[i].gameSd == 0 && prof.stats[i].nonGameSd == 0
                    && prof.stats[i].gameMean == prof.stats[i].nonGameMean)
                silent.add("`" + FEATURES.get(i).group + "` " + FEATURES.get(i).name);
        if (!silent.isEmpty())
        {
            md.append("\n**No signal in this corpus** (the same value for every labelled program, so weight 0): ");
            md.append(String.join("; ", silent)).append(".\n");
        }
        md.append("\n");

        // --- scores
        md.append("## Labelled games\n\n");
        appendLabelledTable(md, games, prof);
        md.append("## Labelled non-games\n\n");
        appendLabelledTable(md, nonGames, prof);

        List<Program> unlabelled = all.stream().filter(p -> p.label.isEmpty())
                .sorted((a, b) -> Double.compare(b.score, a.score)).collect(Collectors.toList());
        md.append("## Unlabelled corpus programs\n\n");
        md.append("Not used to build the profile; scored to show the profile applied to arbitrary programs.\n\n");
        md.append("| Program | Score | Predicted |\n|---|---:|---|\n");
        for (Program p : unlabelled)
            md.append(String.format("| %s | %.3f | %s |\n", p.path, p.score, p.score >= prof.threshold ? "Game" : "Not a Game"));
        md.append("\n");

        // --- data-driven error analysis
        List<Program> missed = new ArrayList<>();
        for (Program p : games) if (!p.looPredictedGame) missed.add(p);
        for (Program p : nonGames) if (p.looPredictedGame) missed.add(p);
        md.append("## Leave-one-out misclassifications\n\n");
        if (missed.isEmpty())
        {
            md.append("None.\n");
        }
        else
        {
            md.append("The data points that pulled each misclassified program furthest in the wrong direction ");
            md.append("(measured against the full profile).\n\n");
            for (Program p : missed)
            {
                boolean wantGame = p.isGame();
                md.append(String.format("- **%s** (%s, leave-one-out score %.3f):", p.title,
                        wantGame ? "game predicted Not a Game" : "non-game predicted Game", p.looScore));
                List<Evidence> ev = evidence(prof, prof.vector(p, true)).stream()
                        .filter(e -> wantGame ? e.pull < 0 : e.pull > 0).limit(3).collect(Collectors.toList());
                for (Evidence e : ev)
                    md.append(String.format(" %s = %s (games %s, non-games %s);", e.feature.name, fmt(e.value),
                            fmt(e.stats.gameMean), fmt(e.stats.nonGameMean)));
                md.setLength(md.length() - (ev.isEmpty() ? 0 : 1));
                md.append("\n");
            }
        }
        md.append("\n");

        Files.writeString(outDir.resolve("game_profile.md"), md.toString());
    }

    private static String featureRow(AnalysisDataPoints.DataPoint ft, FeatureStats s, double totalWeight)
    {
        return String.format("| `%s` | %s%s | %s | %s | %+.2f | %.1f%% |\n", ft.group, ft.name,
                ft.isDistribution() ? " *(similarity)*" : "", fmt(s.gameMean), fmt(s.nonGameMean),
                s.effectSize, 100 * s.weight / totalWeight);
    }

    private static void appendLabelledTable(StringBuilder md, List<Program> programs, GameProfile prof)
    {
        md.append("| Program | Score | Leave-one-out score | Leave-one-out prediction |\n|---|---:|---:|---|\n");
        programs.stream().sorted((a, b) -> Double.compare(b.score, a.score)).forEach(p ->
                md.append(String.format("| %s | %.3f | %.3f | %s |\n", p.title, p.score, p.looScore,
                        p.looPredictedGame ? "Game" : "Not a Game")));
        md.append("\n");
    }

    private static void writeClassificationCsv(GameProfile prof, List<Program> all, Path outDir) throws IOException
    {
        StringBuilder csv = new StringBuilder("file,label,score,predicted,loo_score,loo_predicted\n");
        for (Program p : all)
        {
            boolean labelled = !p.label.isEmpty();
            csv.append(csvEsc(p.path)).append(',')
               .append(labelled ? p.label : "unlabelled").append(',')
               .append(String.format("%.4f", p.score)).append(',')
               .append(p.score >= prof.threshold ? GAME : NOT_GAME).append(',')
               .append(labelled ? String.format("%.4f", p.looScore) : "").append(',')
               .append(labelled ? (p.looPredictedGame ? GAME : NOT_GAME) : "").append('\n');
        }
        Files.writeString(outDir.resolve("game_classification.csv"), csv.toString());
    }

    private static String csvEsc(String s)
    {
        if (s.contains(",") || s.contains("\"")) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }
}
