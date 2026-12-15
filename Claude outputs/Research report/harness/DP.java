public class DP { public static void main(String[] a) {
  int i=0; for (AnalysisDataPoints.DataPoint d : AnalysisDataPoints.ALL) { i++; System.out.println(i+"\t"+d.getGroup()+"\t"+(d.isDistribution()?"dist":"scalar")+"\t"+d.getName()); }
}}
