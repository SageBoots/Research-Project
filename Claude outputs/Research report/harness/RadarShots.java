import java.nio.file.*; import java.util.*; import java.awt.image.BufferedImage; import javax.imageio.ImageIO; import java.io.File;
public class RadarShots {
  static AnalysisConfig all() throws Exception { AnalysisConfig c = new AnalysisConfig(); for (java.lang.reflect.Field f : c.getClass().getFields()) if (f.getType() == boolean.class) f.setBoolean(c, true); return c; }
  static void shot(RadarChart.Request r, boolean norm, String out) throws Exception {
    Path corpus = CategoryProfiler.defaultCorpusDirectory();
    RadarChart chart = RadarChart.build(r, corpus);
    RadarChartPanel p = new RadarChartPanel();
    p.setSize(1400, 1000);
    p.setChart(chart, all());
    p.setNormalised(norm);
    BufferedImage img = p.renderImage();
    ImageIO.write(img, "png", new File(out));
    System.out.println(out + " " + img.getWidth() + "x" + img.getHeight());
  }
  public static void main(String[] a) throws Exception {
    System.setProperty("java.awt.headless", "true");
    List<String> cats = Arrays.asList("Application","Floppy","Games","Graphic","Hardware","Music","Printer","Programming","Utility");
    shot(new RadarChart.Request().categories(cats).layout(RadarChart.Layout.OVERLAY), false, a[0] + "/radar_categories_overlay.png");
    shot(new RadarChart.Request().categories(cats).layout(RadarChart.Layout.SIDE_BY_SIDE), false, a[0] + "/radar_categories_side.png");
    Path si = CategoryProfiler.defaultCorpusDirectory().resolve("Games/Space Invaders.txt").toAbsolutePath().normalize();
    shot(new RadarChart.Request().files(Collections.singletonList(si)).categories(Collections.singletonList("Games")).layout(RadarChart.Layout.OVERLAY), false, a[0] + "/radar_si_games.png");
    shot(new RadarChart.Request().files(Collections.singletonList(si)).categories(Collections.singletonList("Games")).layout(RadarChart.Layout.OVERLAY), true, a[0] + "/radar_si_games_norm.png");
    System.exit(0);
  }
}
