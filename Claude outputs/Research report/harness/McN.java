import java.nio.file.*; import java.util.*;
public class McN {
  public static void main(String[] a) throws Exception {
    System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
    CategoryPredictor.Corpus c = CategoryPredictor.corpus(CategoryProfiler.defaultCorpusDirectory());
    int n = c.xs.size();
    boolean[] nsc = new boolean[n], knn5 = new boolean[n], knn1 = new boolean[n];
    Map<String, CategoryPredictor.Model> models = new HashMap<>();
    for (int r = 0; r < n; r++) {
      CategoryPredictor.Model m = models.computeIfAbsent(c.listings.get(r), l -> c.trainWithout(l, c.delta));
      int best = CategoryPredictor.ranking(m.scores(c.xs.get(r)))[0];
      nsc[r] = c.categories.get(best).equals(c.labels.get(r));
      for (int kn : new int[]{1,5}) {
        double[] x = c.xs.get(r); List<double[]> dist = new ArrayList<>();
        for (int q = 0; q < n; q++) {
          if (c.listings.get(q).equals(c.listings.get(r))) continue;
          double t = 0; int used = 0;
          for (int j = 0; j < x.length; j++) { double u = x[j], v = c.xs.get(q)[j]; if (Double.isNaN(u)||Double.isNaN(v)) continue; double z=(u-v)/m.scale[j]; t+=z*z; used++; }
          dist.add(new double[]{used==0?Double.MAX_VALUE:t*x.length/used, q});
        }
        dist.sort(Comparator.comparingDouble(d -> d[0]));
        Map<String, Double> votes = new HashMap<>();
        for (int i = 0; i < Math.min(kn, dist.size()); i++) votes.merge(c.labels.get((int) dist.get(i)[1]), 1.0 + 1e-6*(kn-i), Double::sum);
        String b = Collections.max(votes.entrySet(), Map.Entry.comparingByValue()).getKey();
        if (kn==1) knn1[r] = b.equals(c.labels.get(r)); else knn5[r] = b.equals(c.labels.get(r));
      }
    }
    report("5-NN", nsc, knn5); report("1-NN", nsc, knn1);
  }
  static void report(String name, boolean[] a, boolean[] b) {
    int ca=0, cb=0, onlyA=0, onlyB=0;
    for (int i=0;i<a.length;i++){ if(a[i])ca++; if(b[i])cb++; if(a[i]&&!b[i])onlyA++; if(!a[i]&&b[i])onlyB++; }
    int m = onlyA+onlyB, k = Math.min(onlyA,onlyB);
    double p=0; for (int i=0;i<=k;i++) p+=Math.exp(lc(m,i)-m*Math.log(2)); p=Math.min(1,2*p);
    System.out.printf("%s: NSC %d, other %d, only NSC %d, only other %d, exact McNemar two-sided p=%.4f%n", name, ca, cb, onlyA, onlyB, p);
  }
  static double lc(int n,int k){ double s=0; for(int i=1;i<=k;i++) s+=Math.log(n-k+i)-Math.log(i); return s; }
}
