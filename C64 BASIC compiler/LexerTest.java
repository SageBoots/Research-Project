import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.List;

public class LexerTest
{
    public static void main(String[] args)
    {
        Lexer lexer = new Lexer();

        String inputFilePath = "basic_program.txt";

        System.out.println("--- C64 BASIC Lexical Analysis ---");
        System.out.println("Source File: " + inputFilePath + "\n");

        try (BufferedReader reader = new BufferedReader(new FileReader(inputFilePath)))
        {
            String line;
            int lineCount = 0;

            while ((line = reader.readLine()) != null)
            {
                ++lineCount;
                
                // Show original code
                System.out.println("LINE " + lineCount + ": " + line);
                System.out.println("-".repeat(50));

                // Process the line
                lexer.clear();
                lexer.tokenizeLine(line, lineCount);
                List<Token> tokens = lexer.getTokens();

                // Lexical breakdown
                System.out.printf("%-20s | %-15s%n", "TOKEN CLASS", "LEXEME");
                System.out.println("--------------------------------------------------");
                
                if (tokens.isEmpty())
                {
                    System.out.println("(No tokens found or empty line)");
                }
                else
                {
                    for (Token t : tokens)
                    {
                        System.out.printf("%-20s | %-15s%n", t.getType(), t.getValue());
                    }
                }
                System.out.println();
            }

        }
        catch (IOException e)
        {
            System.err.println("Error reading the file: " + e.getMessage());
        }

        System.out.println("--- Analysis Complete ---");

        /*System.out.println("--- Starting Lexer Tests with Line Number Support ---\n");

        // Standard Line Number
        // Should identify "10" as line_number
        testCase(lexer, "Valid Line Number", "10 PRINT \"HELLO\"");

        // Line Number Range Limits
        testCase(lexer, "Line Number Boundaries", "0 PRINT : 65535 END : 65536 STOP");

        // Semantic Position Rule
        testCase(lexer, "Position Validation", "100 GOTO 200");

        // Mixed Literals and Variables
        testCase(lexer, "Assignment and Logic", "20 A% = 5 + 10 : IF A% > 10 THEN PRINT \"WIN\"");

        // Complex Remarks
        testCase(lexer, "Line Numbers in Remarks", "30 REM THIS 40 IS NOT A LINE NUMBER");

        // Scientific Notation and Floats
        testCase(lexer, "Numerical Types", "40 X = 1.2E+10 + .5");

        System.out.println("--- All Tests Completed ---");*/
    }

    private static void testCase(Lexer lexer, String testName, String input)
    {
        System.out.println("Test: " + testName);
        System.out.println("Input: " + input);
        
        lexer.clear();
        lexer.tokenizeLine(input, 1);
        List<Token> tokens = lexer.getTokens();

        System.out.printf("%-20s | %-15s%n", "TOKEN CLASS", "LEXEME");
        System.out.println("---------------------------------------");
        
        for (Token t : tokens)
        {
            System.out.printf("%-20s | %-15s%n", t.getType(), t.getValue());
        }

        System.out.println();
    }
}