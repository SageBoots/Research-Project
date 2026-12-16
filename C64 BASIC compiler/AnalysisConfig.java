public class AnalysisConfig {
    public boolean lineIntervals = false;
    public boolean commandClassification = false;
    public boolean arithmeticOperators = false;
    public boolean numericConstants = false;
    public boolean errorsAndComments = false;
    public boolean layoutAndSpacing = false;
    public boolean variableMetrics = false;
    public boolean stringLiterals = false;
    public boolean petsciiGraphics = false;
    public boolean documentation = false;
    public boolean ioDeviceTracking = false;
    public boolean codeDensity = false;
    public boolean dataPayloadVolume = false;
    public boolean subroutineMapping = false;
    public boolean memoryManipulation = false;

    // Parser-derived structural metrics (Loop Body Length, Nesting Depth, Branching
    // Width, Jump Distance) -- the four "Code Structure and Control Flow" PDF metrics
    // that need actual parsing rather than a flat token-frequency count.
    public boolean controlFlowMetrics = false;

    // Advanced Behavioral & Architectural Checks
    public boolean interruptHijacking = false;
    public boolean pointerRelocation = false;
    public boolean vicDisplayMapping = false;
    public boolean hexDataParsing = false;
    public boolean bcdConversion = false;
    public boolean selfDestructWipe = false;
    public boolean naturalLanguageInversion = false;
    public boolean sentinelArrayScanning = false;
    public boolean soundTeletypeText = false;
    public boolean matrixPerimeterOffsets = false;
    public boolean restoreRunChaining = false;
    public boolean sidSynthesis = false;
    public boolean ciaClockSync = false;
    public boolean checksumDataLoading = false;
    public boolean lineBreakBuffer = false;
    public boolean userportInterfacing = false;
}