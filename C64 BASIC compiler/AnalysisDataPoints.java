import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AnalysisDataPoints
 * ------------------
 * The analyzer data points shared by GameProfiler (category profiles) and RadarChart (the
 * spokes of a radar chart). Every entry is a value BasicAnalyzer extracts into
 * AnalysisMetrics, tagged with the AnalysisConfig flag that enables it. Counts are divided
 * by the analyzer's own token total or line count so long and short listings compare.
 *
 * Most entries are scalars. The four frequency maps (command frequencies, comment and
 * string word dictionaries, variable letter preference) are distributions: GameProfiler
 * compares them as a whole against a category, and they have no single value to plot.
 */
public class AnalysisDataPoints
{
    public interface Metric { double of(AnalysisMetrics m); }
    public interface Flag { boolean of(AnalysisMetrics m); }
    public interface Frequencies { Map<?, Integer> of(AnalysisMetrics m); }

    public static final class DataPoint
    {
        final String group;           // AnalysisConfig field that enables the data point
        final String name;
        final Metric metric;          // scalar data point (NaN = not applicable), or
        final Frequencies frequencies;// a frequency map compared as a whole distribution

        DataPoint(String group, String name, Metric metric, Frequencies frequencies)
        {
            this.group = group;
            this.name = name;
            this.metric = metric;
            this.frequencies = frequencies;
        }

        public String getGroup() { return group; }
        public String getName() { return name; }
        public boolean isDistribution() { return frequencies != null; }
    }

    /** Every data point, in report order. */
    public static final List<DataPoint> ALL = Collections.unmodifiableList(buildDataPoints());

    private AnalysisDataPoints() {}

    private static List<DataPoint> buildDataPoints()
    {
        List<DataPoint> f = new ArrayList<>();

        f.add(scalar("lineIntervals", "Standard line-number interval", m -> m.standardInterval));
        f.add(scalar("lineIntervals", "Line-sequence deviations per gap", m -> ratio(m.intervalDeviations, m.intervalCount)));

        f.add(scalar("commandClassification", "Universal commands per token", m -> ratio(m.universalCommandCount, m.totalTokens)));
        f.add(scalar("commandClassification", "Machine-specific commands per token", m -> ratio(m.machineSpecificCommandCount, m.totalTokens)));
        f.add(scalar("commandClassification", "Machine-specific share of classified commands",
                m -> ratio(m.machineSpecificCommandCount, m.universalCommandCount + m.machineSpecificCommandCount)));
        f.add(distribution("commandClassification", "Command frequency map", m -> m.commandFrequencies));

        f.add(scalar("controlFlowMetrics", "Loop body length (avg statements)",
                m -> m.controlFlowParsed && m.loopCount > 0 ? m.averageLoopBodyLength : Double.NaN));
        f.add(scalar("controlFlowMetrics", "Loop nesting depth (avg)",
                m -> m.controlFlowParsed && m.loopCount > 0 ? m.averageNestingDepth : Double.NaN));
        f.add(scalar("controlFlowMetrics", "Branching width (avg per IF-chain)",
                m -> m.controlFlowParsed && m.branchCount > 0 ? m.averageBranchingWidth : Double.NaN));
        f.add(scalar("controlFlowMetrics", "Jump distance (avg lines)",
                m -> m.controlFlowParsed && m.jumpCount > 0 ? m.averageJumpDistance : Double.NaN));
        f.add(scalar("controlFlowMetrics", "Loops per line",
                m -> m.controlFlowParsed ? ratio(m.loopCount, lines(m)) : Double.NaN));
        f.add(scalar("controlFlowMetrics", "IF-chains per line",
                m -> m.controlFlowParsed ? ratio(m.branchCount, lines(m)) : Double.NaN));
        f.add(scalar("controlFlowMetrics", "Jump targets per line",
                m -> m.controlFlowParsed ? ratio(m.jumpCount, lines(m)) : Double.NaN));

        for (String op : AnalysisMetrics.ARITHMETIC_OPERATORS)
            f.add(scalar("arithmeticOperators", "Operator '" + op + "' relative frequency", m -> m.relativeOperatorFrequency(op)));

        f.add(scalar("numericConstants", "Relative constant frequency", AnalysisMetrics::relativeConstantFrequency));
        f.add(scalar("numericConstants", "Fractional share of constants", m -> ratio(m.floatConstantCount, m.constantCount)));
        f.add(scalar("numericConstants", "Negative share of constants", m -> ratio(m.negativeConstantCount, m.constantCount)));

        f.add(scalar("errorsAndComments", "Duplicate line-number errors per line", m -> ratio(m.syntaxErrorCount, lines(m))));
        f.add(scalar("errorsAndComments", "Average comment length",
                m -> m.remarkCount > 0 ? m.averageCommentLength() : Double.NaN));
        f.add(distribution("errorsAndComments", "Comment word dictionary", m -> m.commentWordFrequencies));

        f.add(scalar("layoutAndSpacing", "Spaces per token", m -> ratio(m.totalSpaces, m.totalTokens)));
        f.add(scalar("layoutAndSpacing", "Long blank sequences per line", m -> ratio(m.longBlankSequences, lines(m))));
        f.add(scalar("layoutAndSpacing", "Tabs per line", m -> ratio(m.tabCount, lines(m))));
        f.add(scalar("layoutAndSpacing", "Indented lines per line", m -> ratio(m.indentedLineCount, lines(m))));
        f.add(scalar("layoutAndSpacing", "Padded share of operators",
                m -> ratio(m.spacedOperatorCount, m.spacedOperatorCount + m.compactOperatorCount)));

        f.add(scalar("variableMetrics", "Variable instances per token", m -> ratio(m.variableInstances, m.totalTokens)));
        f.add(scalar("variableMetrics", "String share of variable instances", m -> ratio(m.stringVariableInstances, m.variableInstances)));
        f.add(scalar("variableMetrics", "Distinct names per variable instance", m -> ratio(m.distinctVariables.size(), m.variableInstances)));
        f.add(scalar("variableMetrics", "String share of distinct names",
                m -> ratio(m.distinctStringVariables.size(), m.distinctVariables.size())));
        f.add(distribution("variableMetrics", "Variable letter preference", m -> m.variableLetterPreference));

        f.add(scalar("stringLiterals", "Relative string frequency", AnalysisMetrics::relativeStringFrequency));
        f.add(scalar("stringLiterals", "Average string length",
                m -> m.stringLiteralCount > 0 ? m.averageStringLength() : Double.NaN));
        f.add(scalar("stringLiterals", "Shortest string length",
                m -> m.stringLiteralCount > 0 ? m.shortestStringLength : Double.NaN));
        f.add(scalar("stringLiterals", "Longest string length",
                m -> m.stringLiteralCount > 0 ? m.longestStringLength : Double.NaN));
        f.add(distribution("stringLiterals", "String word dictionary", m -> m.stringWordFrequencies));

        f.add(scalar("petsciiGraphics", "PETSCII graphics frequency", AnalysisMetrics::petsciiFrequency));

        f.add(scalar("documentation", "Remarks per line", m -> ratio(m.remarkCount, lines(m))));

        f.add(scalar("ioDeviceTracking", "I/O device commands per token", m -> ratio(m.ioCommandCount, m.totalTokens)));
        f.add(scalar("codeDensity", "':' delimiters per line", m -> ratio(m.colonCount, lines(m))));
        f.add(scalar("dataPayloadVolume", "DATA payload share of tokens", m -> ratio(m.dataPayloadTokens, m.totalTokens)));
        f.add(scalar("dataPayloadVolume", "Numeric share of DATA payload", m -> ratio(m.dataPayloadNumerics, m.dataPayloadTokens)));
        f.add(scalar("subroutineMapping", "Distinct GOSUB targets per line", m -> ratio(m.subroutineTargets.size(), lines(m))));
        f.add(scalar("memoryManipulation", "POKE/PEEK/SYS arguments per token", m -> ratio(m.memoryArguments.size(), m.totalTokens)));

        f.add(scalar("interruptHijacking", "Interrupt vectors referenced", m -> m.interruptVectorAddresses.size()));
        f.add(scalar("pointerRelocation", "Zero-page pointers referenced", m -> m.zeroPageAddresses.size()));
        f.add(scalar("vicDisplayMapping", "VIC-II addresses referenced", m -> m.vicAddresses.size()));
        f.add(flag("hexDataParsing", "Hexadecimal string parsing", m -> m.hexParsingDetected));
        f.add(flag("bcdConversion", "BCD conversion", m -> m.bcdDetected));
        f.add(flag("selfDestructWipe", "Self-destruct memory wipe", m -> m.selfDestructDetected));
        f.add(flag("naturalLanguageInversion", "Perspective inversion (I/YOU/MY/YOUR strings)", m -> m.perspectiveDetected));
        f.add(flag("sentinelArrayScanning", "Sentinel pre-scan before DIM", m -> m.sentinelDetected));
        f.add(flag("soundTeletypeText", "Sound-synchronised teletype", m -> m.teletypeDetected));
        f.add(flag("matrixPerimeterOffsets", "Matrix perimeter offsets (39/40/41)", m -> m.matrixOffsetsDetected));
        f.add(flag("restoreRunChaining", "RESTORE:RUN chaining", m -> m.restoreRunDetected));
        f.add(flag("sidSynthesis", "SID register access", m -> m.sidDetected));
        f.add(flag("ciaClockSync", "CIA register access", m -> m.ciaDetected));
        f.add(flag("checksumDataLoading", "Checksum DATA loading", m -> m.checksumDetected));
        f.add(flag("lineBreakBuffer", "Line-break buffer (MID$)", m -> m.lineBreakDetected));
        f.add(flag("userportInterfacing", "Userport access", m -> m.userportDetected));

        return f;
    }

    private static DataPoint scalar(String group, String name, Metric metric)
    {
        return new DataPoint(group, name, metric, null);
    }

    private static DataPoint flag(String group, String name, Flag flag)
    {
        return new DataPoint(group, name, m -> flag.of(m) ? 1.0 : 0.0, null);
    }

    private static DataPoint distribution(String group, String name, Frequencies frequencies)
    {
        return new DataPoint(group, name, null, frequencies);
    }

    private static double ratio(double numerator, double denominator)
    {
        return denominator == 0 ? Double.NaN : numerator / denominator;
    }

    /** Program lines as the analyzer counts them: defined line numbers (lineIntervals). */
    private static int lines(AnalysisMetrics m)
    {
        return m.lineNumbers.size();
    }

    /** An AnalysisConfig with every flag enabled, found by reflection so new flags are included. */
    public static AnalysisConfig fullConfig()
    {
        AnalysisConfig c = new AnalysisConfig();
        for (Field fld : AnalysisConfig.class.getFields())
        {
            if (fld.getType() != boolean.class || Modifier.isStatic(fld.getModifiers())) continue;
            try { fld.setBoolean(c, true); } catch (IllegalAccessException ignored) {}
        }
        return c;
    }

    /** AnalysisConfig flags that no data point uses (should be empty). */
    public static List<String> uncoveredConfigFlags()
    {
        Set<String> used = ALL.stream().map(ft -> ft.group).collect(Collectors.toSet());
        List<String> missing = new ArrayList<>();
        for (Field fld : AnalysisConfig.class.getFields())
            if (fld.getType() == boolean.class && !Modifier.isStatic(fld.getModifiers()) && !used.contains(fld.getName()))
                missing.add(fld.getName());
        return missing;
    }


    /** True when the AnalysisConfig flag named group is switched on in config. */
    public static boolean isEnabled(AnalysisConfig config, String group)
    {
        try
        {
            Field fld = AnalysisConfig.class.getField(group);
            return fld.getType() == boolean.class && fld.getBoolean(config);
        }
        catch (ReflectiveOperationException e)
        {
            return false;
        }
    }
}
