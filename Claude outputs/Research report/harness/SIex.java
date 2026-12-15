import java.nio.file.*;
public class SIex { public static void main(String[] a) throws Exception {
  System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
  Path corpus = CategoryProfiler.defaultCorpusDirectory().toAbsolutePath().normalize();
  CategoryPredictor.Corpus c = CategoryPredictor.corpus(corpus);
  for (CategoryProfiler.Program q : c.labelled) if (q.path.endsWith("Space Invaders.txt")) {
    CategoryPredictor.Result r = CategoryPredictor.predict(q.scalars, corpus.resolve(q.path), corpus);
    for (int i = 0; i < r.ranking.length; i++) { int k = r.ranking[i]; double s = 0; for (double v : r.contribution[k]) s += v;
      System.out.printf("%s %.2f%% sum=%.2f%n", r.categories.get(k), 100*r.probability[k], s); }
    int g = r.categories.indexOf("Games"), f = r.categories.indexOf("Floppy");
    System.out.printf("SID spoke 56: position %.3f, games centroid %.3f, floppy centroid %.3f, games pen %.2f floppy pen %.2f, scale %.3f%n", r.position[55], r.centroid[g][55], r.centroid[f][55], r.contribution[g][55], r.contribution[f][55], r.scale[55]);
    int cnt=0; for (int j=0;j<60;j++) if (r.contribution[g][j] < r.contribution[r.ranking[1]][j]) cnt++;
    System.out.println("spokes where Games closer than Graphic: "+cnt);
  }
}}
