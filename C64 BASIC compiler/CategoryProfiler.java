import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.*;

/**
 * CategoryProfiler
 * ----------------
 * Builds one profile per program category from the data points BasicAnalyzer extracts,
 * and scores any program against every category.
 *
 * Categories are the corpus folders (BASIC Programs/Games, Application, Floppy, Graphic,
 * Hardware, Music, Printer, Programming, Utility -- sorted after the 64'er magazine's own
 * listing categories). A category is profiled once it has at least MIN_LISTINGS labelled
 * listings, so a new folder becomes a new category without code changes.
 *
 * Every signal is a value from AnalysisMetrics -- the same numbers the style-analysis report
 * prints -- computed with every AnalysisConfig group enabled (AnalysisDataPoints). Counts
 * are divided by the analyzer's own token or line totals so long and short listings are
 * comparable. The frequency maps (command frequencies, comment and string word
 * dictionaries, variable letter preference) are used as whole distributions: similarity to
 * the category's average map minus similarity to the other categories' average map.
 *
 * Profile (one per category, "this category" vs "every other category"):
 *   for every data point, the mean and spread among the category's programs and among all
 *   other labelled programs. Its weight is the standardised difference between the two
 *   means (|Cohen's d|), so a data point that barely separates them contributes almost
 *   nothing, whatever its units.
 * Score: for every data point, where the program's value sits between the other-categories
 *   mean (0) and the category mean (1), clamped to [0, 1]; the score is the weight-averaged
 *   position. The threshold is the midpoint of the two groups' average training scores.
 * Fit:   the score rescaled so 0 = the other categories' average training score and 1 = the
 *   category members' average training score. Fits are comparable across categories:
 *   fit >= 0.5 (the threshold) is a match, and the best-matching category is the one with
 *   the highest fit.
 *
 * Labels: every BASIC file in a category folder is a member of that category. Top-level
 *   files and NON_CATEGORY_FOLDERS (test fixtures) are unlabelled and only scored. Files
 *   that are not BASIC (hex dumps, 6502 assembler source) and byte-identical duplicates are
 *   detected automatically and never labelled.
 *
 * Evaluation holds out whole listings: all files of one listing (Sound Master_1..3,
 * "Chess for the C64 - main program" / "- machine routines", PAC-BOY / PAC-BOY_data) are
 * left out together, so no program is scored by a profile built from its own parts.
 *
 * Games is an ordinary category like the others: no category has a yes/no verdict of its
 * own. A program's predicted type is the category it fits best (rankCategories). For a
 * program from the corpus the ranking uses profiles built without its listing, so it is
 * never predicted by a profile built from itself.
 */
public class CategoryProfiler
{
    // =====================================================================================
    // Corpus layout and labels
    // =====================================================================================

    /**
     * Corpus sub-folders that hold test fixtures rather than magazine programs. Their files
     * are never labelled; every other sub-folder is a category (see categoryOf).
     */
    public static final Set<String> NON_CATEGORY_FOLDERS =
            Collections.unmodifiableSet(new TreeSet<>(Arrays.asList("Parser tests")));

    /** A category needs at least this many labelled listings (separate programs) to be profiled. */
    static final int MIN_LISTINGS = 2;

    /** Fit at which a program counts as matching a category (the profile's threshold). */
    public static final double MATCH_FIT = 0.5;

    static final List<AnalysisDataPoints.DataPoint> FEATURES = AnalysisDataPoints.ALL;

    /**
     * The category a corpus file belongs to: the top-level folder it sits in, or "" for
     * files at the corpus root and in NON_CATEGORY_FOLDERS.
     */
    static String categoryOf(Path relativePath)
    {
        if (relativePath == null || relativePath.getNameCount() < 2) return "";
        String folder = relativePath.getName(0).toString();
        return NON_CATEGORY_FOLDERS.contains(folder) ? "" : folder;
    }

    /**
     * The listing (magazine program) a file belongs to, for holding out all its parts at once:
     * the title without a part suffix ("_2", "_data") or a " - part" subtitle, within its
     * category. "Sound Master_3" -> Music/sound master; "Chess for the C64 - machine
     * routines" -> Games/chess for the c64.
     */
    static String listingOf(String category, String title)
    {
        String t = title.replaceAll("(?i)[ _](\\d+|data)$", "");
        int dash = t.indexOf(" - ");
        if (dash > 0) t = t.substring(0, dash);
        return (category.isEmpty() ? "" : category + "/") + t.trim().toLowerCase(Locale.ROOT);
    }

    /** A hex-dump line as printed by the 64'er checksummer: "C000 : 20 FD AE 20 ...". */
    private static final Pattern HEX_DUMP_LINE =
            Pattern.compile("^\\s*[0-9A-Fa-f]{4}\\s*:\\s*(?:[0-9A-Fa-f]{2}\\s+){4,}");

    /** A 6502 assembler statement once the line number (and any leading ':') is removed. */
    private static final Pattern ASSEMBLER_LINE = Pattern.compile(
            "(?i)^(?:(?:[a-z_]\\w*\\s+)?(?:ADC|AND|ASL|BCC|BCS|BEQ|BIT|BMI|BNE|BPL|BRK|BVC|BVS|CLC|CLD|CLI|CLV"
          + "|CMP|CPX|CPY|DEC|DEX|DEY|EOR|INC|INX|INY|JMP|JSR|LDA|LDX|LDY|LSR|NOP|ORA|PHA|PHP|PLA|PLP|ROL|ROR"
          + "|RTI|RTS|SBC|SEC|SED|SEI|STA|STX|STY|TAX|TAY|TSX|TXA|TXS|TYA)(?:\\s+[#$(<>\"\\w]|\\s*;|\\s*$)"
          + "|;|\\*\\s*=|\\.opt\\b|[a-z_]\\w*\\s*=\\s*\\$)");

    /**
     * Why a listing is not BASIC, or null when it is. Half or more hex-dump lines make a
     * hex dump; 30% or more assembler statements make assembler source. Such files are
     * scored but never labelled: the analyzer's data points say nothing about them.
     */
    static String nonBasicReason(String sourceText)
    {
        int lines = 0, hex = 0, asm = 0;
        for (String raw : sourceText.split("\\R"))
        {
            if (raw.trim().isEmpty()) continue;
            if (HEX_DUMP_LINE.matcher(raw).find()) { lines++; hex++; continue; }
            String body = raw.replaceFirst("^\\s*\\d+\\s*:?\\s*", "").trim();
            if (body.isEmpty() || body.equals(":")) continue;   // separator lines say nothing
            lines++;
            if (ASSEMBLER_LINE.matcher(body).find()) asm++;
        }
        if (lines == 0) return null;
        if (hex * 2 >= lines) return "hex dump, not BASIC";
        if (asm * 10 >= lines * 3) return "6502 assembler source, not BASIC";
        return null;
    }

    static AnalysisConfig fullConfig()
    {
        return AnalysisDataPoints.fullConfig();
    }

    static List<String> uncoveredConfigFlags()
    {
        return AnalysisDataPoints.uncoveredConfigFlags();
    }

    /** The category folder names directly under a corpus directory (no analysis), in name order. */
    public static List<String> categoryFolders(Path corpusDirectory)
    {
        List<String> out = new ArrayList<>();
        if (corpusDirectory == null || !Files.isDirectory(corpusDirectory)) return out;
        try (Stream<Path> stream = Files.list(corpusDirectory))
        {
            stream.filter(Files::isDirectory).map(p -> p.getFileName().toString())
                  .filter(n -> !n.startsWith(".") && !NON_CATEGORY_FOLDERS.contains(n))
                  .sorted().forEach(out::add);
        }
        catch (IOException ignored)
        {
            // unreadable corpus: no categories
        }
        return out;
    }

    /** Resolves Root/BASIC Programs when C64 BASIC compiler is the current working directory. */
    public static Path defaultCorpusDirectory()
    {
        Path compilerDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        return compilerDir.getParent() != null
                ? compilerDir.getParent().resolve("BASIC Programs")
                : compilerDir.resolve("BASIC Programs");
    }

    // =====================================================================================
    // Per-program data
    // =====================================================================================

    static final class Program
    {
        final String path;           // relative to the corpus root (or the editor file name)
        final String title;
        final String category;       // corpus category folder, "" when none
        final String excludedReason; // why a file in a category folder is not labelled, or null
        final String listing;        // files of one magazine listing share this key
        final AnalysisMetrics metrics;
        final double[] scalars;                 // per FEATURES index; NaN for distributions
        final List<Map<String, Double>> shares; // per FEATURES index; null for scalars

        Program(String path, AnalysisMetrics metrics)
        {
            this(path, "", null, metrics);
        }

        Program(String path, String category, String excludedReason, AnalysisMetrics metrics)
        {
            this.path = path;
            this.title = Paths.get(path).getFileName().toString().replaceAll("\\.(txt|xt|bas)$", "");
            this.category = category;
            this.excludedReason = excludedReason;
            this.listing = listingOf(category, title);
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

        /** A BASIC program in a category folder: used to build and evaluate the profiles. */
        boolean isLabelled() { return !category.isEmpty() && excludedReason == null; }

        boolean isIn(String cat) { return isLabelled() && category.equals(cat); }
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

    /**
     * Analyzes every regular file under the corpus directory. Files in a category folder are
     * labelled with it, except listings that are not BASIC (nonBasicReason) and byte-identical
     * copies of an earlier file, which stay unlabelled like the top-level and test files.
     */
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
        Map<String, String> firstWithContent = new HashMap<>();
        for (Path file : files)
        {
            Path rel = corpusDirectory.relativize(file);
            String category = categoryOf(rel);
            try
            {
                byte[] bytes = Files.readAllBytes(file);
                String excluded = nonBasicReason(new String(bytes, StandardCharsets.ISO_8859_1));
                String first = firstWithContent.putIfAbsent(Arrays.toString(
                        java.security.MessageDigest.getInstance("SHA-256").digest(bytes)), rel.toString());
                if (excluded == null && first != null) excluded = "byte-identical duplicate of " + first;
                programs.add(new Program(rel.toString(), category, category.isEmpty() ? null : excluded,
                        analyzeFile(file)));
            }
            catch (Exception ignored)
            {
                // unreadable / unparseable file: leave it out of the profiles
            }
        }
        return programs;
    }

    /** Runs loadCorpus with the Lexer's per-character stderr diagnostics silenced. */
    static List<Program> loadCorpusQuietly(Path corpusDirectory) throws IOException
    {
        PrintStream stderr = System.err;
        System.setErr(new PrintStream(OutputStream.nullOutputStream()));
        try { return loadCorpus(corpusDirectory); }
        finally { System.setErr(stderr); }
    }

    // =====================================================================================
    // A profile: one category against every other labelled program
    // =====================================================================================

    static final class FeatureStats
    {
        int inN, outN;
        double inMean, inSd, outMean, outSd, effectSize, weight;
    }

    public static final class Profile
    {
        final String category;
        final int inCount, outCount;
        final FeatureStats[] stats = new FeatureStats[FEATURES.size()];
        // distribution features: summed share maps and contributing program counts per group
        final List<Map<String, Double>> inSums = new ArrayList<>(), outSums = new ArrayList<>();
        final int[] inSumN = new int[FEATURES.size()], outSumN = new int[FEATURES.size()];
        double threshold;
        double inMeanScore, outMeanScore;

        Profile(String category, int inCount, int outCount)
        {
            this.category = category;
            this.inCount = inCount;
            this.outCount = outCount;
        }

        public String getCategory() { return category; }

        /**
         * Full feature vector for a program. For a program the profile was built from
         * (trainingMember), its own share map is left out of its group's centroid, so the
         * distribution features are never measured against a centroid that contains them.
         */
        double[] vector(Program p, boolean trainingMember)
        {
            double[] v = new double[FEATURES.size()];
            boolean member = trainingMember && p.isIn(category);
            boolean other = trainingMember && p.isLabelled() && !p.category.equals(category);
            for (int i = 0; i < v.length; i++)
            {
                if (!FEATURES.get(i).isDistribution()) { v[i] = p.scalars[i]; continue; }
                Map<String, Double> x = p.shares.get(i);
                if (x.isEmpty()) { v[i] = Double.NaN; continue; }
                Map<String, Double> in = centroid(inSums.get(i), inSumN[i], member ? x : null);
                Map<String, Double> out = centroid(outSums.get(i), outSumN[i], other ? x : null);
                v[i] = (in == null || out == null) ? Double.NaN : cosine(x, in) - cosine(x, out);
            }
            return v;
        }

        /** Weighted average position of each value between the other-categories (0) and category (1) means. */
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

        /** Score rescaled: 0 = other categories' average, 1 = members' average, 0.5 = threshold. */
        double fit(double score)
        {
            double span = inMeanScore - outMeanScore;
            return span > 1e-9 ? (score - outMeanScore) / span : Double.NaN;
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
        double t = (x - s.outMean) / (s.inMean - s.outMean);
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

    /** Calibrates the profile of one category from its members and every other labelled program. */
    static Profile calibrate(String category, List<Program> members, List<Program> others)
    {
        Profile prof = new Profile(category, members.size(), others.size());

        for (int i = 0; i < FEATURES.size(); i++)
        {
            Map<String, Double> ins = new HashMap<>(), outs = new HashMap<>();
            if (FEATURES.get(i).isDistribution())
            {
                for (Program p : members) if (!p.shares.get(i).isEmpty()) { add(ins, p.shares.get(i)); prof.inSumN[i]++; }
                for (Program p : others) if (!p.shares.get(i).isEmpty()) { add(outs, p.shares.get(i)); prof.outSumN[i]++; }
            }
            prof.inSums.add(ins);
            prof.outSums.add(outs);
        }

        List<double[]> iv = members.stream().map(p -> prof.vector(p, true)).collect(Collectors.toList());
        List<double[]> ov = others.stream().map(p -> prof.vector(p, true)).collect(Collectors.toList());

        for (int i = 0; i < FEATURES.size(); i++)
        {
            FeatureStats s = new FeatureStats();
            double[] a = column(iv, i), b = column(ov, i);
            s.inN = a.length;
            s.outN = b.length;
            s.inMean = mean(a);
            s.outMean = mean(b);
            s.inSd = sd(a, s.inMean);
            s.outSd = sd(b, s.outMean);
            double pooled = (a.length + b.length > 2)
                    ? Math.sqrt(((a.length - 1) * sq(s.inSd) + (b.length - 1) * sq(s.outSd)) / (a.length + b.length - 2))
                    : 0.0;
            boolean usable = a.length >= 2 && b.length >= 2 && pooled > 1e-12
                             && Math.abs(s.inMean - s.outMean) > 1e-12;
            s.effectSize = usable ? (s.inMean - s.outMean) / pooled : 0.0;
            s.weight = Math.abs(s.effectSize);
            prof.stats[i] = s;
        }

        double inSum = 0, outSum = 0;
        for (double[] v : iv) inSum += prof.score(v);
        for (double[] v : ov) outSum += prof.score(v);
        prof.inMeanScore = iv.isEmpty() ? 1.0 : inSum / iv.size();
        prof.outMeanScore = ov.isEmpty() ? 0.0 : outSum / ov.size();
        prof.threshold = (prof.inMeanScore + prof.outMeanScore) / 2.0;
        return prof;
    }

    /** Calibrates a category's profile from the labelled programs in a corpus (or null if too few). */
    static Profile calibrate(String category, List<Program> corpus)
    {
        List<Program> members = new ArrayList<>(), others = new ArrayList<>();
        for (Program p : corpus)
        {
            if (!p.isLabelled()) continue;
            (p.category.equals(category) ? members : others).add(p);
        }
        return members.size() < 2 || others.size() < 2 ? null : calibrate(category, members, others);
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

    /** Per-feature pull of a program toward the category (+) or away from it (-), as a share of total weight. */
    static List<Evidence> evidence(Profile prof, double[] v)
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

        /** e.g. "+ [memoryManipulation] SID register access: 1 (Games avg 0.62, others avg 0.08)". */
        String describe(String inName, String outName)
        {
            String unit = feature.isDistribution()
                    ? " (similarity to " + inName + " minus similarity to " + outName + ")" : "";
            return String.format("%s [%s] %s: %s%s  (%s avg %s, %s avg %s)",
                    pull >= 0 ? "+" : "-", feature.group, feature.name, fmt(value), unit,
                    inName, fmt(stats.inMean), outName, fmt(stats.outMean));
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
    // All categories of a corpus
    // =====================================================================================

    /** The labelled categories of a corpus with their file and listing counts, in name order. */
    static Map<String, int[]> categorySizes(List<Program> corpus)
    {
        Map<String, Set<String>> listings = new TreeMap<>();
        Map<String, int[]> sizes = new TreeMap<>();
        for (Program p : corpus)
        {
            if (!p.isLabelled()) continue;
            listings.computeIfAbsent(p.category, k -> new HashSet<>()).add(p.listing);
            sizes.computeIfAbsent(p.category, k -> new int[2])[0]++;
        }
        for (Map.Entry<String, int[]> e : sizes.entrySet()) e.getValue()[1] = listings.get(e.getKey()).size();
        return sizes;
    }

    /** Categories with at least MIN_LISTINGS labelled listings, in name order. */
    static List<String> profiledCategories(List<Program> corpus)
    {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, int[]> e : categorySizes(corpus).entrySet())
            if (e.getValue()[1] >= MIN_LISTINGS && e.getValue()[0] >= 2) out.add(e.getKey());
        return out;
    }

    /** The calibrated profile of every profiled category of one corpus. */
    public static final class ProfileSet
    {
        final List<Program> corpus;
        final List<String> categories;
        final Map<String, Profile> profiles;
        final Map<String, int[]> sizes;   // category -> {files, listings}

        ProfileSet(List<Program> corpus)
        {
            this.corpus = corpus;
            this.sizes = categorySizes(corpus);
            this.categories = profiledCategories(corpus);
            Map<String, Profile> map = new LinkedHashMap<>();
            for (String c : categories)
            {
                Profile p = calibrate(c, corpus);
                if (p != null) map.put(c, p);
            }
            this.profiles = Collections.unmodifiableMap(map);
        }

        public List<String> getCategories() { return Collections.unmodifiableList(new ArrayList<>(profiles.keySet())); }
        Profile get(String category) { return profiles.get(category); }
        int labelledCount() { return (int) corpus.stream().filter(Program::isLabelled).count(); }
    }

    // --- cache: the analyzed corpus and its profiles, rebuilt only when the corpus changes
    private static final Object CACHE_LOCK = new Object();
    private static String cachedCorpusKey, cachedSetKey;
    private static List<Program> cachedCorpus;
    private static ProfileSet cachedSet;

    /**
     * Every program under a corpus directory, analyzed with all AnalysisConfig groups on and
     * labelled by category folder. Cached until the corpus changes; shared by the category
     * profiles, the Game profile and the radar charts.
     */
    static List<Program> corpusFor(Path corpusDirectory) throws IOException
    {
        String key = corpusSignature(corpusDirectory);
        synchronized (CACHE_LOCK)
        {
            if (key != null && key.equals(cachedCorpusKey)) return cachedCorpus;
        }
        List<Program> corpus = Collections.unmodifiableList(loadCorpusQuietly(corpusDirectory));
        synchronized (CACHE_LOCK)
        {
            cachedCorpusKey = key;
            cachedCorpus = corpus;
        }
        return corpus;
    }

    /** The profiles of every category of a corpus directory, rebuilt only when the corpus changes. */
    static ProfileSet profilesFor(Path corpusDirectory) throws IOException
    {
        String key = corpusSignature(corpusDirectory);
        synchronized (CACHE_LOCK)
        {
            if (key != null && key.equals(cachedSetKey)) return cachedSet;
        }
        ProfileSet set = new ProfileSet(corpusFor(corpusDirectory));
        synchronized (CACHE_LOCK)
        {
            cachedSetKey = key;
            cachedSet = set;
        }
        return set;
    }

    /** One category's profile for a corpus directory (null when the category has too few programs). */
    static Profile profileFor(Path corpusDirectory, String category) throws IOException
    {
        return profilesFor(corpusDirectory).get(category);
    }

    static String corpusSignature(Path dir) throws IOException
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

    // =====================================================================================
    // Evaluation: leave one listing out
    // =====================================================================================

    /** A labelled program's scores under profiles built without any file of its listing. */
    static final class HeldOut
    {
        final double[] score, fit;   // per category (order of the categories list); NaN = no profile

        HeldOut(int n)
        {
            score = new double[n];
            fit = new double[n];
            Arrays.fill(score, Double.NaN);
            Arrays.fill(fit, Double.NaN);
        }

        /** Index of the best-fitting category, or -1. */
        int best()
        {
            int b = -1;
            for (int i = 0; i < fit.length; i++)
                if (!Double.isNaN(fit[i]) && (b < 0 || fit[i] > fit[b])) b = i;
            return b;
        }
    }

    /**
     * For every labelled program: its score and fit for each of the given categories, from
     * profiles calibrated without the program's whole listing.
     */
    static Map<Program, HeldOut> leaveOneListingOut(List<Program> corpus, List<String> categories)
    {
        Map<String, List<Program>> byListing = new LinkedHashMap<>();
        for (Program p : corpus)
            if (p.isLabelled()) byListing.computeIfAbsent(p.listing, k -> new ArrayList<>()).add(p);

        Map<Program, HeldOut> out = new LinkedHashMap<>();
        for (List<Program> held : byListing.values())
        {
            Set<Program> heldSet = new HashSet<>(held);
            List<Program> training = new ArrayList<>();
            for (Program p : corpus) if (p.isLabelled() && !heldSet.contains(p)) training.add(p);
            for (Program p : held) out.put(p, new HeldOut(categories.size()));

            for (int c = 0; c < categories.size(); c++)
            {
                Profile prof = calibrate(categories.get(c), training);
                if (prof == null) continue;
                for (Program p : held)
                {
                    double s = prof.score(prof.vector(p, false));
                    out.get(p).score[c] = s;
                    out.get(p).fit[c] = prof.fit(s);
                }
            }
        }
        return out;
    }

    // =====================================================================================
    // GUI-facing API: score one program against every category
    // =====================================================================================

    /** A program's standing against one category profile. */
    public static final class CategoryScore
    {
        public final String category;
        public final double score, threshold, fit;
        public final int files, listings;

        CategoryScore(String category, double score, double threshold, double fit, int files, int listings)
        {
            this.category = category;
            this.score = score;
            this.threshold = threshold;
            this.fit = fit;
            this.files = files;
            this.listings = listings;
        }

        public boolean matches() { return !Double.isNaN(fit) && fit >= MATCH_FIT; }
    }

    public static class CategoryClassificationResult
    {
        public final boolean determined;
        public final List<CategoryScore> ranking;   // best fit first
        public final List<String> bestEvidence;     // why the best category fits
        final int labelledCount;

        CategoryClassificationResult(boolean determined, List<CategoryScore> ranking, List<String> bestEvidence,
                                     int labelledCount)
        {
            this.determined = determined;
            this.ranking = ranking;
            this.bestEvidence = bestEvidence;
            this.labelledCount = labelledCount;
        }

        static CategoryClassificationResult undetermined()
        {
            return new CategoryClassificationResult(false, Collections.emptyList(), Collections.emptyList(), 0);
        }

        public CategoryScore best() { return ranking.isEmpty() ? null : ranking.get(0); }

        /** The predicted program type: the best-fitting category, or null when undetermined. */
        public String predictedType()
        {
            CategoryScore b = best();
            return !determined || b == null ? null : b.category;
        }

        /** One line: "Predicted type: Floppy (fit 0.91); also matches Utility". */
        public String headline()
        {
            CategoryScore b = best();
            if (!determined || b == null) return "Program type could not be predicted (no labelled category folders found).";
            List<String> also = ranking.stream().skip(1).filter(CategoryScore::matches)
                    .map(s -> s.category).collect(Collectors.toList());
            if (!b.matches())
                return String.format("Predicted type: %s, the closest category (fit %.2f; no category reaches a match at %.2f).",
                        b.category, b.fit, MATCH_FIT);
            return String.format("Predicted type: %s (fit %.2f)", b.category, b.fit)
                    + (also.isEmpty() ? "" : "; also matches " + String.join(", ", also));
        }

        /** Ranking with a text bar per category (monospaced). */
        public String rankingTable()
        {
            StringBuilder sb = new StringBuilder();
            int w = Math.max(8, ranking.stream().mapToInt(s -> s.category.length()).max().orElse(8));
            sb.append(String.format("  %-" + w + "s   Fit  Match  Programs%n", "Category"));
            for (CategoryScore s : ranking)
            {
                double f = Double.isNaN(s.fit) ? 0 : Math.max(0, Math.min(1.25, s.fit));
                sb.append(String.format("  %-" + w + "s  %5s  %-5s  %3d files, %2d listings  %s%n", s.category,
                        Double.isNaN(s.fit) ? "n/a" : String.format("%.2f", s.fit), s.matches() ? "yes" : "no",
                        s.files, s.listings, "\u2501".repeat((int) Math.round(f * 20))));
            }
            return sb.toString();
        }

        public String explanation()
        {
            return String.format("Fit places the program between the average of the other categories (0.00) and the "
                    + "average member of the category (1.00); %.2f is each profile's threshold. The profiles are built "
                    + "from %d labelled programs in the corpus category folders, using only BasicAnalyzer data points "
                    + "(all AnalysisConfig groups).", MATCH_FIT, labelledCount);
        }

        public String getDisplayMessage()
        {
            if (!determined) return headline();
            StringBuilder sb = new StringBuilder(headline()).append('\n');
            sb.append('\n').append(rankingTable()).append('\n')
                    .append(explanation()).append('\n');
            CategoryScore b = best();
            if (b != null && !bestEvidence.isEmpty())
            {
                sb.append("\nStrongest evidence for ").append(b.category).append(" (+ towards ").append(b.category)
                  .append(", - towards the other categories):\n");
                for (String s : bestEvidence) sb.append("  ").append(s).append('\n');
            }
            return sb.toString();
        }
    }

    /** Scores a program's source text against every category profile of the corpus. */
    public static CategoryClassificationResult classifyProgram(String fileName, String sourceText, Path corpusDirectory)
            throws IOException
    {
        if (sourceText == null || sourceText.trim().isEmpty()) return CategoryClassificationResult.undetermined();
        ProfileSet set = profilesFor(corpusDirectory);
        if (set.profiles.isEmpty()) return CategoryClassificationResult.undetermined();

        AnalysisMetrics metrics;
        try
        {
            metrics = analyzeSource(sourceText);
        }
        catch (Exception e)
        {
            return CategoryClassificationResult.undetermined();
        }
        Program target = new Program(fileName == null ? "editor_program.bas" : fileName, metrics);

        List<CategoryScore> ranking = rankCategories(target, set, null);

        List<String> ev = new ArrayList<>();
        CategoryScore best = ranking.get(0);
        Profile bp = set.get(best.category);
        for (Evidence e : evidence(bp, bp.vector(target, false)))
        {
            if (ev.size() == 6) break;
            ev.add(e.describe(best.category, "others"));
        }
        return new CategoryClassificationResult(true, ranking, ev, set.labelledCount());
    }

    /**
     * A program's fit to every profiled category, best first: its predicted type is the
     * first entry. With heldOutListing (the listing key of a corpus program), every profile
     * is calibrated again without that listing's files, as in the leave-one-listing-out
     * evaluation, so a corpus program is never scored by a profile built from itself; a
     * category left with too few listings gets fit NaN.
     */
    static List<CategoryScore> rankCategories(Program target, ProfileSet set, String heldOutListing)
    {
        List<Program> training = null;
        if (heldOutListing != null)
        {
            training = new ArrayList<>();
            for (Program p : set.corpus) if (p.isLabelled() && !p.listing.equals(heldOutListing)) training.add(p);
        }
        List<CategoryScore> ranking = new ArrayList<>();
        for (String category : set.categories)
        {
            Profile prof = training == null ? set.get(category) : calibrate(category, training);
            int[] size = set.sizes.get(category);
            if (prof == null)
            {
                ranking.add(new CategoryScore(category, Double.NaN, Double.NaN, Double.NaN, size[0], size[1]));
                continue;
            }
            double s = prof.score(prof.vector(target, false));
            ranking.add(new CategoryScore(category, s, prof.threshold, prof.fit(s), size[0], size[1]));
        }
        ranking.sort(CategoryProfiler::byFitDescending);
        return ranking;
    }

    public static CategoryClassificationResult classifyProgram(String fileName, String sourceText) throws IOException
    {
        return classifyProgram(fileName, sourceText, defaultCorpusDirectory());
    }

    private static int byFitDescending(CategoryScore a, CategoryScore b)
    {
        double fa = Double.isNaN(a.fit) ? Double.NEGATIVE_INFINITY : a.fit;
        double fb = Double.isNaN(b.fit) ? Double.NEGATIVE_INFINITY : b.fit;
        int c = Double.compare(fb, fa);
        return c != 0 ? c : a.category.compareTo(b.category);
    }

    // =====================================================================================
    // Batch mode: build every profile, evaluate them, write category_profiles.md + CSV
    // =====================================================================================

    public static void main(String[] args) throws Exception
    {
        if (!Features.PROFILER)
        {
            System.out.println("The category profiler is switched off for now (Features.PROFILER). Set it to true in "
                    + "Features.java, or run with -Dc64.profiler=true, to write category_profiles.md and "
                    + "category_classification.csv.");
            return;
        }
        Path corpusDir = args.length > 0 ? Paths.get(args[0]) : defaultCorpusDirectory();
        Path outDir = args.length > 1 ? Paths.get(args[1]) : Paths.get(".");
        Files.createDirectories(outDir);

        List<Program> all = loadCorpusQuietly(corpusDir);
        ProfileSet set = new ProfileSet(all);
        if (set.profiles.size() < 2)
        {
            System.err.println("Need at least two category folders with " + MIN_LISTINGS + "+ listings under " + corpusDir);
            return;
        }
        CategoryReport report = new CategoryReport(set, corpusDir);
        report.write(outDir);
        report.printSummary(System.out);
        List<String> uncovered = uncoveredConfigFlags();
        if (!uncovered.isEmpty()) System.out.println("WARNING: AnalysisConfig flags with no profile feature: " + uncovered);
        System.out.println("Wrote category_profiles.md and category_classification.csv to " + outDir);
    }
}
