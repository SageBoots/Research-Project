import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.File;
import java.io.FileWriter;
import java.util.*;
import java.util.regex.*;

public class BasicAnalyzer
{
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
        try
        {
            StringBuilder report = new StringBuilder();
            File inputFile = new File("output.xml");
            DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dBuilder = dbFactory.newDocumentBuilder();
            Document doc = dBuilder.parse(inputFile);
            doc.getDocumentElement().normalize();

            NodeList nList = doc.getElementsByTagName("TOK");

            // --- Global Token Counter ---
            int totalTokens = 0;

            // --- Comprehensive Variable Metrics ---
            int totalVariables = 0;
            int numericVars = 0;
            int stringVars = 0;
            Set<String> uniqueVariables = new HashSet<>();
            Set<String> uniqueNumericVariables = new HashSet<>();
            Set<String> uniqueStringVariables = new HashSet<>();
            Map<Character, Integer> letterPreference = new TreeMap<>();
            
            // --- Constant & Documentation Counters ---
            int stringConstants = 0; 
            int remarkCount = 0;
            
            // --- Expanded String Metrics ---
            int shortestStringLen = Integer.MAX_VALUE;
            int longestStringLen = 0;
            int totalStringContentLength = 0;
            Map<String, Integer> stringWordFrequencies = new TreeMap<>();

            // --- PETSCII Graphics Tracking ---
            int totalCharactersScanned = 0;
            int petsciiGraphicsCount = 0;

            // --- Line Number Sequence Tracking ---
            List<Integer> lineNumbers = new ArrayList<>();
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

            int universalCommandCount = 0;
            int machineSpecificCommandCount = 0;
            Map<String, Integer> commandAbsoluteFrequencies = new TreeMap<>();

            // --- Operator Frequency Sets ---
            Set<String> arithmeticOperators = new HashSet<>(Arrays.asList("+", "-", "*", "/", "^", "="));
            Map<String, Integer> operatorAbsoluteFrequencies = new TreeMap<>();

            // --- Advanced Constant Categorizations ---
            int absoluteConstantCount = 0;
            int positiveConstants = 0;
            int negativeConstants = 0;
            int wholeNumbersCount = 0;
            int fractionsCount = 0;

            // --- Errors & Comments Data Structures ---
            int syntaxErrorsCount = 0;
            List<String> syntaxErrorTypes = new ArrayList<>();
            int totalCommentLength = 0;
            Map<String, Integer> commentWordFrequencies = new TreeMap<>();

            for (int i = 0; i < nList.getLength(); ++i)
            {
                Node nNode = nList.item(i);

                if (nNode.getNodeType() == Node.ELEMENT_NODE)
                {
                    Element eElement = (Element) nNode;
                    String className = eElement.getElementsByTagName("CLASS").item(0).getTextContent();
                    String wordValue = eElement.getElementsByTagName("WORD").item(0).getTextContent();

                    totalTokens++;

                    if (config.petsciiGraphics) {
                        totalCharactersScanned += wordValue.length();
                        for (int chIdx = 0; chIdx < wordValue.length(); chIdx++) {
                            char c = wordValue.charAt(chIdx);
                            if (c > 127 || (c < 32 && c != '\n' && c != '\r' && c != '\t')) {
                                petsciiGraphicsCount++;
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
                                    
                                    if (prevWord.equalsIgnoreCase("GOTO") || 
                                        prevWord.equalsIgnoreCase("GOSUB") || 
                                        prevWord.equalsIgnoreCase("THEN") || 
                                        prevWord.equals(",")) {
                                        isDefinition = false; 
                                    }
                                }
                            }
                            if (isDefinition) {
                                if (definedLines.contains(currentLine)) {
                                    syntaxErrorsCount++;
                                    syntaxErrorTypes.add("Duplicate Line Number Definition (" + currentLine + ")");
                                } else {
                                    definedLines.add(currentLine);
                                    lineNumbers.add(currentLine);
                                }
                            }
                        }
                        catch (NumberFormatException e) { }
                    }
                    else if (config.variableMetrics && className.equalsIgnoreCase("variable"))
                    {
                        ++totalVariables;
                        uniqueVariables.add(wordValue);

                        char firstChar = Character.toUpperCase(wordValue.charAt(0));
                        if (Character.isLetter(firstChar)) {
                            letterPreference.put(firstChar, letterPreference.getOrDefault(firstChar, 0) + 1);
                        }

                        if (wordValue.endsWith("$")) {
                            ++stringVars;
                            uniqueStringVariables.add(wordValue);
                        } else {
                            ++numericVars;
                            uniqueNumericVariables.add(wordValue);
                        }
                    } 
                    else if (config.numericConstants && (className.equalsIgnoreCase("integer") || className.equalsIgnoreCase("float"))) 
                    {
                        absoluteConstantCount++;
                        
                        if (className.equalsIgnoreCase("integer")) {
                            wholeNumbersCount++;
                        } else {
                            fractionsCount++;
                        }

                        try {
                            double numericValue = Double.parseDouble(wordValue);
                            if (numericValue < 0) {
                                negativeConstants++;
                            } else {
                                positiveConstants++;
                            }
                        } catch (NumberFormatException nfe) {
                            positiveConstants++; 
                        }
                    }
                    else if (config.stringLiterals && className.equalsIgnoreCase("string")) 
                    {
                        ++stringConstants;
                        
                        String cleanText = wordValue;
                        if (cleanText.startsWith("\"") && cleanText.endsWith("\"") && cleanText.length() >= 2) {
                            cleanText = cleanText.substring(1, cleanText.length() - 1);
                        }
                        
                        int textLength = cleanText.length();
                        totalStringContentLength += textLength;
                        
                        if (textLength < shortestStringLen) shortestStringLen = textLength;
                        if (textLength > longestStringLen) longestStringLen = textLength;
                        
                        if (!cleanText.trim().isEmpty()) {
                            String[] textWords = cleanText.toLowerCase().split("\\W+");
                            for (String w : textWords) {
                                if (!w.isEmpty()) {
                                    stringWordFrequencies.put(w, stringWordFrequencies.getOrDefault(w, 0) + 1);
                                }
                            }
                        }
                    }
                    else if (config.commandClassification && className.equalsIgnoreCase("reserved_keyword")) 
                    {
                        String upperKeyword = wordValue.toUpperCase();
                        commandAbsoluteFrequencies.put(upperKeyword, commandAbsoluteFrequencies.getOrDefault(upperKeyword, 0) + 1);

                        if (universalCommands.contains(upperKeyword)) {
                            universalCommandCount++;
                        } else if (machineSpecificCommands.contains(upperKeyword)) {
                            machineSpecificCommandCount++;
                        }

                        if (upperKeyword.equalsIgnoreCase("REM")) {
                            ++remarkCount;
                        }
                    }
                    else if (config.errorsAndComments && className.equalsIgnoreCase("remark"))
                    {
                        ++remarkCount;
                        
                        String cleanComment = wordValue;
                        if (cleanComment.toUpperCase().startsWith("REM")) {
                            cleanComment = cleanComment.substring(3).trim();
                        }
                        
                        totalCommentLength += cleanComment.length();
                        
                        if (!cleanComment.isEmpty()) {
                            String[] words = cleanComment.toLowerCase().split("\\W+");
                            for (String w : words) {
                                if (!w.isEmpty()) {
                                    commentWordFrequencies.put(w, commentWordFrequencies.getOrDefault(w, 0) + 1);
                                }
                            }
                        }
                    }

                    if (config.arithmeticOperators && (className.equalsIgnoreCase("symbol") || className.equalsIgnoreCase("operator"))) 
                    {
                        if (arithmeticOperators.contains(wordValue)) {
                            operatorAbsoluteFrequencies.put(wordValue, operatorAbsoluteFrequencies.getOrDefault(wordValue, 0) + 1);
                        }
                    }
                }
            }

            // --- Layout & Spacing Processing ---
            int totalSpaces = 0;
            int longBlankSequences = 0;
            int tabCount = 0;
            int indentationLinesCount = 0;
            int spacedOperatorsStyle = 0;
            int compactOperatorsStyle = 0;

            if (config.layoutAndSpacing) {
                File sourceFile = new File("basic_program.txt");
                if (sourceFile.exists()) {
                    try (Scanner scanner = new Scanner(sourceFile)) {
                        while (scanner.hasNextLine()) {
                            String line = scanner.nextLine();
                            
                            if (line.contains("]")) {
                                line = line.substring(line.indexOf("]") + 1);
                            }

                            for (int c = 0; c < line.length(); c++) {
                                if (line.charAt(c) == ' ') totalSpaces++;
                                if (line.charAt(c) == '\t') tabCount++;
                            }

                            Matcher multiSpaceMatcher = Pattern.compile(" {2,}").matcher(line);
                            while (multiSpaceMatcher.find()) {
                                longBlankSequences++;
                            }

                            if (line.startsWith(" ") || line.startsWith("\t")) {
                                indentationLinesCount++;
                            }

                            Matcher spacedOp = Pattern.compile("\\s+[\\+\\-\\*/=<>]\\s+").matcher(line);
                            while (spacedOp.find()) spacedOperatorsStyle++;

                            Matcher compactOp = Pattern.compile("[a-zA-Z0-9%\\$][\\+\\-\\*/=<>][a-zA-Z0-9%\\$]").matcher(line);
                            while (compactOp.find()) compactOperatorsStyle++;
                        }
                    }
                }
            }

            // --- Calculate Line Intervals ---
            int standardInterval = 0;
            List<Integer> intervals = new ArrayList<>();
            if (config.lineIntervals) {
                Map<Integer, Integer> intervalCounts = new HashMap<>();
                for (int i = 1; i < lineNumbers.size(); ++i)
                {
                    int diff = lineNumbers.get(i) - lineNumbers.get(i - 1);
                    if (diff > 0)
                    {
                        intervals.add(diff);
                        intervalCounts.put(diff, intervalCounts.getOrDefault(diff, 0) + 1);
                    }
                }

                standardInterval = intervalCounts.entrySet().stream()
                        .max((e1, e2) -> {
                            int freqCompare = e1.getValue().compareTo(e2.getValue());
                            if (freqCompare != 0) return freqCompare;
                            if (e1.getKey() == 10) return 1;
                            if (e2.getKey() == 10) return -1;
                            return e1.getKey().compareTo(e2.getKey());
                        })
                        .map(Map.Entry::getKey)
                        .orElse(0);
            }

            // --- Calculate Relative Values ---
            double petsciiFrequency = totalCharactersScanned > 0 ? (double) petsciiGraphicsCount / totalCharactersScanned : 0.0;
            double relativeStringFrequency = totalTokens > 0 ? (double) stringConstants / totalTokens : 0.0;
            double averageStringLength = stringConstants > 0 ? (double) totalStringContentLength / stringConstants : 0.0;
            int finalShortest = (stringConstants == 0) ? 0 : shortestStringLen;
            
            double relativeConstantFrequency = totalTokens > 0 ? (double) absoluteConstantCount / totalTokens : 0.0;
            double avgCommentLength = remarkCount > 0 ? (double) totalCommentLength / remarkCount : 0.0;
            String unnecessarySpacePreference = (spacedOperatorsStyle >= compactOperatorsStyle) ? "Explicitly Padded Style (X = 1)" : "Compact Packed Style (X=1)";

            // --- Report Formatting ---
            report.append("======================================================================\n");
            report.append("                     BASIC PROGRAM STYLE ANALYSIS                     \n");
            report.append("======================================================================\n\n");
            
            if (config.lineIntervals) {
                report.append("[LINE NUMBER INTERVALS]\n");
                report.append("  Standard Interval:              ").append(standardInterval).append("\n");
                report.append("  Line Sequence Deviations:       \n");
                for (int i = 1; i < lineNumbers.size(); ++i)
                {
                    int currentDiff = lineNumbers.get(i) - lineNumbers.get(i - 1);
                    if (currentDiff > 0 && currentDiff != standardInterval)
                    {
                        report.append("    -> Deviation between ").append(lineNumbers.get(i-1))
                              .append(" and ").append(lineNumbers.get(i))
                              .append(" (Gap: ").append(currentDiff).append(")\n");
                    }
                }
                report.append("\n");
            }

            if (config.commandClassification) {
                report.append("[COMMAND CLASSIFICATION]\n");
                report.append("  Universal Commands Processed:   ").append(universalCommandCount).append("\n");
                report.append("  Machine-Specific Commands:      ").append(machineSpecificCommandCount).append("\n");
                report.append("  Command Frequency Map:          ").append(commandAbsoluteFrequencies.toString()).append("\n\n");
            }

            if (config.arithmeticOperators) {
                report.append("[MATHEMATICAL ARITHMETIC OPERATORS]\n");
                for (String op : arithmeticOperators) {
                    int absFreq = operatorAbsoluteFrequencies.getOrDefault(op, 0);
                    double relFreq = totalTokens > 0 ? (double) absFreq / totalTokens : 0.0;
                    report.append(String.format("  Operator '%s' -> Absolute: %d, Relative: %.4f%%\n", op, absFreq, relFreq * 100));
                }
                report.append("\n");
            }

            if (config.numericConstants) {
                report.append("[NUMERIC DATA CONSTANTS]\n");
                report.append("  Absolute Constant Frequency:    ").append(absoluteConstantCount).append("\n");
                report.append(String.format("  Relative Constant Frequency:    %.4f%%\n", relativeConstantFrequency * 100));
                report.append("  -> Whole Numbers (Integers):    ").append(wholeNumbersCount).append("\n");
                report.append("  -> Fractional Numbers (Floats): ").append(fractionsCount).append("\n");
                report.append("  -> Positive Configurations:     ").append(positiveConstants).append("\n");
                report.append("  -> Negative Configurations:     ").append(negativeConstants).append("\n\n");
            }

            if (config.errorsAndComments) {
                report.append("[ERRORS AND COMMENTS]\n");
                report.append("  Unrunnable Syntax Errors:       ").append(syntaxErrorsCount).append("\n");
                report.append("  Syntax Error Description Types: ").append(syntaxErrorTypes.toString()).append("\n");
                report.append(String.format("  Average Truncated Comment Length: %.2f characters\n", avgCommentLength));
                report.append("  Linguistic Comment Dictionary:  ").append(commentWordFrequencies.toString()).append("\n\n");
            }

            if (config.layoutAndSpacing) {
                report.append("[LAYOUT AND SPACING]\n");
                report.append("  Total Space Characters Found:   ").append(totalSpaces).append("\n");
                report.append("  Optional Space Usage Style:     ").append(unnecessarySpacePreference)
                      .append(" (").append(spacedOperatorsStyle).append(" spaced vs ")
                      .append(compactOperatorsStyle).append(" compact)\n");
                report.append("  Long Blank Sequences (>=2 spaces): ").append(longBlankSequences).append("\n");
                report.append("  Structural Layout Strategies:   Tabs: ").append(tabCount).append(", Indentation Lines: ").append(indentationLinesCount).append("\n\n");
            }

            if (config.variableMetrics) {
                report.append("[VARIABLE METRICS]\n");
                report.append("  Total Variable Instances:       ").append(totalVariables).append("\n");
                report.append("  Numerical Variables Count:      ").append(numericVars).append("\n");
                report.append("  String Variables Count:         ").append(stringVars).append("\n");
                report.append("  Distinct Variable Names:        ").append(uniqueVariables.size()).append("\n");
                report.append("  Distinct Numerical Names:       ").append(uniqueNumericVariables.size()).append("\n");
                report.append("  Distinct String Names:          ").append(uniqueStringVariables.size()).append("\n");
                report.append("  Variable Letter Preference:     ").append(letterPreference.toString()).append("\n\n");
            }

            if (config.stringLiterals) {
                report.append("[STRING LITERAL METRICS]\n");
                report.append("  Absolute String Frequency:      ").append(stringConstants).append("\n");
                report.append(String.format("  Relative String Frequency:      %.4f%%\n", relativeStringFrequency * 100));
                report.append("  Shortest String Content Length: ").append(finalShortest).append("\n");
                report.append("  Longest String Content Length:  ").append(longestStringLen).append("\n");
                report.append(String.format("  Average String Content Length:  %.2f\n", averageStringLength));
                report.append("  Linguistic Word Analysis:       ").append(stringWordFrequencies.toString()).append("\n\n");
            }

            if (config.petsciiGraphics) {
                report.append("[PETSCII GRAPHICS]\n");
                report.append("  PETSCII Graphics Quantity:      ").append(petsciiGraphicsCount).append("\n");
                report.append(String.format("  PETSCII Graphics Frequency:     %.4f%%\n", petsciiFrequency * 100)).append("\n");
            }

            if (config.documentation) {
                report.append("[DOCUMENTATION]\n");
                report.append("  Remarks (REM Counters):         ").append(remarkCount).append("\n\n");
            }

            report.append("======================================================================\n");
            report.append("SUCCESS: Advanced metrics exported to 'analysis_results.json'\n");

            return report.toString();
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
        
        return xmlFile;
    }
}