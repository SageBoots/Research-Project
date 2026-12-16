public final class Features
{
    /** The category profiler and the predicted type (off for now). */
    public static final boolean PROFILER = Boolean.parseBoolean(System.getProperty("c64.profiler", "false"));

    private Features() {}
}
