import java.io.*;
import java.util.*;

public class Lexer
{
    private List<TokenRecognizer> tokenRecognizers;
    private List<Token> tokens;
    private List<LexicalError> lexicalErrors;

    public Lexer()
    {
        this.tokenRecognizers = new ArrayList<>();
        this.tokens = new ArrayList<>();
        this.lexicalErrors = new ArrayList<>();


        tokenRecognizers.add(new TokenClassLineNum());
        tokenRecognizers.add(new TokenClassREM());
        tokenRecognizers.add(new TokenClassString());
        tokenRecognizers.add(new ReservedKeywordsDFA());
        tokenRecognizers.add(new TokenClassArray());
        tokenRecognizers.add(new TokenClassVariable());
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

            // Maximal Munch
            for (TokenRecognizer recognizer : tokenRecognizers)
            {
                String recognized = recognizer.recognize(line, i);
                
                if (recognized != null)
                {
                    if (bestMatch == null || recognized.length() > bestMatch.length())
                    {
                        bestMatch = recognized;
                        bestClass = recognizer.getTokenClass();
                    }
                }
            }

            if (bestMatch != null)
            {
                tokens.add(new Token(bestClass, bestMatch));
                i += bestMatch.length();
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