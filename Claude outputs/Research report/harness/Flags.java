import java.util.*;
public class Flags {
  public static void main(String[] a) throws Exception {
    System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
    List<CategoryProfiler.Program> all = CategoryProfiler.corpusFor(CategoryProfiler.defaultCorpusDirectory());
    int[] spokes = {39,45,46,47,51,56,57,60};
    Map<String,int[]> cnt = new TreeMap<>(); Map<String,Integer> n = new TreeMap<>();
    for (CategoryProfiler.Program p : all) { if (!p.isLabelled()) continue;
      n.merge(p.category,1,Integer::sum); int[] c = cnt.computeIfAbsent(p.category,k->new int[spokes.length]);
      for (int i=0;i<spokes.length;i++){ double v=p.scalars[CategoryPredictor.scalarDataPoints()[spokes[i]-1]]; if(!Double.isNaN(v)&&v>0) c[i]++; } }
    System.out.println("category n "+Arrays.toString(spokes)+" (programs with value>0)");
    for (String k: cnt.keySet()) System.out.println(k+" "+n.get(k)+" "+Arrays.toString(cnt.get(k)));
  }
}
