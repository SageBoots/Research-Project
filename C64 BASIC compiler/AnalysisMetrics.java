import java.util.*;

/**
 * AnalysisMetrics
 * ---------------
 * Every data point BasicAnalyzer extracts from a token stream, as plain values rather
 * than formatted report text. Fields are grouped by the AnalysisConfig flag that
 * enables them; a field whose flag was off when the metrics were computed keeps its
 * default (zero / empty) value.
 *
 * BasicAnalyzer.generateReport() formats these values into the text report, and
 * GameProfiler builds its category profiles from exactly the same values, so the
 * profiler can only ever use data points the analyzer actually searches for.
 */
public class AnalysisMetrics
{
    /** Every TOK element in the stream (always counted, regardless of config). */
    public int totalTokens;

    // --- lineIntervals ---------------------------------------------------------------
    /** Line numbers in the order they are defined (duplicates excluded). */
    public final List<Integer> lineNumbers = new ArrayList<>();
    /** Most common positive gap between consecutive line numbers (ties prefer 10). */
    public int standardInterval;
    /** Number of positive gaps between consecutive line numbers. */
    public int intervalCount;
    /** Number of positive gaps that differ from the standard interval. */
    public int intervalDeviations;

    // --- commandClassification -------------------------------------------------------
    public int universalCommandCount;
    public int machineSpecificCommandCount;
    public final Map<String, Integer> commandFrequencies = new TreeMap<>();

    // --- controlFlowMetrics (Parser-derived) -----------------------------------------
    /** True when the Parser ran over the token stream without a SyntaxError/failure. */
    public boolean controlFlowParsed;
    /** Pre-formatted failure line for the report when controlFlowParsed is false. */
    public String controlFlowFailure;
    public int loopCount;
    public int branchCount;
    public int jumpCount;
    public double averageLoopBodyLength;
    public double averageNestingDepth;
    public double averageBranchingWidth;
    public double averageJumpDistance;
    /** Syntax errors the Parser recovered from (each skipped the rest of its line). */
    public final List<String> controlFlowSyntaxErrors = new ArrayList<>();

    // --- arithmeticOperators ---------------------------------------------------------
    /** The operators the analyzer searches for, in the order the report lists them. */
    public static final Set<String> ARITHMETIC_OPERATORS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("+", "-", "*", "/", "^", "=")));
    public final Map<String, Integer> operatorFrequencies = new TreeMap<>();

    // --- numericConstants ------------------------------------------------------------
    public int constantCount;
    public int integerConstantCount;
    public int floatConstantCount;
    public int positiveConstantCount;
    public int negativeConstantCount;

    // --- errorsAndComments (remarkCount is also fed by commandClassification) --------
    public int syntaxErrorCount;
    public final List<String> syntaxErrorTypes = new ArrayList<>();
    public int remarkCount;
    public int totalCommentLength;
    public final Map<String, Integer> commentWordFrequencies = new TreeMap<>();

    // --- layoutAndSpacing ------------------------------------------------------------
    public int totalSpaces;
    public int longBlankSequences;
    public int tabCount;
    public int indentedLineCount;
    public int spacedOperatorCount;
    public int compactOperatorCount;

    // --- variableMetrics -------------------------------------------------------------
    public int variableInstances;
    public int numericVariableInstances;
    public int stringVariableInstances;
    public final Set<String> distinctVariables = new HashSet<>();
    public final Set<String> distinctNumericVariables = new HashSet<>();
    public final Set<String> distinctStringVariables = new HashSet<>();
    public final Map<Character, Integer> variableLetterPreference = new TreeMap<>();

    // --- stringLiterals --------------------------------------------------------------
    public int stringLiteralCount;
    /** Shortest string content length; 0 when there are no string literals. */
    public int shortestStringLength;
    public int longestStringLength;
    public int totalStringLength;
    public final Map<String, Integer> stringWordFrequencies = new TreeMap<>();

    // --- petsciiGraphics -------------------------------------------------------------
    public int charactersScanned;
    public int petsciiGraphicsCount;

    // --- documentation: reported from remarkCount ------------------------------------

    // --- ioDeviceTracking / codeDensity / dataPayloadVolume / subroutineMapping /
    //     memoryManipulation --------------------------------------------------------
    public int ioCommandCount;
    public int colonCount;
    public int dataPayloadTokens;
    public int dataPayloadNumerics;
    public final Set<Integer> subroutineTargets = new HashSet<>();
    public final List<Integer> memoryArguments = new ArrayList<>();

    // --- extended architectural & behavioural checks ---------------------------------
    public final Set<Integer> interruptVectorAddresses = new LinkedHashSet<>();
    public final Set<Integer> zeroPageAddresses = new LinkedHashSet<>();
    public final Set<Integer> vicAddresses = new LinkedHashSet<>();
    public boolean hexParsingDetected;
    public boolean bcdDetected;
    public boolean selfDestructDetected;
    public boolean perspectiveDetected;
    public boolean sentinelDetected;
    public boolean teletypeDetected;
    public boolean matrixOffsetsDetected;
    public boolean restoreRunDetected;
    public boolean sidDetected;
    public boolean ciaDetected;
    public boolean checksumDetected;
    public boolean lineBreakDetected;
    public boolean userportDetected;

    // --- derived values the report prints --------------------------------------------
    public double relativeStringFrequency()
    {
        return totalTokens > 0 ? (double) stringLiteralCount / totalTokens : 0.0;
    }

    public double averageStringLength()
    {
        return stringLiteralCount > 0 ? (double) totalStringLength / stringLiteralCount : 0.0;
    }

    public double relativeConstantFrequency()
    {
        return totalTokens > 0 ? (double) constantCount / totalTokens : 0.0;
    }

    public double relativeOperatorFrequency(String op)
    {
        return totalTokens > 0 ? (double) operatorFrequencies.getOrDefault(op, 0) / totalTokens : 0.0;
    }

    public double averageCommentLength()
    {
        return remarkCount > 0 ? (double) totalCommentLength / remarkCount : 0.0;
    }

    public double petsciiFrequency()
    {
        return charactersScanned > 0 ? (double) petsciiGraphicsCount / charactersScanned : 0.0;
    }
}
