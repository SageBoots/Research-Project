public class TokenClassVariableTest {
    public static void main(String[] args) {
        TokenClassVariable recognizer = new TokenClassVariable();

        System.out.println("--- Starting C64 Variable DFA Tests ---\n");

        // 1. Valid Variables
        test(recognizer, "A", "Single Letter (Float)");
        test(recognizer, "A1", "Letter + Digit");
        test(recognizer, "NAME$", "String Variable");
        test(recognizer, "TOTAL%", "Integer Variable");
        test(recognizer, "X7", "Alphanumeric");

        // 2. C64 "Long Name" Simulation
        // C64 only uses first 2 chars, but the Lexer should consume the whole word
        test(recognizer, "SCORE", "Long Name (Full Consumption)");

        // 3. Invalid Variables
        test(recognizer, "1A", "Invalid: Starts with Digit");
        test(recognizer, "$VAR", "Invalid: Starts with Suffix");
        test(recognizer, "A!", "Invalid: Illegal Character");

        // 4. Lexer Context: Variable vs Array
        // Variable recognizer should stop before '('
        String input = "LEVEL(10)";
        String result = recognizer.recognize(input, 0);
        System.out.println("\nTest: Interaction with Array Syntax");
        System.out.println("   Input:  " + input);
        System.out.println("   Result: " + result);
        System.out.println("   Status: " + ("LEVEL".equals(result) ? "PASS" : "FAIL"));
    }

    private static void test(TokenClassVariable recognizer, String input, String testName) {
        String result = recognizer.recognize(input, 0);
        boolean accepted = (result != null && result.length() == input.length());
        
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, 
            (accepted ? "ACCEPTED" : "REJECTED"), 
            (result != null ? result : "null"));
    }
}