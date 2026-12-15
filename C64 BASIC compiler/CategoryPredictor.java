import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * CategoryPredictor
 * -----------------
 * Predicts which corpus category (Games, Utility, ...) a BASIC program fits, with the
 * nearest shrunken centroid classifier of Tibshirani, Hastie, Narasimhan and Chu [1][2]
 * (also Hastie, Tibshirani and Friedman [3], ch. 18), applied to the 60 scalar data points
 * the radar chart draws.
 *
 * Classifying programs from features extracted from their code follows the software-
 * categorisation literature: Ugurel et al. [8] classify source-code archives into
 * application topics, Kawaguchi et al. [9] categorise open-source repositories, and
 * Linares-Vasquez et al. [10] classify applications into domain categories from the APIs
 * they use. Here the features are the analyzer's data points instead of words or APIs.
 *
 * The algorithm, step by step (notation of [1]):
 *
 *  1. Features. Every program becomes 60 numbers x_j: its position on each radar spoke,
 *     i.e. the raw data point winsorised at the corpus's 5th and 95th percentiles [7] and
 *     rescaled to 0 (centre) .. 1 (rim) -- exactly what the chart draws (RadarChart.scalesFor).
 *     A data point that is n/a for a program is left out of its sums (marginalised).
 *
 *  2. Centroids. For each category k and data point j: the category mean x_kj, the overall
 *     mean x_j, and the pooled within-category standard deviation s_j. s_0 is the median of
 *     the s_j; adding it to every s_j stops near-constant data points from dominating.
 *
 *  3. Shrinkage. d_kj = (x_kj - x_j) / (m_k (s_j + s_0)) with m_k = sqrt(1/n_k - 1/n) is a
 *     t-statistic for "category k differs from the rest on data point j". Each d_kj is
 *     soft-thresholded towards zero by Delta, d'_kj = sign(d_kj)(|d_kj| - Delta)+, and the
 *     shrunken centroid is x'_kj = x_j + m_k (s_j + s_0) d'_kj. A data point whose d'_kj is
 *     zero for every category no longer tells categories apart and drops out.
 *
 *  4. Delta is chosen by cross-validation [5][6]: every value on a grid is tried with
 *     leave-one-listing-out (all files of a magazine listing held out together) and the one
 *     with the most correct predictions wins (ties go to the larger Delta, the simpler model).
 *
 *  5. Score. For a program x*, delta_k(x*) = sum_j ((x*_j - x'_kj) / (s_j + s_0))^2 - 2 log pi_k:
 *     a standardised squared distance from the program to each category's shrunken centroid,
 *     summed spoke by spoke. The priors pi_k are equal (1/K), so a large category such as
 *     Utility is not favoured just for being large (class-proportion priors scored lower in
 *     cross-validation).
 *
 *  6. Probabilities. p_k(x*) = exp(-delta_k/2) / sum_l exp(-delta_l/2); the predicted category
 *     is the one with the smallest delta_k, i.e. the highest probability.
 *
 * A program from the corpus is predicted by a model trained without its own listing, so it
 * is never judged by itself. As a baseline, the k-nearest-neighbour rule [4] on the same
 * standardised positions is evaluated by main().
 *
 * References
 *  [1] Tibshirani, R., Hastie, T., Narasimhan, B. and Chu, G. (2002). Diagnosis of multiple
 *      cancer types by shrunken centroids of gene expression. Proceedings of the National
 *      Academy of Sciences 99(10), 6567-6572. doi:10.1073/pnas.082099299
 *  [2] Tibshirani, R., Hastie, T., Narasimhan, B. and Chu, G. (2003). Class prediction by
 *      nearest shrunken centroids, with applications to DNA microarrays. Statistical Science
 *      18(1), 104-117. doi:10.1214/ss/1056397488
 *  [3] Hastie, T., Tibshirani, R. and Friedman, J. (2009). The Elements of Statistical
 *      Learning: Data Mining, Inference, and Prediction (2nd ed.). Springer, New York.
 *      doi:10.1007/978-0-387-84858-7
 *  [4] Cover, T. M. and Hart, P. E. (1967). Nearest neighbor pattern classification. IEEE
 *      Transactions on Information Theory 13(1), 21-27. doi:10.1109/TIT.1967.1053964
 *  [5] Lachenbruch, P. A. and Mickey, M. R. (1968). Estimation of error rates in discriminant
 *      analysis. Technometrics 10(1), 1-11. doi:10.1080/00401706.1968.10490530
 *  [6] Kohavi, R. (1995). A study of cross-validation and bootstrap for accuracy estimation
 *      and model selection. In Proceedings of the 14th International Joint Conference on
 *      Artificial Intelligence (IJCAI-95), 1137-1145.
 *  [7] Dixon, W. J. (1960). Simplified estimation from censored normal samples. The Annals of
 *      Mathematical Statistics 31(2), 385-391. doi:10.1214/aoms/1177705900
 *  [8] Ugurel, S., Krovetz, R., Giles, C. L., Pennock, D. M., Glover, E. J. and Zha, H.
 *      (2002). What's the code? Automatic classification of source code archives. In
 *      Proceedings of the 8th ACM SIGKDD International Conference on Knowledge Discovery and
 *      Data Mining (KDD '02), 632-638. doi:10.1145/775047.775141
 *  [9] Kawaguchi, S., Garg, P. K., Matsushita, M. and Inoue, K. (2006). MUDABlue: An
 *      automatic categorization system for open source repositories. Journal of Systems and
 *      Software 79(7), 939-953. doi:10.1016/j.jss.2005.06.044
 * [10] Linares-Vasquez, M., McMillan, C., Poshyvanyk, D. and Grechanik, M. (2014). On using
 *      machine learning to automatically classify software applications into domain
 *      categories. Empirical Software Engineering 19(3), 582-618. doi:10.1007/s10664-012-9230-z
 *
 * Run `java CategoryPredictor [corpus] [test folder ...]` for the cross-validation table,
 * the chosen Delta and the accuracy on test folders laid out like the corpus.
 */
public final class CategoryPredictor
{
    /** Shrinkage values tried by cross-validation. */
    static final double[] DELTA_GRID = {0, 0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0, 2.5, 3.0};

    /** One reference, for the in-app explanation and the citations. */
    public static final class Reference
    {
        public final String number, citation, doi, usedFor;

        Reference(String number, String citation, String doi, String usedFor)
        {
            this.number = number;
            this.citation = citation;
            this.doi = doi;
            this.usedFor = usedFor;
        }
    }

    public static final List<Reference> REFERENCES = Collections.unmodifiableList(Arrays.asList(
        new Reference("1", "Tibshirani, R., Hastie, T., Narasimhan, B. and Chu, G. (2002). Diagnosis of multiple cancer types by "
                + "shrunken centroids of gene expression. Proceedings of the National Academy of Sciences 99(10), 6567-6572.",
                "10.1073/pnas.082099299", "The classifier: centroids, s0, shrinkage, discriminant score and probabilities"),
        new Reference("2", "Tibshirani, R., Hastie, T., Narasimhan, B. and Chu, G. (2003). Class prediction by nearest shrunken "
                + "centroids, with applications to DNA microarrays. Statistical Science 18(1), 104-117.",
                "10.1214/ss/1056397488", "Fuller account of the nearest shrunken centroid method"),
        new Reference("3", "Hastie, T., Tibshirani, R. and Friedman, J. (2009). The Elements of Statistical Learning: Data Mining, "
                + "Inference, and Prediction (2nd ed.). Springer, New York.",
                "10.1007/978-0-387-84858-7", "Textbook treatment (ch. 18, high-dimensional problems)"),
        new Reference("4", "Cover, T. M. and Hart, P. E. (1967). Nearest neighbor pattern classification. IEEE Transactions on "
                + "Information Theory 13(1), 21-27.", "10.1109/TIT.1967.1053964", "k-nearest-neighbour baseline"),
        new Reference("5", "Lachenbruch, P. A. and Mickey, M. R. (1968). Estimation of error rates in discriminant analysis. "
                + "Technometrics 10(1), 1-11.", "10.1080/00401706.1968.10490530", "Leave-one-out error estimation"),
        new Reference("6", "Kohavi, R. (1995). A study of cross-validation and bootstrap for accuracy estimation and model "
                + "selection. Proceedings of the 14th International Joint Conference on Artificial Intelligence (IJCAI-95), "
                + "1137-1145.", null, "Choosing the shrinkage by cross-validation"),
        new Reference("7", "Dixon, W. J. (1960). Simplified estimation from censored normal samples. The Annals of Mathematical "
                + "Statistics 31(2), 385-391.", "10.1214/aoms/1177705900", "Winsorising at the 5th/95th percentiles (spoke scale)"),
        new Reference("8", "Ugurel, S., Krovetz, R., Giles, C. L., Pennock, D. M., Glover, E. J. and Zha, H. (2002). What's the "
                + "code? Automatic classification of source code archives. Proceedings of the 8th ACM SIGKDD International "
                + "Conference on Knowledge Discovery and Data Mining (KDD '02), 632-638.",
                "10.1145/775047.775141", "Classifying source code into application topics"),
        new Reference("9", "Kawaguchi, S., Garg, P. K., Matsushita, M. and Inoue, K. (2006). MUDABlue: An automatic "
                + "categorization system for open source repositories. Journal of Systems and Software 79(7), 939-953.",
                "10.1016/j.jss.2005.06.044", "Automatic software categorisation"),
        new Reference("10", "Linares-Vasquez, M., McMillan, C., Poshyvanyk, D. and Grechanik, M. (2014). On using machine "
                + "learning to automatically classify software applications into domain categories. Empirical Software "
                + "Engineering 19(3), 582-618.", "10.1007/s10664-012-9230-z",
                "Supervised classification of applications into domain categories")));

    private CategoryPredictor() {}

    // =====================================================================================
    // Model
    // =====================================================================================

    /** A trained nearest shrunken centroid model over the scalar data points. */
    static final class Model
    {
        final List<String> categories;
        final int[] dataPoints;          // indices into AnalysisDataPoints.ALL, one per spoke
        final double[][] centroid;       // shrunken centroid x'_kj (spoke positions)
        final double[] overall;          // x_j
        final double[] scale;            // s_j + s_0
        final double s0, delta;
        final double[] logPrior;
        final int[] count;               // n_k
        final int trainingPrograms;

        Model(List<String> categories, int[] dataPoints, double[][] centroid, double[] overall, double[] scale,
              double s0, double delta, double[] logPrior, int[] count, int trainingPrograms)
        {
            this.categories = categories;
            this.dataPoints = dataPoints;
            this.centroid = centroid;
            this.overall = overall;
            this.scale = scale;
            this.s0 = s0;
            this.delta = delta;
            this.logPrior = logPrior;
            this.count = count;
            this.trainingPrograms = trainingPrograms;
        }

        /** Number of data points that still separate at least one category after shrinkage. */
        int activeDataPoints()
        {
            int active = 0;
            for (int j = 0; j < dataPoints.length; j++)
                for (double[] c : centroid)
                    if (Math.abs(c[j] - overall[j]) > 1e-12) { active++; break; }
            return active;
        }

        /** Per category and spoke: ((x*_j - x'_kj) / (s_j + s_0))^2, 0 where x*_j is n/a. */
        double[][] contributions(double[] x)
        {
            double[][] out = new double[categories.size()][dataPoints.length];
            for (int k = 0; k < categories.size(); k++)
                for (int j = 0; j < x.length; j++)
                {
                    if (Double.isNaN(x[j])) continue;
                    double z = (x[j] - centroid[k][j]) / scale[j];
                    out[k][j] = z * z;
                }
            return out;
        }

        /** delta_k(x*) for every category. */
        double[] scores(double[] x)
        {
            double[][] c = contributions(x);
            double[] d = new double[categories.size()];
            for (int k = 0; k < d.length; k++)
            {
                double t = 0;
                for (double v : c[k]) t += v;
                d[k] = t - 2 * logPrior[k];
            }
            return d;
        }
    }

    /** The scalar data points (one per radar spoke), in report order. */
    static int[] scalarDataPoints()
    {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < AnalysisDataPoints.ALL.size(); i++) if (!AnalysisDataPoints.ALL.get(i).isDistribution()) out.add(i);
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** A program's spoke positions for the given data points (NaN = n/a). */
    static double[] positions(double[] raw, RadarChart.Axis[] scales, int[] dataPoints)
    {
        double[] x = new double[dataPoints.length];
        for (int j = 0; j < dataPoints.length; j++)
        {
            RadarChart.Axis a = scales[dataPoints[j]];
            x[j] = a == null ? Double.NaN : a.scale(raw[dataPoints[j]]);
        }
        return x;
    }

    /** Trains on labelled programs (positions already computed), steps 2-3 above, with equal priors. */
    static Model train(List<double[]> xs, List<String> labels, List<String> categories, int[] dataPoints, double delta)
    {
        int p = dataPoints.length, K = categories.size(), n = xs.size();
        double[][] mean = new double[K][p];
        int[][] defined = new int[K][p];
        int[] count = new int[K];
        double[] overall = new double[p];
        int[] overallDefined = new int[p];
        int[] label = new int[n];
        for (int r = 0; r < n; r++)
        {
            int k = label[r] = categories.indexOf(labels.get(r));
            count[k]++;
            for (int j = 0; j < p; j++)
            {
                double v = xs.get(r)[j];
                if (Double.isNaN(v)) continue;
                mean[k][j] += v;
                defined[k][j]++;
                overall[j] += v;
                overallDefined[j]++;
            }
        }
        for (int j = 0; j < p; j++)
        {
            overall[j] = overallDefined[j] == 0 ? 0 : overall[j] / overallDefined[j];
            for (int k = 0; k < K; k++) mean[k][j] = defined[k][j] == 0 ? overall[j] : mean[k][j] / defined[k][j];
        }
        // pooled within-category standard deviation s_j
        double[] s = new double[p];
        for (int j = 0; j < p; j++)
        {
            double ss = 0;
            int df = 0, groups = 0;
            for (int r = 0; r < n; r++)
            {
                double v = xs.get(r)[j];
                if (Double.isNaN(v)) continue;
                double dv = v - mean[label[r]][j];
                ss += dv * dv;
                df++;
            }
            for (int k = 0; k < K; k++) if (defined[k][j] > 0) groups++;
            df -= groups;
            s[j] = df > 0 ? Math.sqrt(ss / df) : 0;
        }
        double[] sorted = s.clone();
        Arrays.sort(sorted);
        double s0 = sorted.length == 0 ? 0 : sorted.length % 2 == 1 ? sorted[sorted.length / 2]
                  : (sorted[sorted.length / 2 - 1] + sorted[sorted.length / 2]) / 2;
        if (s0 <= 0) s0 = 1e-6;
        double[] scale = new double[p];
        for (int j = 0; j < p; j++) scale[j] = s[j] + s0;

        double[][] centroid = new double[K][p];
        for (int k = 0; k < K; k++)
        {
            double mk = count[k] == 0 ? 0 : Math.sqrt(Math.max(0, 1.0 / count[k] - 1.0 / n));
            for (int j = 0; j < p; j++)
            {
                if (mk == 0) { centroid[k][j] = overall[j]; continue; }
                double d = (mean[k][j] - overall[j]) / (mk * scale[j]);
                double shrunk = Math.signum(d) * Math.max(0, Math.abs(d) - delta);
                centroid[k][j] = overall[j] + mk * scale[j] * shrunk;
            }
        }
        double[] logPrior = new double[K];
        Arrays.fill(logPrior, Math.log(1.0 / K));
        return new Model(categories, dataPoints, centroid, overall, scale, s0, delta, logPrior, count, n);
    }

    // =====================================================================================
    // The corpus, the cross-validated Delta, and models with a listing held out
    // =====================================================================================

    /** Everything about one corpus that predictions need, built once per corpus. */
    static final class Corpus
    {
        final List<CategoryProfiler.Program> labelled;
        final List<double[]> xs = new ArrayList<>();
        final List<String> labels = new ArrayList<>(), listings = new ArrayList<>();
        final List<String> categories;
        final RadarChart.Axis[] scales;
        final int[] dataPoints = scalarDataPoints();
        final Map<Path, CategoryProfiler.Program> byPath = new HashMap<>();
        final double delta;
        final int[] cvCorrect;           // per DELTA_GRID entry: leave-one-listing-out correct predictions
        final int cvCorrectTop3;         // at the chosen Delta: true category among the three best
        final Map<String, Model> heldOutModels = new HashMap<>();
        Model full;

        Corpus(Path directory, List<CategoryProfiler.Program> all)
        {
            scales = RadarChart.scalesFor(all);
            Path root = directory.toAbsolutePath().normalize();
            labelled = all.stream().filter(CategoryProfiler.Program::isLabelled).collect(Collectors.toList());
            for (CategoryProfiler.Program p : all) byPath.put(root.resolve(p.path).normalize(), p);
            for (CategoryProfiler.Program p : labelled)
            {
                xs.add(positions(p.scalars, scales, dataPoints));
                labels.add(p.category);
                listings.add(p.listing);
            }
            categories = labels.stream().distinct().sorted().collect(Collectors.toList());

            // step 4: leave-one-listing-out over the Delta grid
            cvCorrect = new int[DELTA_GRID.length];
            int best = 0;
            for (int g = 0; g < DELTA_GRID.length; g++)
            {
                cvCorrect[g] = crossValidate(DELTA_GRID[g], null);
                if (cvCorrect[g] >= cvCorrect[best]) best = g;   // ties: the larger Delta
            }
            delta = DELTA_GRID[best];
            int[] top3 = new int[1];
            crossValidate(delta, top3);
            cvCorrectTop3 = top3[0];
            full = train(xs, labels, categories, dataPoints, delta);
        }

        /** Correct leave-one-listing-out predictions at this Delta (top3[0] += true category in the best three). */
        int crossValidate(double d, int[] top3)
        {
            int correct = 0;
            Map<String, Model> models = new HashMap<>();
            for (int r = 0; r < xs.size(); r++)
            {
                String listing = listings.get(r);
                Model m = models.computeIfAbsent(listing, l -> trainWithout(l, d));
                int[] order = ranking(m.scores(xs.get(r)));
                int truth = categories.indexOf(labels.get(r));
                if (order[0] == truth) correct++;
                if (top3 != null) for (int i = 0; i < Math.min(3, order.length); i++) if (order[i] == truth) top3[0]++;
            }
            return correct;
        }

        Model trainWithout(String listing, double d)
        {
            List<double[]> x = new ArrayList<>();
            List<String> y = new ArrayList<>();
            for (int r = 0; r < xs.size(); r++)
                if (!listings.get(r).equals(listing)) { x.add(xs.get(r)); y.add(labels.get(r)); }
            return train(x, y, categories, dataPoints, d);
        }

        /** The model a program is judged by: without its own listing when it is a labelled corpus file. */
        synchronized Model modelFor(String heldOutListing)
        {
            if (heldOutListing == null) return full;
            return heldOutModels.computeIfAbsent(heldOutListing, l -> trainWithout(l, delta));
        }
    }

    private static final Object LOCK = new Object();
    private static String cachedKey;
    private static Corpus cached;

    static Corpus corpus(Path directory) throws IOException
    {
        List<CategoryProfiler.Program> all = CategoryProfiler.corpusFor(directory);
        String key = directory.toAbsolutePath().normalize() + "#" + System.identityHashCode(all);
        synchronized (LOCK)
        {
            if (key.equals(cachedKey)) return cached;
        }
        Corpus c = new Corpus(directory, all);
        synchronized (LOCK)
        {
            cachedKey = key;
            cached = c;
        }
        return c;
    }

    /** Category indices ordered by score, smallest delta_k (best fit) first. */
    static int[] ranking(double[] scores)
    {
        Integer[] order = new Integer[scores.length];
        for (int k = 0; k < order.length; k++) order[k] = k;
        Arrays.sort(order, Comparator.comparingDouble(k -> scores[k]));
        return Arrays.stream(order).mapToInt(Integer::intValue).toArray();
    }

    /** p_k = exp(-delta_k/2) / sum_l exp(-delta_l/2), computed stably. */
    static double[] probabilities(double[] scores)
    {
        double min = Double.POSITIVE_INFINITY;
        for (double s : scores) min = Math.min(min, s);
        double[] p = new double[scores.length];
        double sum = 0;
        for (int k = 0; k < p.length; k++) sum += p[k] = Math.exp(-(scores[k] - min) / 2);
        for (int k = 0; k < p.length; k++) p[k] /= sum;
        return p;
    }

    // =====================================================================================
    // Predicting one program
    // =====================================================================================

    /** A prediction and everything needed to replay it spoke by spoke. */
    public static final class Result
    {
        public final List<String> categories;   // the corpus categories (model order)
        public final int[] ranking;             // category indices, best fit first
        public final double[] probability;      // per category
        public final double[] score;            // delta_k per category (smaller = closer)
        public final int[] dataPoints;          // spoke j -> index into AnalysisDataPoints.ALL
        public final double[] position;         // the program's position per spoke (NaN = n/a)
        public final double[][] centroid;       // per category, shrunken centroid position per spoke
        public final double[][] contribution;   // per category, standardised squared distance per spoke
        public final double[] overall;          // the model's mean position per spoke, x_j
        public final double[] scale;            // the model's spread per spoke, s_j + s_0 (the normalised view's unit)
        public final double delta;              // the cross-validated shrinkage
        public final int activeDataPoints;      // data points still separating categories after shrinkage
        public final String heldOutListing;     // the program's own listing, left out of training, or null
        public final int trainingPrograms;
        public final int[] categoryCounts;      // n_k in training
        public final int cvCorrect, cvCorrectTop3, cvPrograms;   // leave-one-listing-out accuracy at delta
        public final int largestCategory;      // programs in the largest category (the always-guess-it baseline)

        Result(Model m, double[] x, String heldOutListing, Corpus c)
        {
            categories = m.categories;
            dataPoints = m.dataPoints;
            position = x;
            centroid = m.centroid;
            contribution = m.contributions(x);
            overall = m.overall;
            scale = m.scale;
            score = m.scores(x);
            ranking = CategoryPredictor.ranking(score);
            probability = probabilities(score);
            delta = m.delta;
            activeDataPoints = m.activeDataPoints();
            this.heldOutListing = heldOutListing;
            trainingPrograms = m.trainingPrograms;
            categoryCounts = m.count;
            int g = 0;
            for (int i = 0; i < DELTA_GRID.length; i++) if (DELTA_GRID[i] == c.delta) g = i;
            cvCorrect = c.cvCorrect[g];
            cvCorrectTop3 = c.cvCorrectTop3;
            cvPrograms = c.xs.size();
            int largest = 0;
            for (String cat : c.categories) largest = Math.max(largest, Collections.frequency(c.labels, cat));
            largestCategory = largest;
        }

        public String best() { return categories.get(ranking[0]); }

        /** The i-th best category (0 = the prediction). */
        public String rank(int i) { return categories.get(ranking[i]); }

        public double probabilityOf(int rankIndex) { return probability[ranking[rankIndex]]; }
    }

    /**
     * Predicts the category of a program given its raw data point values (indexed like
     * AnalysisDataPoints.ALL, as RadarChart.Series.rawValue gives them). When source is a
     * labelled file of the corpus, the model is trained without that file's listing.
     */
    public static Result predict(double[] raw, Path source, Path corpusDirectory) throws IOException
    {
        Corpus c = corpus(corpusDirectory);
        if (c.categories.size() < 2) throw new IOException("The corpus needs at least two category folders to predict from.");
        String heldOut = null;
        if (source != null)
        {
            CategoryProfiler.Program twin = c.byPath.get(source.toAbsolutePath().normalize());
            if (twin != null && twin.isLabelled()) heldOut = twin.listing;
        }
        double[] x = positions(raw, c.scales, c.dataPoints);
        return new Result(c.modelFor(heldOut), x, heldOut, c);
    }

    // =====================================================================================
    // Evaluation: java CategoryPredictor [corpus] [test folder ...]
    // =====================================================================================

    public static void main(String[] args) throws Exception
    {
        PrintStream out = System.out;
        System.setErr(new PrintStream(java.io.OutputStream.nullOutputStream()));
        Path corpusDir = args.length > 0 ? Paths.get(args[0]) : CategoryProfiler.defaultCorpusDirectory();
        Corpus c = corpus(corpusDir);
        int n = c.xs.size();
        out.printf("Nearest shrunken centroids on %d spoke positions, %d labelled programs, %d categories%n",
                c.dataPoints.length, n, c.categories.size());
        out.println("Leave-one-listing-out cross-validation over Delta:");
        for (int g = 0; g < DELTA_GRID.length; g++)
            out.printf("  Delta %.2f  %3d/%d correct (%.0f%%)  %d data points active%n", DELTA_GRID[g], c.cvCorrect[g], n,
                    100.0 * c.cvCorrect[g] / n, train(c.xs, c.labels, c.categories, c.dataPoints, DELTA_GRID[g]).activeDataPoints());
        int g = 0;
        for (int i = 0; i < DELTA_GRID.length; i++) if (DELTA_GRID[i] == c.delta) g = i;
        out.printf("Chosen Delta %.2f: %d/%d (%.0f%%) correct, true category in the top three for %d (%.0f%%)%n",
                c.delta, c.cvCorrect[g], n, 100.0 * c.cvCorrect[g] / n, c.cvCorrectTop3, 100.0 * c.cvCorrectTop3 / n);

        // per category, and the always-the-largest-category baseline
        Map<String, int[]> per = new TreeMap<>();
        Map<String, Model> models = new HashMap<>();
        for (int r = 0; r < n; r++)
        {
            Model m = models.computeIfAbsent(c.listings.get(r), l -> c.trainWithout(l, c.delta));
            int best = ranking(m.scores(c.xs.get(r)))[0];
            int[] t = per.computeIfAbsent(c.labels.get(r), k -> new int[2]);
            t[1]++;
            if (c.categories.get(best).equals(c.labels.get(r))) t[0]++;
        }
        int largest = per.values().stream().mapToInt(t -> t[1]).max().orElse(0);
        double balanced = per.values().stream().mapToDouble(t -> t[0] / (double) t[1]).average().orElse(0);
        StringBuilder sb = new StringBuilder();
        per.forEach((k, t) -> sb.append(String.format("%s %d/%d  ", k, t[0], t[1])));
        out.println("  per category: " + sb);
        out.printf("  balanced accuracy %.0f%%; baselines: largest category %.0f%%, chance %.0f%%%n",
                100 * balanced, 100.0 * largest / n, 100.0 / c.categories.size());

        // k-nearest-neighbour baseline on the same standardised positions [4]
        for (int kn : new int[] {1, 5})
        {
            int correct = 0;
            for (int r = 0; r < n; r++)
            {
                Model m = models.get(c.listings.get(r));
                double[] x = c.xs.get(r);
                List<double[]> dist = new ArrayList<>();
                for (int q = 0; q < n; q++)
                {
                    if (c.listings.get(q).equals(c.listings.get(r))) continue;
                    double t = 0;
                    int used = 0;
                    for (int j = 0; j < x.length; j++)
                    {
                        double u = x[j], v = c.xs.get(q)[j];
                        if (Double.isNaN(u) || Double.isNaN(v)) continue;
                        double z = (u - v) / m.scale[j];
                        t += z * z;
                        used++;
                    }
                    dist.add(new double[] {used == 0 ? Double.MAX_VALUE : t * x.length / used, q});
                }
                dist.sort(Comparator.comparingDouble(d -> d[0]));
                Map<String, Double> votes = new HashMap<>();
                for (int i = 0; i < Math.min(kn, dist.size()); i++)
                    votes.merge(c.labels.get((int) dist.get(i)[1]), 1.0 + 1e-6 * (kn - i), Double::sum);
                String best = Collections.max(votes.entrySet(), Map.Entry.comparingByValue()).getKey();
                if (best.equals(c.labels.get(r))) correct++;
            }
            out.printf("  baseline %d-nearest neighbour: %d/%d (%.0f%%)%n", kn, correct, n, 100.0 * correct / n);
        }

        // test folders laid out like the corpus, predicted by the full model
        for (int t = 1; t < args.length; t++)
        {
            Path dir = Paths.get(args[t]);
            int ok = 0, okTop3 = 0, total = 0;
            List<Path> files;
            try (Stream<Path> s = Files.walk(dir))
            {
                files = s.filter(f -> f.toString().endsWith(".txt")).sorted().collect(Collectors.toList());
            }
            for (Path f : files)
            {
                String folder = dir.relativize(f).getName(0).toString();
                if (!c.categories.contains(folder)) continue;
                CategoryProfiler.Program p = new CategoryProfiler.Program(f.getFileName().toString(), CategoryProfiler.analyzeFile(f));
                int[] order = ranking(c.full.scores(positions(p.scalars, c.scales, c.dataPoints)));
                int truth = c.categories.indexOf(folder);
                total++;
                if (order[0] == truth) ok++;
                for (int i = 0; i < 3; i++) if (order[i] == truth) okTop3++;
            }
            out.printf("Test folder %s: %d/%d (%.0f%%) correct, top three %d (%.0f%%)%n", dir.getFileName(), ok, total,
                    100.0 * ok / Math.max(1, total), okTop3, 100.0 * okTop3 / Math.max(1, total));
        }
    }
}
