import java.io.*;
import java.util.*;

public class Lexer
{
    private List<TokenRecognizer> tokenRecognizers;
    private List<Token> tokens;
    private List<LexicalError> lexicalErrors;

    private final TokenClassLineNum lineNumberRecognizer = new TokenClassLineNum();
    private final ReservedKeywordsDFA keywordRecognizer = new ReservedKeywordsDFA();
    private final TokenClassArray arrayRecognizer = new TokenClassArray();
    private final TokenClassVariable variableRecognizer = new TokenClassVariable();

    /**
     * Keywords the C64 BASIC V2 ROM tokenises ("crunches") wherever they appear outside
     * strings, REM and DATA -- including in the middle of what looks like a longer name. So
     * "fori=0to511" is FOR I = 0 TO 511, "pokepl%+i" is POKE PL% + I and "peek(197)" is the
     * PEEK function, not an array called PEEK. Reserved variables (ST, TI, TI$) and words the
     * keyword DFA knows that are not V2 tokens (TIME, STATUS, LEFT, MID, RIGHT, CHR, STR) are
     * deliberately absent, so names such as FIRST are left whole.
     */
    private static final Set<String> CRUNCHED_KEYWORDS = new HashSet<>(Arrays.asList(
        "end", "for", "next", "data", "input#", "input", "dim", "read", "let", "goto", "run",
        "if", "restore", "gosub", "return", "rem", "stop", "on", "wait", "load", "save",
        "verify", "def", "poke", "print#", "print", "?", "cont", "list", "clr", "cmd", "sys",
        "open", "close", "get", "get#", "new", "to", "fn", "then", "not", "step", "and", "or",
        "sgn", "int", "abs", "usr", "fre", "pos", "sqr", "rnd", "log", "exp", "cos", "sin",
        "tan", "atn", "peek", "len", "str$", "val", "asc", "chr$", "left$", "right$", "mid$"
    ));

    /** TAB and SPC are only tokens with their bracket, as the ROM's TAB( and SPC(. */
    private static final Set<String> BRACKET_KEYWORDS = new HashSet<>(Arrays.asList("tab", "spc"));

    /** Keywords whose next token is a line number (GOTO 100, THEN 100, RUN 100, ...). */
    private static final Set<String> LINE_NUMBER_TRIGGERS = new HashSet<>(Arrays.asList(
        "GOTO", "GOSUB", "THEN", "RUN", "LIST", "RESTORE"
    ));

    public Lexer()
    {
        this.tokenRecognizers = new ArrayList<>();
        this.tokens = new ArrayList<>();
        this.lexicalErrors = new ArrayList<>();


        tokenRecognizers.add(lineNumberRecognizer);
        tokenRecognizers.add(new TokenClassREM());
        tokenRecognizers.add(new TokenClassString());
        tokenRecognizers.add(keywordRecognizer);
        tokenRecognizers.add(arrayRecognizer);
        tokenRecognizers.add(variableRecognizer);
        tokenRecognizers.add(new TokenClassInteger());
        tokenRecognizers.add(new TokenClassFloat());
        tokenRecognizers.add(new TokenClassComparison());
        tokenRecognizers.add(new SymbolsDFA());
    }

    public void analyze(String inputFilePath, String outputFilePath) throws IOException
    {
        try (BufferedReader reader = new BufferedReader(new FileReader(inputFilePath)))
        {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null)
            {
                ++lineNumber;
                tokenizeLine(line, lineNumber);
            }

            writeXML(outputFilePath);

            if (!lexicalErrors.isEmpty())
            {
                System.err.println("\nLexical Analysis completed with errors:");
                lexicalErrors.forEach(err -> System.err.println(
                    "Line " + err.getLine() + ", Col " + err.getColumn() + ": " + err.getMessage()));
            }
        }
        catch (IOException e)
        {
            e.printStackTrace();
            throw e;
        }
    }

    public void tokenizeLine(String line, int lineNumber)
    {
        // Per-line context, mirroring how the C64 ROM crunches a line:
        //  - inData: after DATA (until ':' or end of line) items are literal, so keywords
        //    are not split out of them;
        //  - expectLineNumber: the next number is a line number (line start, after
        //    GOTO/GOSUB/THEN/RUN/LIST/RESTORE, or next in a target list);
        //  - listSeparator: ',' continues an ON..GOTO/GOSUB list, '-' a LIST range.
        boolean inData = false;
        boolean expectLineNumber = true;
        String listSeparator = null;
        Token previous = null;

        int i = 0;
        while (i < line.length()) {
            char currentChar = line.charAt(i);

            // Skip whitespace
            if (Character.isWhitespace(currentChar))
            {
                ++i;
                continue;
            }

            String bestMatch = null;
            String bestClass = null;
            String keywordMatch = null;

            lineNumberRecognizer.setLineNumberContext(expectLineNumber);

            // Maximal Munch
            for (TokenRecognizer recognizer : tokenRecognizers)
            {
                String recognized = recognizer.recognize(line, i);

                if (recognizer == keywordRecognizer)
                {
                    keywordMatch = recognized;
                }

                if (recognized != null)
                {
                    if (bestMatch == null || recognized.length() > bestMatch.length())
                    {
                        bestMatch = recognized;
                        bestClass = recognizer.getTokenClass();
                    }
                }
            }

            // Keyword priority: outside DATA, a crunched keyword beats a longer variable or
            // array name, and a name stops where the next crunched keyword begins.
            if (bestMatch != null && !inData && isIdentifierClass(bestClass))
            {
                if (isCrunchedKeyword(keywordMatch, line, i))
                {
                    bestMatch = keywordMatch;
                    bestClass = keywordRecognizer.getTokenClass();
                }
                else
                {
                    int cut = crunchedKeywordInside(line, i, i + bestMatch.length());
                    if (cut > i)
                    {
                        String head = line.substring(0, cut);
                        String array = arrayRecognizer.recognize(head, i);
                        String variable = variableRecognizer.recognize(head, i);
                        if (array != null && (variable == null || array.length() > variable.length()))
                        {
                            bestMatch = array;
                            bestClass = arrayRecognizer.getTokenClass();
                        }
                        else if (variable != null)
                        {
                            bestMatch = variable;
                            bestClass = variableRecognizer.getTokenClass();
                        }
                    }
                }
            }

            // A leading + or - only belongs to a number when it is unary ("A=-1", "STEP -1").
            // After an operand ("X-5", "A+1", ")-2") it is the arithmetic operator.
            if (bestMatch != null && isNumberClass(bestClass) && bestMatch.length() > 1
                    && (bestMatch.charAt(0) == '-' || bestMatch.charAt(0) == '+') && isOperand(previous))
            {
                bestMatch = bestMatch.substring(0, 1);
                bestClass = "symbol";
            }

            if (bestMatch != null)
            {
                previous = new Token(bestClass, bestMatch, lineNumber);
                tokens.add(previous);
                i += bestMatch.length();

                // --- update the line context from the token just emitted ---
                String upper = bestMatch.toUpperCase();
                boolean isKeyword = bestClass.equals(keywordRecognizer.getTokenClass());
                boolean isSymbol = bestClass.equals("symbol");
                expectLineNumber = false;

                if (isKeyword)
                {
                    if (upper.equals("DATA")) inData = true;
                    expectLineNumber = LINE_NUMBER_TRIGGERS.contains(upper);
                    listSeparator = (upper.equals("GOTO") || upper.equals("GOSUB")) ? ","
                                  : upper.equals("LIST") ? "-"
                                  : null;
                }
                else if (bestClass.equals(lineNumberRecognizer.getTokenClass()))
                {
                    // a target keeps any ON..GOTO/GOSUB or LIST list open
                }
                else if (isSymbol && bestMatch.equals(listSeparator))
                {
                    expectLineNumber = true;
                }
                else
                {
                    listSeparator = null;
                }

                if (isSymbol && bestMatch.equals(":"))
                {
                    inData = false;
                    listSeparator = null;
                }
            }
            else
            {
                // Handle unrecognized characters
                lexicalErrors.add(new LexicalError(
                    "Unrecognized character '" + currentChar + "'",
                    lineNumber,
                    i + 1,
                    i,
                    i + 1));
                ++i;
            }
        }

        lineNumberRecognizer.setLineNumberContext(null);
    }

    private static boolean isNumberClass(String tokenClass)
    {
        return "integer".equals(tokenClass) || "float".equals(tokenClass);
    }

    /** Reserved variables / constants the keyword DFA returns, which act as values. */
    private static final Set<String> VALUE_KEYWORDS = new HashSet<>(Arrays.asList(
        "st", "ti", "ti$", "status", "time", "time$", "pi", "\u03c0"
    ));

    /** True when previous is a value, so a following + or - must be a binary operator. */
    private static boolean isOperand(Token previous)
    {
        if (previous == null) return false;
        String cls = previous.getType();
        String value = previous.getValue();
        switch (cls)
        {
            case "variable":
            case "integer":
            case "float":
            case "string":
            case "line_number":
                return true;
            case "symbol":
                return value.equals(")");
            case "reserved_keyword":
                return VALUE_KEYWORDS.contains(value.toLowerCase());
            default:
                return false;
        }
    }

    private static boolean isIdentifierClass(String tokenClass)
    {
        return "variable".equals(tokenClass) || "array_identifier".equals(tokenClass);
    }

    /** True when keyword (as matched at position start) is one the ROM would crunch there. */
    private static boolean isCrunchedKeyword(String keyword, String line, int start)
    {
        if (keyword == null) return false;
        String lower = keyword.toLowerCase();
        if (CRUNCHED_KEYWORDS.contains(lower)) return true;
        int after = start + keyword.length();
        return BRACKET_KEYWORDS.contains(lower) && after < line.length() && line.charAt(after) == '(';
    }

    /** First position inside [start+1, end) where a crunched keyword begins, or -1. */
    private int crunchedKeywordInside(String line, int start, int end)
    {
        for (int j = start + 1; j < end; ++j)
        {
            if (!Character.isLetter(line.charAt(j))) continue;
            if (isCrunchedKeyword(keywordRecognizer.recognize(line, j), line, j)) return j;
        }
        return -1;
    }

    private void writeXML(String outputFilePath)
    {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(outputFilePath)))
        {
            writer.write("<TOKENSTREAM>\n");
            int id = 1;

            for (Token token : tokens)
            {
                writer.write("  <TOK>\n");
                writer.write("    <ID>" + id++ + "</ID>\n");
                writer.write("    <CLASS>" + token.getType() + "</CLASS>\n");
                writer.write("    <WORD>" + escapeXml(token.getValue()) + "</WORD>\n");
                if (token.getLine() >= 0)
                {
                    writer.write("    <LINE>" + token.getLine() + "</LINE>\n");
                }
                writer.write("  </TOK>\n");
            }

            writer.write("</TOKENSTREAM>\n");
        }
        catch (IOException e)
        {
            e.printStackTrace();
        }
    }

    private String escapeXml(String str)
    {
        if (str == null) return "";

        return str.replace("&", "&amp;")
                  .replace("<", "&lt;")
                  .replace(">", "&gt;")
                  .replace("\"", "&quot;")
                  .replace("'", "&apos;");
    }

    public List<Token> getTokens()
    {
        return this.tokens;
    }

    public List<LexicalError> getLexicalErrors()
    {
        return this.lexicalErrors;
    }

    public void clear()
    {
        this.tokens.clear();
        this.lexicalErrors.clear();
    }

    public static void main(String[] args) throws IOException
    {
        Lexer lexer = new Lexer();

        lexer.analyze("basic_program1.txt", "output.xml");
    }
}