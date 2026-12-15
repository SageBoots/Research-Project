import java.nio.file.*; import java.util.*; import java.util.stream.*; import java.io.*;

/** Every number the research report quotes, computed fresh from the current corpus and test sets. */
public class ReportStats {
  static PrintStream out;
  static double wilsonLo(int k, int n) { double z=1.959964, p=k/(double)n; return (p + z*z/(2*n) - z*Math.sqrt(p*(1-p)/n + z*z/(4.0*n*n))) / (1 + z*z/n); }
  static double wilsonHi(int k, int n) { double z=1.959964, p=k/(double)n; return (p + z*z/(2*n) + z*Math.sqrt(p*(1-p)/n + z*z/(4.0*n*n))) / (1 + z*z/n); }
  static double binomTail(int k, int n, double p) { // P(X >= k)
    double s = 0; for (int i = k; i <= n; i++) s += Math.exp(lchoose(n,i) + i*Math.log(p) + (n-i)*Math.log(1-p)); return s; }
  static double lchoose(int n, int k) { return lgamma(n+1)-lgamma(k+1)-lgamma(n-k+1); }
  static double lgamma(double x) { double[] c={76.18009172947146,-86.50532032941677,24.01409824083091,-1.231739572450155,0.1208650973866179e-2,-0.5395239384953e-5};
    double y=x, t=x+5.5; t-=(x+0.5)*Math.log(t); double ser=1.000000000190015; for (double cc: c) ser+=cc/++y; return -t+Math.log(2.5066282746310005*ser/x); }

  public static void main(String[] a) throws Exception {
    System.setErr(new PrintStream(OutputStream.nullOutputStream()));
    out = new PrintStream(new FileOutputStream(a[0]), true, "UTF-8");
    Path corpus = CategoryProfiler.defaultCorpusDirectory().toAbsolutePath().normalize();
    Path proj = corpus.getParent();
    long t0 = System.nanoTime();
    List<CategoryProfiler.Program> all = CategoryProfiler.corpusFor(corpus);
    long t1 = System.nanoTime();
    CategoryPredictor.Corpus c = CategoryPredictor.corpus(corpus);
    long t2 = System.nanoTime();
    out.printf("TIME corpus analysis %.1f s, model+CV %.1f s%n", (t1-t0)/1e9, (t2-t1)/1e9);

    // ---- corpus composition
    int labelled = 0; Map<String,Integer> perCat = new TreeMap<>(); Map<String,Integer> excluded = new TreeMap<>(); int top = 0;
    long tokens = 0, lines = 0, bytes = 0;
    for (CategoryProfiler.Program p : all) {
      Path f = corpus.resolve(p.path);
      bytes += Files.size(f);
      tokens += p.metrics.totalTokens; lines += p.metrics.lineNumbers.size();
      if (p.isLabelled()) { labelled++; perCat.merge(p.category, 1, Integer::sum); }
      else if (p.category.isEmpty()) top++;
      else excluded.merge(p.excludedReason, 1, Integer::sum);
    }
    out.printf("CORPUS files analysed %d, labelled %d, unlabelled(top/other) %d, excluded %s%n", all.size(), labelled, top, excluded);
    out.printf("CORPUS lines %d tokens %d bytes %d%n", lines, tokens, bytes);
    out.println("CATEGORIES " + perCat);
    Set<String> listings = new HashSet<>(c.listings); out.println("LISTINGS distinct among labelled: " + listings.size());

    // ---- held-out predictions
    int n = c.xs.size(), K = c.categories.size();
    int[][] conf = new int[K][K]; int top1 = 0, top3 = 0;
    Map<String, CategoryPredictor.Model> models = new HashMap<>();
    int[] calN = new int[3], calOk = new int[3];
    PrintWriter csv = new PrintWriter(new FileWriter(a[1]));
    csv.println("path,category,predicted,probability,true_rank,true_probability");
    for (int r = 0; r < n; r++) {
      CategoryPredictor.Model m = models.computeIfAbsent(c.listings.get(r), l -> c.trainWithout(l, c.delta));
      double[] sc = m.scores(c.xs.get(r)); int[] order = CategoryPredictor.ranking(sc); double[] pr = CategoryPredictor.probabilities(sc);
      int truth = c.categories.indexOf(c.labels.get(r));
      conf[truth][order[0]]++;
      if (order[0] == truth) top1++;
      int tr = 0; for (int i = 0; i < order.length; i++) if (order[i] == truth) tr = i;
      if (tr < 3) top3++;
      double pm = pr[order[0]]; int bin = pm >= 0.8 ? 0 : pm >= 0.5 ? 1 : 2; calN[bin]++; if (order[0]==truth) calOk[bin]++;
      csv.printf("\"%s\",%s,%s,%.4f,%d,%.4f%n", c.labelled.get(r).path, c.labels.get(r), c.categories.get(order[0]), pm, tr+1, pr[truth]);
    }
    csv.close();
    out.printf("CV delta %.2f top1 %d/%d top3 %d/%d%n", c.delta, top1, n, top3, n);
    out.printf("CV wilson95 top1 %.3f-%.3f top3 %.3f-%.3f%n", wilsonLo(top1,n), wilsonHi(top1,n), wilsonLo(top3,n), wilsonHi(top3,n));
    int largest = Collections.max(perCat.values());
    out.printf("BASELINE largest %d/%d = %.3f, chance %.3f%n", largest, n, largest/(double)n, 1.0/K);
    out.printf("BINOM P(X>=%d | p=largest) = %.3g ; P(X>=%d | p=1/9) = %.3g%n", top1, binomTail(top1,n,largest/(double)n), top1, binomTail(top1,n,1.0/K));
    out.printf("CAL >=80%%: %d/%d, 50-80%%: %d/%d, <50%%: %d/%d%n", calOk[0],calN[0],calOk[1],calN[1],calOk[2],calN[2]);
    out.println("CONFUSION rows=true cols=predicted " + c.categories);
    for (int i = 0; i < K; i++) { StringBuilder sb = new StringBuilder(String.format("%-12s", c.categories.get(i))); for (int j = 0; j < K; j++) sb.append(String.format("%4d", conf[i][j])); out.println(sb); }
    double bal = 0;
    for (int k = 0; k < K; k++) { int tp = conf[k][k], rowS = 0, colS = 0; for (int j = 0; j < K; j++) { rowS += conf[k][j]; colS += conf[j][k]; }
      bal += tp/(double)rowS;
      out.printf("PERCAT %-12s n=%d recall %d/%d precision %d/%d%n", c.categories.get(k), rowS, tp, rowS, tp, colS); }
    out.printf("BALANCED %.3f%n", bal/K);
    for (int g = 0; g < CategoryPredictor.DELTA_GRID.length; g++)
      out.printf("DELTA %.2f correct %d active %d%n", CategoryPredictor.DELTA_GRID[g], c.cvCorrect[g], CategoryPredictor.train(c.xs, c.labels, c.categories, c.dataPoints, CategoryPredictor.DELTA_GRID[g]).activeDataPoints());

    // ---- eta squared per spoke (positions of the labelled programs)
    int p = c.dataPoints.length; double[] eta = new double[p];
    for (int j = 0; j < p; j++) {
      double sum = 0; int cnt = 0; double[] ks = new double[K]; int[] kn = new int[K];
      for (int r = 0; r < n; r++) { double v = c.xs.get(r)[j]; if (Double.isNaN(v)) continue; sum += v; cnt++; int k = c.categories.indexOf(c.labels.get(r)); ks[k] += v; kn[k]++; }
      double mean = sum / cnt, sst = 0, ssb = 0;
      for (int r = 0; r < n; r++) { double v = c.xs.get(r)[j]; if (Double.isNaN(v)) continue; sst += (v-mean)*(v-mean); }
      for (int k = 0; k < K; k++) if (kn[k] > 0) ssb += kn[k] * Math.pow(ks[k]/kn[k] - mean, 2);
      eta[j] = sst == 0 ? 0 : ssb / sst;
      AnalysisDataPoints.DataPoint d = AnalysisDataPoints.ALL.get(c.dataPoints[j]);
      out.printf("ETA %d %.4f %s | %s | defined %d%n", j+1, eta[j], d.getGroup(), d.getName(), cnt);
    }
    out.printf("ETA chance (K-1)/(N-1) = %.4f%n", (K-1)/(double)(n-1));

    // ---- normalisation: clipping and spread range
    CategoryPredictor.Model full = c.full;
    int clipped = 0, vals = 0; double smin = 9, smax = 0;
    for (int r = 0; r < n; r++) for (int j = 0; j < p; j++) { double v = c.xs.get(r)[j]; if (Double.isNaN(v)) continue; vals++; if (v <= 0 || v >= 1) clipped++; }
    for (int j = 0; j < p; j++) { smin = Math.min(smin, full.scale[j]); smax = Math.max(smax, full.scale[j]); }
    out.printf("NORM single-program values at centre or rim %d/%d = %.3f ; spread s_j+s0 range %.3f-%.3f ; s0 %.4f%n", clipped, vals, clipped/(double)vals, smin, smax, full.s0);
    // category-average values at the clip
    int cc = 0, cv = 0; for (int k = 0; k < K; k++) for (int j = 0; j < p; j++) { double s = 0; int m2 = 0; for (int r = 0; r < n; r++) if (c.labels.get(r).equals(c.categories.get(k)) && !Double.isNaN(c.xs.get(r)[j])) { s += c.xs.get(r)[j]; m2++; } if (m2 == 0) continue; double v = s/m2; cv++; if (v <= 0 || v >= 1) cc++; }
    out.printf("NORM category-average values at centre or rim %d/%d = %.3f%n", cc, cv, cc/(double)cv);

    // ---- example: Space Invaders, held out
    for (CategoryProfiler.Program q : c.labelled) if (q.path.endsWith("Space Invaders.txt")) {
      CategoryPredictor.Result res = CategoryPredictor.predict(q.scalars, corpus.resolve(q.path), corpus);
      StringBuilder sb = new StringBuilder("EXAMPLE Space Invaders: ");
      for (int i = 0; i < res.ranking.length; i++) { int k = res.ranking[i]; sb.append(String.format("%s %.1f%% d=%.1f; ", res.categories.get(k), 100*res.probability[k], res.score[k])); }
      out.println(sb); out.println("EXAMPLE held out: " + res.heldOutListing + ", training programs " + res.trainingPrograms);
      int g = res.categories.indexOf("Games");
      // pull toward Games: other categories' mean contribution minus Games' contribution
      List<double[]> pulls = new ArrayList<>();
      for (int j = 0; j < p; j++) { double o = 0; for (int k = 0; k < K; k++) if (k != g) o += res.contribution[k][j]; o /= (K-1); pulls.add(new double[]{j+1, o - res.contribution[g][j], res.contribution[g][j], res.position[j]}); }
      pulls.sort((x,y) -> Double.compare(y[1], x[1]));
      for (int i = 0; i < 6; i++) out.printf("EXAMPLE pull spoke %d: %+.2f (games penalty %.2f, position %.2f)%n", (int)pulls.get(i)[0], pulls.get(i)[1], pulls.get(i)[2], pulls.get(i)[3]);
      for (int i = p-4; i < p; i++) out.printf("EXAMPLE push spoke %d: %+.2f (games penalty %.2f, position %.2f)%n", (int)pulls.get(i)[0], pulls.get(i)[1], pulls.get(i)[2], pulls.get(i)[3]);
      out.printf("EXAMPLE metrics lines %d tokens %d dataTokens %d remarks %d gosubTargets %s%n", q.metrics.lineNumbers.size(), q.metrics.totalTokens, q.metrics.dataPayloadTokens, q.metrics.remarkCount, q.metrics.subroutineTargets);
    }

    // ---- test sets, full model
    for (String set : new String[] {"New BASIC Programs", "New BASIC Programs (other sources)"}) {
      Path dir = proj.resolve(set);
      List<Path> files; try (Stream<Path> s = Files.walk(dir)) { files = s.filter(f -> f.toString().endsWith(".txt")).sorted().collect(Collectors.toList()); }
      int ok = 0, ok3 = 0, tot = 0, lexClean = 0, lexErr = 0, parsed = 0; Map<String,int[]> pc = new TreeMap<>();
      PrintWriter tcsv = new PrintWriter(new FileWriter(a[1].replace(".csv", "_" + (set.contains("other") ? "other" : "64er") + ".csv")));
      tcsv.println("file,category,predicted,probability,true_rank");
      for (Path f : files) {
        String folder = dir.relativize(f).getName(0).toString(); if (!c.categories.contains(folder)) continue;
        Lexer lx = new Lexer(); Path xml = Files.createTempFile("rs", ".xml"); lx.analyze(f.toString(), xml.toString()); int le = lx.getLexicalErrors().size(); Files.deleteIfExists(xml);
        if (le == 0) lexClean++; lexErr += le;
        AnalysisMetrics am = CategoryProfiler.analyzeFile(f); if (am != null) parsed++;
        CategoryProfiler.Program q = new CategoryProfiler.Program(f.getFileName().toString(), am);
        double[] sc = c.full.scores(CategoryPredictor.positions(q.scalars, c.scales, c.dataPoints)); int[] order = CategoryPredictor.ranking(sc); double[] pr = CategoryPredictor.probabilities(sc);
        int truth = c.categories.indexOf(folder); tot++; int tr = 0; for (int i = 0; i < order.length; i++) if (order[i]==truth) tr = i;
        if (tr == 0) ok++; if (tr < 3) ok3++;
        int[] t = pc.computeIfAbsent(folder, x -> new int[2]); t[1]++; if (tr == 0) t[0]++;
        tcsv.printf("\"%s\",%s,%s,%.4f,%d%n", dir.relativize(f), folder, c.categories.get(order[0]), pr[order[0]], tr+1);
      }
      tcsv.close();
      out.printf("TEST %s: %d/%d top1 (wilson %.3f-%.3f), top3 %d/%d; lexer-clean %d/%d (errors %d); per category %s%n", set, ok, tot, wilsonLo(ok,tot), wilsonHi(ok,tot), ok3, tot, lexClean, tot, lexErr,
          pc.entrySet().stream().map(e -> e.getKey()+" "+e.getValue()[0]+"/"+e.getValue()[1]).collect(Collectors.joining(", ")));
    }
    // ---- lexer over the corpus
    int clean = 0, errs = 0, files = 0;
    for (CategoryProfiler.Program q : all) { Path f = corpus.resolve(q.path); Lexer lx = new Lexer(); Path xml = Files.createTempFile("rs", ".xml"); lx.analyze(f.toString(), xml.toString()); int le = lx.getLexicalErrors().size(); Files.deleteIfExists(xml); files++; if (le == 0) clean++; errs += le; }
    out.printf("LEXER corpus: %d/%d files without lexical errors, %d errors in total%n", clean, files, errs);
    int syn = 0, synFiles = 0; for (CategoryProfiler.Program q : all) { if (q.metrics.syntaxErrorCount > 0) synFiles++; syn += q.metrics.syntaxErrorCount; }
    out.printf("PARSER corpus: %d files with syntax errors, %d syntax errors in total%n", synFiles, syn);
    // ---- analysis time per program
    long ta = System.nanoTime(); int cntA = 0; for (CategoryProfiler.Program q : all) { if (cntA >= 40) break; CategoryProfiler.analyzeFile(corpus.resolve(q.path)); cntA++; }
    out.printf("TIME analyse one program: %.0f ms on average (first %d)%n", (System.nanoTime()-ta)/1e6/cntA, cntA);
  }
}
