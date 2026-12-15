import java.nio.file.*; import java.util.*;
public class Authors {
  public static void main(String[] a) throws Exception {
    System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
    Path corpus = CategoryProfiler.defaultCorpusDirectory();
    Map<String, List<String>> m = RadarChart.corpusAuthors(corpus);
    List<CategoryProfiler.Program> all = CategoryProfiler.corpusFor(corpus);
    Map<String,String> listingOf = new HashMap<>(), catOf = new HashMap<>();
    for (CategoryProfiler.Program p : all) if (p.isLabelled()) { listingOf.put(p.path.toString(), p.listing); catOf.put(p.path.toString(), p.category); }
    int authors=0, multiFile=0, multiListing=0, credited=0; Set<String> creditedFiles=new HashSet<>();
    for (Map.Entry<String,List<String>> e : m.entrySet()) {
      Set<String> listings = new TreeSet<>(), cats = new TreeSet<>(); int files=0;
      for (String f : e.getValue()) { if (!listingOf.containsKey(f)) continue; files++; creditedFiles.add(f); listings.add(listingOf.get(f)); cats.add(catOf.get(f)); }
      if (files==0) continue; authors++; System.out.print(e.getKey()+" ("+files+"); ");
      if (files>1) multiFile++; if (listings.size()>1) { multiListing++; System.out.println(e.getKey()+" files="+files+" listings="+listings.size()+" cats="+cats); }
    }
    System.out.println("labelled-credited authors "+authors+" multiFile "+multiFile+" multiListing "+multiListing+" creditedFiles "+creditedFiles.size()+" all authors in map "+m.size());
  }
}
