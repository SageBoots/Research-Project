/**
 * Features
 * --------
 * Switches for features that are parked for now. Their code is still in the project; while a
 * switch is off the feature is simply left out of the analyzer.
 *
 * PROFILER -- the category profiler and the predicted type:
 *   - the Determine Program Type button and menu item, and the Profiler Results tab;
 *   - the CATEGORY PROFILES block at the top of the Analysis tab;
 *   - the radar chart's predicted-type cards and panel strips, and its "Show predicted type"
 *     option (the predicted category's average shape);
 *   - the command-line reports (java CategoryProfiler / java GameProfiler, which write
 *     category_profiles.md and category_classification.csv).
 *
 * To bring them back, change "false" to "true" below and recompile, or start the analyzer
 * with the JVM option -Dc64.profiler=true. The radar chart's Categories... option is a plain
 * average of a corpus folder's programs and stays on either way.
 */
public final class Features
{
    /** The category profiler and the predicted type (off for now). */
    public static final boolean PROFILER = Boolean.parseBoolean(System.getProperty("c64.profiler", "false"));

    private Features() {}
}
