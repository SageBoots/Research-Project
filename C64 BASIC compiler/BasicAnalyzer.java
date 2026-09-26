import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.File;
import java.util.*;
import java.util.regex.*;

public class BasicAnalyzer
{
    /** Source file the layout/spacing checks read when no explicit path is given. */
    public static final String DEFAULT_SOURCE_FILE = "basic_program.txt";

    public static void main(String[] args)
    {
        try
        {
            System.out.println(
                generateReport("output.xml", new AnalysisConfig()));
        }
        catch(Exception e)
        {
            e.printStackTrace();
        }
    }

    public static String generateReport(String xmlFile) {
        return generateReport(xmlFile, new AnalysisConfig());
    }

    public static String generateReport(String xmlFile, AnalysisConfig config)
    {
        return generateReport(xmlFile, DEFAULT_SOURCE_FILE, config);
    }

    public static String generateReport(String xmlFile, String sourceFile, AnalysisConfig config)
    {
        try
        {
            return formatReport(analyze(xmlFile, sourceFile, config), config);
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return xmlFile;
    }

    /** Extracts every data point enabled in config from the token-stream XML. */
    public static AnalysisMetrics analyze(String xmlFile, AnalysisConfig config) throws Exception
    {
        return analyze(xmlFile, DEFAULT_SOURCE_FILE, config);
    }

    /**
     * Extracts every data point enabled in config from the token-stream XML. The
     * layout/spacing checks work on raw source text rather than tokens, so they read
     * sourceFile instead.
     */
    public static AnalysisMetrics analyze(String xmlFile, String sourceFile, AnalysisConfig config) throws Exception
    {
        AnalysisMetrics m = new AnalysisMetrics();
        File inputFile = new File(xmlFile);
        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
        DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
        Document doc = dBuilder.parse(inputFile);
        doc.getDocumentElement().normalize();

        NodeList nList = doc.getElementsByTagName("TOK");

        // --- Expanded String Metrics ---
        int shortestStringLen = Integer.MAX_VALUE;

        // --- Line Number Sequence Tracking ---
        Set<Integer> definedLines = new HashSet<>();

        // --- Command Classification Sets ---
        Set<String> universalCommands = new HashSet<>(Arrays.asList(
            "PRINT", "LET", "GOTO", "GOSUB", "IF", "THEN", "FOR", "NEXT",
            "TO", "STEP", "RETURN", "END", "REM", "DATA", "READ",
            "RESTORE", "DIM", "INPUT", "STOP", "ON"
        ));
        Set<String> machineSpecificCommands = new HashSet<>(Arrays.asList(
            "POKE", "PEEK", "SYS", "WAIT", "CLR", "FRE", "USR", "POS",
            "TAB", "SPC", "LOAD", "SAVE", "VERIFY", "RUN", "LIST", "NEW", "CONT"
        ));

        // --- Operator Frequency Sets ---
        Set<String> arithmeticOperators = AnalysisMetrics.ARITHMETIC_OPERATORS;

        // --- Advanced Architecture state ---
        boolean inDataBlock = false;
        int gosubState = 0; // 0 = none, 1 = expecting a GOSUB target, 2 = just read one (',' continues)
        List<String> memoryAudits = new ArrayList<>();

        String previousKeyword = "";
        boolean seenData = false;
        boolean seenDim = false;
        String lastActiveKeyword = "";
        Set<String> ioKeywords = new HashSet<>(Arrays.asList("OPEN", "CLOSE", "CMD", "PRINT#", "INPUT#", "GET#"));

        for (int i = 0; i < nList.getLength(); ++i)
        {
            Node nNode = nList.item(i);

            if (nNode.getNodeType() == Node.ELEMENT_NODE)
            {
                Element eElement = (Element) nNode;
                String className = eElement.getElementsByTagName("CLASS").item(0).getTextContent();
                String wordValue = eElement.getElementsByTagName("WORD").item(0).getTextContent();

                // Reset DATA payload tracking on a new line number
                if (config.dataPayloadVolume && className.equalsIgnoreCase("line_number")) {
                    inDataBlock = false;
                }

                // Track DATA payload length and numeric values
                if (config.dataPayloadVolume && inDataBlock && !wordValue.equalsIgnoreCase("DATA")) {
                    m.dataPayloadTokens++;
                    if (className.equalsIgnoreCase("integer") || className.equalsIgnoreCase("float")) {
                        m.dataPayloadNumerics++;
                    }
                }

                // Track Keywords for I/O and State Context
                if (className.equalsIgnoreCase("reserved_keyword")) {
                    previousKeyword = lastActiveKeyword;
                    lastActiveKeyword = wordValue.toUpperCase();

                    if (config.dataPayloadVolume && lastActiveKeyword.equals("DATA")) {
                        inDataBlock = true;
                    }
                    if (config.sentinelArrayScanning && lastActiveKeyword.equals("DATA") && !seenDim) {
                        seenData = true;
                    }
                    if (config.sentinelArrayScanning && lastActiveKeyword.equals("DIM")) {
                        seenDim = true;
                    }
                    if (config.restoreRunChaining &&
                            previousKeyword.equals("RESTORE") && lastActiveKeyword.equals("RUN")) {
                        m.restoreRunDetected = true;
                    }
                    if (config.ioDeviceTracking && ioKeywords.contains(lastActiveKeyword)) {
                        m.ioCommandCount++;
                    }
                }

                // Track Code Density (Command Packing)
                if (config.codeDensity && className.equalsIgnoreCase("symbol") && wordValue.equals(":")) {
                    m.colonCount++;
                }

                // Track Subroutine Targets: the line number(s) straight after GOSUB, including
                // every target of an ON..GOSUB list (GOSUB 500 / ON X GOSUB 100,200,300)
                if (config.subroutineMapping) {
                    if (gosubState == 1 && className.equalsIgnoreCase("line_number")) {
                        try {
                            m.subroutineTargets.add(Integer.parseInt(wordValue));
                        } catch (NumberFormatException ignored) {}
                        gosubState = 2;
                    } else if (gosubState == 2 && className.equalsIgnoreCase("symbol") && wordValue.equals(",")) {
                        gosubState = 1;
                    } else {
                        gosubState = (className.equalsIgnoreCase("reserved_keyword")
                                && wordValue.equalsIgnoreCase("GOSUB")) ? 1 : 0;
                    }
                }

                // Track Memory Manipulations
                if (className.equalsIgnoreCase("integer")) {
                    if (config.memoryManipulation && (lastActiveKeyword.equals("POKE") || lastActiveKeyword.equals("PEEK") || lastActiveKeyword.equals("SYS"))) {
                        try {
                            m.memoryArguments.add(Integer.parseInt(wordValue));
                        } catch (NumberFormatException ignored) {}
                    }
                }

                ++m.totalTokens;

                if (config.petsciiGraphics) {
                    m.charactersScanned += wordValue.length();
                    for (int chIdx = 0; chIdx < wordValue.length(); chIdx++) {
                        char c = wordValue.charAt(chIdx);
                        if (c > 127 || (c < 32 && c != '\n' && c != '\r' && c != '\t')) {
                            m.petsciiGraphicsCount++;
                        }
                    }
                }

                if (config.lineIntervals && className.equalsIgnoreCase("line_number"))
                {
                    try
                    {
                        int currentLine = Integer.parseInt(wordValue);
                        boolean isDefinition = true;
                        if (i > 0) {
                            Node prevNode = nList.item(i - 1);
                            if (prevNode.getNodeType() == Node.ELEMENT_NODE) {
                                Element prevElement = (Element) prevNode;
                                String prevWord = prevElement.getElementsByTagName("WORD").item(0).getTextContent();

                                // A line number straight after a jump/line keyword, or inside an
                                // ON..GOTO/GOSUB list or LIST range, is a reference, not a definition
                                // (the same contexts the Lexer uses to classify line numbers).
                                if (prevWord.equalsIgnoreCase("GOTO") ||
                                    prevWord.equalsIgnoreCase("GOSUB") ||
                                    prevWord.equalsIgnoreCase("THEN") ||
                                    prevWord.equalsIgnoreCase("RUN") ||
                                    prevWord.equalsIgnoreCase("LIST") ||
                                    prevWord.equalsIgnoreCase("RESTORE") ||
                                    prevWord.equals(",") ||
                                    prevWord.equals("-")) {
                                    isDefinition = false;
                                }
                            }
                        }
                        if (isDefinition) {
                            if (definedLines.contains(currentLine)) {
                                m.syntaxErrorCount++;
                                m.syntaxErrorTypes.add("Duplicate Line Number Definition (" + currentLine + ")");
                            } else {
                                definedLines.add(currentLine);
                                m.lineNumbers.add(currentLine);
                            }
                        }
                    }
                    catch (NumberFormatException e) { }
                }
                else if (config.variableMetrics && className.equalsIgnoreCase("variable"))
                {
                    ++m.variableInstances;
                    m.distinctVariables.add(wordValue);

                    char firstChar = Character.toUpperCase(wordValue.charAt(0));
                    if (Character.isLetter(firstChar)) {
                        m.variableLetterPreference.put(firstChar, m.variableLetterPreference.getOrDefault(firstChar, 0) + 1);
                    }

                    if (wordValue.endsWith("$")) {
                        ++m.stringVariableInstances;
                        m.distinctStringVariables.add(wordValue);
                    } else {
                        ++m.numericVariableInstances;
                        m.distinctNumericVariables.add(wordValue);
                    }
                }
                else if (config.numericConstants && (className.equalsIgnoreCase("integer") || className.equalsIgnoreCase("float")))
                {
                    m.constantCount++;

                    if (className.equalsIgnoreCase("integer")) {
                        m.integerConstantCount++;
                    } else {
                        m.floatConstantCount++;
                    }

                    try {
                        double numericValue = Double.parseDouble(wordValue);
                        if (numericValue < 0) {
                            m.negativeConstantCount++;
                        } else {
                            m.positiveConstantCount++;
                        }
                    } catch (NumberFormatException nfe) {
                        m.positiveConstantCount++;
                    }
                }
                else if (config.stringLiterals && className.equalsIgnoreCase("string"))
                {
                    ++m.stringLiteralCount;

                    String cleanText = wordValue;
                    if (cleanText.startsWith("\"") && cleanText.endsWith("\"") && cleanText.length() >= 2) {
                        cleanText = cleanText.substring(1, cleanText.length() - 1);
                    }

                    int textLength = cleanText.length();
                    m.totalStringLength += textLength;

                    if (textLength < shortestStringLen) shortestStringLen = textLength;
                    if (textLength > m.longestStringLength) m.longestStringLength = textLength;

                    if (!cleanText.trim().isEmpty()) {
                        String[] textWords = cleanText.toLowerCase().split("\\W+");
                        for (String w : textWords) {
                            if (!w.isEmpty()) {
                                m.stringWordFrequencies.put(w, m.stringWordFrequencies.getOrDefault(w, 0) + 1);
                            }
                        }
                    }
                }
                else if (config.commandClassification && className.equalsIgnoreCase("reserved_keyword"))
                {
                    String upperKeyword = wordValue.toUpperCase();
                    m.commandFrequencies.put(upperKeyword, m.commandFrequencies.getOrDefault(upperKeyword, 0) + 1);

                    if (universalCommands.contains(upperKeyword)) {
                        m.universalCommandCount++;
                    } else if (machineSpecificCommands.contains(upperKeyword)) {
                        m.machineSpecificCommandCount++;
                    }

                    if (upperKeyword.equalsIgnoreCase("REM")) {
                        ++m.remarkCount;
                    }
                }
                else if (config.errorsAndComments && className.equalsIgnoreCase("remark"))
                {
                    ++m.remarkCount;

                    String cleanComment = wordValue;
                    if (cleanComment.toUpperCase().startsWith("REM")) {
                        cleanComment = cleanComment.substring(3).trim();
                    }

                    m.totalCommentLength += cleanComment.length();

                    if (!cleanComment.isEmpty()) {
                        String[] words = cleanComment.toLowerCase().split("\\W+");
                        for (String w : words) {
                            if (!w.isEmpty()) {
                                m.commentWordFrequencies.put(w, m.commentWordFrequencies.getOrDefault(w, 0) + 1);
                            }
                        }
                    }
                }

                if (className.equalsIgnoreCase("integer")) {
                    try {
                        int value = Integer.parseInt(wordValue);

                        if (config.interruptHijacking &&
                                (value == 788 || value == 789 || value == 792 || value == 793)) {
                            m.interruptVectorAddresses.add(value);
                        }
                        if (config.pointerRelocation && value >= 45 && value <= 50) {
                            m.zeroPageAddresses.add(value);
                        }
                        if (config.vicDisplayMapping && value >= 53248 && value <= 55295) {
                            m.vicAddresses.add(value);
                        }
                        if (config.sidSynthesis && value >= 54272 && value <= 54300) {
                            m.sidDetected = true;
                        }
                        if (config.ciaClockSync && value >= 56320 && value <= 56335) {
                            m.ciaDetected = true;
                        }
                        if (config.userportInterfacing && (value == 56577 || value == 56579)) {
                            m.userportDetected = true;
                        }
                        if (config.matrixPerimeterOffsets &&
                                (value == 39 || value == 40 || value == 41)) {
                            m.matrixOffsetsDetected = true;
                        }

                        if (config.memoryManipulation &&
                                (lastActiveKeyword.equals("POKE") ||
                                 lastActiveKeyword.equals("PEEK") ||
                                 lastActiveKeyword.equals("SYS"))) {
                            memoryAudits.add(lastActiveKeyword + " " + value);
                        }

                        if (config.checksumDataLoading && inDataBlock &&
                                lastActiveKeyword.equals("SYS")) {
                            m.checksumDetected = true;
                        }

                        if (config.selfDestructWipe && lastActiveKeyword.equals("POKE") && value == 45 &&
                                i + 2 < nList.getLength()) {
                            Node valueNode = nList.item(i + 2);
                            if (valueNode.getNodeType() == Node.ELEMENT_NODE) {
                                String nextValue = ((Element) valueNode)
                                        .getElementsByTagName("WORD").item(0).getTextContent();
                                m.selfDestructDetected = "3".equals(nextValue);
                            }
                        }
                    } catch (NumberFormatException ignored) {
                        // Already classified as integer, but keep analysis resilient.
                    }
                }

                if (config.hexDataParsing && className.equalsIgnoreCase("string")) {
                    String value = wordValue.replace("\"", "").toUpperCase();
                    m.hexParsingDetected |= value.matches("[0-9A-F]{2,}");
                }

                if (config.naturalLanguageInversion && className.equalsIgnoreCase("string")) {
                    String value = wordValue.toUpperCase();
                    m.perspectiveDetected |= value.contains("I ") || value.contains("YOU ")
                            || value.contains("MY ") || value.contains("YOUR ");
                }

                if (config.bcdConversion &&
                        (wordValue.contains("*16") || wordValue.contains("/10"))) {
                    m.bcdDetected = true;
                }

                if (config.lineBreakBuffer && className.equalsIgnoreCase("reserved_keyword")
                        && wordValue.equalsIgnoreCase("MID$")) {
                    m.lineBreakDetected = true;
                }

                if (config.soundTeletypeText && className.equalsIgnoreCase("reserved_keyword")
                        && wordValue.equalsIgnoreCase("MID$")
                        && memoryAudits.stream().anyMatch(a -> a.contains("54272") || a.startsWith("POKE"))) {
                    m.teletypeDetected = true;
                }

                if (config.sentinelArrayScanning && seenData && !seenDim) {
                    m.sentinelDetected = true;
                }

                if (config.arithmeticOperators && (className.equalsIgnoreCase("symbol") || className.equalsIgnoreCase("operator")))
                {
                    if (arithmeticOperators.contains(wordValue)) {
                        m.operatorFrequencies.put(wordValue, m.operatorFrequencies.getOrDefault(wordValue, 0) + 1);
                    }
                }
            }
        }

        m.shortestStringLength = (m.stringLiteralCount == 0) ? 0 : shortestStringLen;

        // --- Layout & Spacing Processing ---
        if (config.layoutAndSpacing) {
            File sourceFileHandle = new File(sourceFile);
            if (sourceFileHandle.exists()) {
                try (Scanner scanner = new Scanner(sourceFileHandle)) {
                    while (scanner.hasNextLine()) {
                        String line = scanner.nextLine();

                        if (line.contains("]")) {
                            line = line.substring(line.indexOf("]") + 1);
                        }

                        for (int c = 0; c < line.length(); c++) {
                            if (line.charAt(c) == ' ') m.totalSpaces++;
                            if (line.charAt(c) == '\t') m.tabCount++;
                        }

                        Matcher multiSpaceMatcher = Pattern.compile(" {2,}").matcher(line);
                        while (multiSpaceMatcher.find()) {
                            m.longBlankSequences++;
                        }

                        if (line.startsWith(" ") || line.startsWith("\t")) {
                            m.indentedLineCount++;
                        }

                        Matcher spacedOp = Pattern.compile("\\s+[\\+\\-\\*/=<>]\\s+").matcher(line);
                        while (spacedOp.find()) m.spacedOperatorCount++;

                        Matcher compactOp = Pattern.compile("[a-zA-Z0-9%\\$][\\+\\-\\*/=<>][a-zA-Z0-9%\\$]").matcher(line);
                        while (compactOp.find()) m.compactOperatorCount++;
                    }
                }
            }
        }

        // --- Calculate Line Intervals ---
        if (config.lineIntervals) {
            Map<Integer, Integer> intervalCounts = new HashMap<>();
            for (int i = 1; i < m.lineNumbers.size(); ++i)
            {
                int diff = m.lineNumbers.get(i) - m.lineNumbers.get(i - 1);
                if (diff > 0)
                {
                    m.intervalCount++;
                    intervalCounts.put(diff, intervalCounts.getOrDefault(diff, 0) + 1);
                }
            }

            m.standardInterval = intervalCounts.entrySet().stream()
                    .max((e1, e2) -> {
                        int freqCompare = e1.getValue().compareTo(e2.getValue());
                        if (freqCompare != 0) return freqCompare;
                        if (e1.getKey() == 10) return 1;
                        if (e2.getKey() == 10) return -1;
                        return e1.getKey().compareTo(e2.getKey());
                    })
                    .map(Map.Entry::getKey)
                    .orElse(0);

            for (int i = 1; i < m.lineNumbers.size(); ++i)
            {
                int diff = m.lineNumbers.get(i) - m.lineNumbers.get(i - 1);
                if (diff > 0 && diff != m.standardInterval) m.intervalDeviations++;
            }
        }

        if (config.controlFlowMetrics) {
            analyzeControlFlow(xmlFile, m);
        }

        return m;
    }

    /** Formats previously extracted metrics as the text style-analysis report. */
    public static String formatReport(AnalysisMetrics m, AnalysisConfig config)
    {
        StringBuilder report = new StringBuilder();
        String unnecessarySpacePreference = (m.spacedOperatorCount >= m.compactOperatorCount) ? "Explicitly Padded Style (X = 1)" : "Compact Packed Style (X=1)";

        // --- Report Formatting ---
        report.append("======================================================================\n");
        report.append("                     BASIC PROGRAM STYLE ANALYSIS                     \n");
        report.append("======================================================================\n\n");

        if (config.lineIntervals) {
            report.append("[LINE NUMBER INTERVALS]\n");
            report.append("  Standard Interval:              ").append(m.standardInterval).append("\n");
            report.append("  Line Sequence Deviations:       \n");
            for (int i = 1; i < m.lineNumbers.size(); ++i)
            {
                int currentDiff = m.lineNumbers.get(i) - m.lineNumbers.get(i - 1);
                if (currentDiff > 0 && currentDiff != m.standardInterval)
                {
                    report.append("    -> Deviation between ").append(m.lineNumbers.get(i-1))
                          .append(" and ").append(m.lineNumbers.get(i))
                          .append(" (Gap: ").append(currentDiff).append(")\n");
                }
            }
            report.append("\n");
        }

        if (config.commandClassification) {
            report.append("[COMMAND CLASSIFICATION]\n");
            report.append("  Universal Commands Processed:   ").append(m.universalCommandCount).append("\n");
            report.append("  Machine-Specific Commands:      ").append(m.machineSpecificCommandCount).append("\n");
            report.append("  Command Frequency Map:          ").append(m.commandFrequencies.toString()).append("\n\n");
        }

        if (config.controlFlowMetrics) {
            report.append(formatControlFlowSection(m));
        }

        if (config.arithmeticOperators) {
            report.append("[MATHEMATICAL ARITHMETIC OPERATORS]\n");
            for (String op : AnalysisMetrics.ARITHMETIC_OPERATORS) {
                int absFreq = m.operatorFrequencies.getOrDefault(op, 0);
                double relFreq = m.relativeOperatorFrequency(op);
                report.append(String.format("  Operator '%s' -> Absolute: %d, Relative: %.4f%%\n", op, absFreq, relFreq * 100));
            }
            report.append("\n");
        }

        if (config.numericConstants) {
            report.append("[NUMERIC DATA CONSTANTS]\n");
            report.append("  Absolute Constant Frequency:    ").append(m.constantCount).append("\n");
            report.append(String.format("  Relative Constant Frequency:    %.4f%%\n", m.relativeConstantFrequency() * 100));
            report.append("  -> Whole Numbers (Integers):    ").append(m.integerConstantCount).append("\n");
            report.append("  -> Fractional Numbers (Floats): ").append(m.floatConstantCount).append("\n");
            report.append("  -> Positive Configurations:     ").append(m.positiveConstantCount).append("\n");
            report.append("  -> Negative Configurations:     ").append(m.negativeConstantCount).append("\n\n");
        }

        if (config.errorsAndComments) {
            report.append("[ERRORS AND COMMENTS]\n");
            report.append("  Unrunnable Syntax Errors:       ").append(m.syntaxErrorCount).append("\n");
            report.append("  Syntax Error Description Types: ").append(m.syntaxErrorTypes.toString()).append("\n");
            report.append(String.format("  Average Truncated Comment Length: %.2f characters\n", m.averageCommentLength()));
            report.append("  Linguistic Comment Dictionary:  ").append(m.commentWordFrequencies.toString()).append("\n\n");
        }

        if (config.layoutAndSpacing) {
            report.append("[LAYOUT AND SPACING]\n");
            report.append("  Total Space Characters Found:   ").append(m.totalSpaces).append("\n");
            report.append("  Optional Space Usage Style:     ").append(unnecessarySpacePreference)
                  .append(" (").append(m.spacedOperatorCount).append(" spaced vs ")
                  .append(m.compactOperatorCount).append(" compact)\n");
            report.append("  Long Blank Sequences (>=2 spaces): ").append(m.longBlankSequences).append("\n");
            report.append("  Structural Layout Strategies:   Tabs: ").append(m.tabCount).append(", Indentation Lines: ").append(m.indentedLineCount).append("\n\n");
        }

        if (config.variableMetrics) {
            report.append("[VARIABLE METRICS]\n");
            report.append("  Total Variable Instances:       ").append(m.variableInstances).append("\n");
            report.append("  Numerical Variables Count:      ").append(m.numericVariableInstances).append("\n");
            report.append("  String Variables Count:         ").append(m.stringVariableInstances).append("\n");
            report.append("  Distinct Variable Names:        ").append(m.distinctVariables.size()).append("\n");
            report.append("  Distinct Numerical Names:       ").append(m.distinctNumericVariables.size()).append("\n");
            report.append("  Distinct String Names:          ").append(m.distinctStringVariables.size()).append("\n");
            report.append("  Variable Letter Preference:     ").append(m.variableLetterPreference.toString()).append("\n\n");
        }

        if (config.stringLiterals) {
            report.append("[STRING LITERAL METRICS]\n");
            report.append("  Absolute String Frequency:      ").append(m.stringLiteralCount).append("\n");
            report.append(String.format("  Relative String Frequency:      %.4f%%\n", m.relativeStringFrequency() * 100));
            report.append("  Shortest String Content Length: ").append(m.shortestStringLength).append("\n");
            report.append("  Longest String Content Length:  ").append(m.longestStringLength).append("\n");
            report.append(String.format("  Average String Content Length:  %.2f\n", m.averageStringLength()));
            report.append("  Linguistic Word Analysis:       ").append(m.stringWordFrequencies.toString()).append("\n\n");
        }

        if (config.petsciiGraphics) {
            report.append("[PETSCII GRAPHICS]\n");
            report.append("  PETSCII Graphics Quantity:      ").append(m.petsciiGraphicsCount).append("\n");
            report.append(String.format("  PETSCII Graphics Frequency:     %.4f%%\n", m.petsciiFrequency() * 100)).append("\n");
        }

        if (config.documentation) {
            report.append("[DOCUMENTATION]\n");
            report.append("  Remarks (REM Counters):         ").append(m.remarkCount).append("\n\n");
        }

        if (config.ioDeviceTracking || config.codeDensity || config.dataPayloadVolume || config.subroutineMapping || config.memoryManipulation) {
            report.append("[ADVANCED ARCHITECTURE CHECKS]\n");
            if (config.ioDeviceTracking) {
                report.append("  I/O Device Commands:            ").append(m.ioCommandCount).append("\n");
            }
            if (config.codeDensity) {
                report.append("  Code Density (':' delimiters):  ").append(m.colonCount).append("\n");
            }
            if (config.dataPayloadVolume) {
                report.append("  DATA Payload Tokens:            ").append(m.dataPayloadTokens).append("\n");
                report.append("  DATA Payload Numerics:          ").append(m.dataPayloadNumerics).append("\n");
            }
            if (config.subroutineMapping) {
                report.append("  Subroutine Mapping (GOSUBs):    ").append(m.subroutineTargets.toString()).append("\n");
            }
            if (config.memoryManipulation) {
                report.append("  Memory Manipulation Args:       ").append(m.memoryArguments.toString()).append("\n");
            }
            report.append("\n");
        }

        if (config.interruptHijacking || config.pointerRelocation || config.vicDisplayMapping ||
                config.hexDataParsing || config.bcdConversion || config.selfDestructWipe ||
                config.naturalLanguageInversion || config.sentinelArrayScanning || config.soundTeletypeText ||
                config.matrixPerimeterOffsets || config.restoreRunChaining || config.sidSynthesis ||
                config.ciaClockSync || config.checksumDataLoading || config.lineBreakBuffer ||
                config.userportInterfacing) {
            report.append("[EXTENDED ARCHITECTURAL & BEHAVIORAL ANALYSIS]\n");
            if (config.interruptHijacking)
                report.append("  Interrupt Vector Hijacking:      ").append(m.interruptVectorAddresses).append("\n");
            if (config.pointerRelocation)
                report.append("  Zero-Page Pointer Relocation:    ").append(m.zeroPageAddresses).append("\n");
            if (config.vicDisplayMapping)
                report.append("  VIC-II Display RAM Allocation:   ").append(m.vicAddresses).append("\n");
            if (config.hexDataParsing)
                report.append("  Hexadecimal String Parsing:       ").append(m.hexParsingDetected).append("\n");
            if (config.bcdConversion)
                report.append("  BCD Conversion Functions:        ").append(m.bcdDetected).append("\n");
            if (config.selfDestructWipe)
                report.append("  Self-Destruct Host Memory Wipe:  ").append(m.selfDestructDetected).append("\n");
            if (config.naturalLanguageInversion)
                report.append("  Perspective Inversion Tokenizer: ").append(m.perspectiveDetected).append("\n");
            if (config.sentinelArrayScanning)
                report.append("  Sentinel Pre-Scan Dynamic Arrays:").append(m.sentinelDetected).append("\n");
            if (config.soundTeletypeText)
                report.append("  Sound-Synchronized Teletype:      ").append(m.teletypeDetected).append("\n");
            if (config.matrixPerimeterOffsets)
                report.append("  Matrix Perimeter Animation:       ").append(m.matrixOffsetsDetected).append("\n");
            if (config.restoreRunChaining)
                report.append("  RESTORE:RUN Harness Chaining:    ").append(m.restoreRunDetected).append("\n");
            if (config.sidSynthesis)
                report.append("  Hardware SID Envelope Synthesis:  ").append(m.sidDetected).append("\n");
            if (config.ciaClockSync)
                report.append("  CIA Clock Synchronization:        ").append(m.ciaDetected).append("\n");
            if (config.checksumDataLoading)
                report.append("  Checksum Data Stream Loading:     ").append(m.checksumDetected).append("\n");
            if (config.lineBreakBuffer)
                report.append("  Responsive Line Break Buffer:     ").append(m.lineBreakDetected).append("\n");
            if (config.userportInterfacing)
                report.append("  Userport Hardware Interfacing:    ").append(m.userportDetected).append("\n");
            report.append("\n");
        }

        report.append("======================================================================\n");
        report.append("SUCCESS: Advanced metrics generated successfully\n");

        return report.toString();
    }

    /**
     * Runs the Parser over the same token-stream XML to compute the four structural
     * metrics that need actual parsing rather than a flat token-frequency count: Loop
     * Body Length, Nesting Depth, Branching Width, and Jump Distance. This re-reads the
     * XML independently of the main token loop (a second, self-contained DOM parse)
     * rather than threading Token objects through that loop.
     */
    private static void analyzeControlFlow(String xmlFile, AnalysisMetrics m)
    {
        try
        {
            java.util.List<Token> parseTokens = XMLTokenReader.readTokensFromXML(xmlFile);
            Parser parser = new Parser(parseTokens);
            parser.parseProgram();

            m.loopCount = parser.getLoopCount();
            m.branchCount = parser.getBranchCount();
            m.jumpCount = parser.getJumpCount();
            m.averageLoopBodyLength = parser.getAverageLoopBodyLength();
            m.averageNestingDepth = parser.getAverageNestingDepth();
            m.averageBranchingWidth = parser.getAverageBranchingWidth();
            m.averageJumpDistance = parser.getAverageJumpDistance();
            m.controlFlowSyntaxErrors.addAll(parser.getSyntaxErrors());
            m.controlFlowParsed = true;
        }
        catch (SyntaxError e)
        {
            m.controlFlowFailure = "  Could not fully parse control-flow structure: " + e.getMessage() + "\n";
        }
        catch (Exception e)
        {
            m.controlFlowFailure = "  Control-flow parsing failed: " + e.getMessage() + "\n";
        }
    }

    private static String formatControlFlowSection(AnalysisMetrics m)
    {
        StringBuilder section = new StringBuilder();
        section.append("[CODE STRUCTURE AND CONTROL FLOW - PARSED]\n");
        if (m.controlFlowParsed)
        {
            section.append(String.format("  Loop Body Length (avg over %d loop(s)):    %.2f statement(s)\n",
                m.loopCount, m.averageLoopBodyLength));
            section.append(String.format("  Nesting Depth (avg over %d loop(s)):       %.2f\n",
                m.loopCount, m.averageNestingDepth));
            section.append(String.format("  Branching Width (avg over %d IF-chain(s)): %.2f\n",
                m.branchCount, m.averageBranchingWidth));
            section.append(String.format("  Jump Distance (avg over %d target(s)):     %.2f line(s)\n",
                m.jumpCount, m.averageJumpDistance));
            if (!m.controlFlowSyntaxErrors.isEmpty())
            {
                section.append("  Syntax errors skipped (rest of line): ").append(m.controlFlowSyntaxErrors.size())
                       .append(" -- first: ").append(m.controlFlowSyntaxErrors.get(0)).append("\n");
            }
        }
        else if (m.controlFlowFailure != null)
        {
            section.append(m.controlFlowFailure);
        }
        section.append("\n");
        return section.toString();
    }
}
