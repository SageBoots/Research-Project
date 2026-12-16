public class TokenClassREMTest {
    public static void main(String[] args)
    {
        TokenClassREM recognizer = new TokenClassREM();

        System.out.println("--- Starting C64 REM DFA Tests ---\n");

        // Standard REM
        test(recognizer, "REM THIS IS A COMMENT", "Standard REM");

        // Case Insensitivity
        test(recognizer, "rem lowercase comment", "Lowercase rem");

        // REM with Colons
        test(recognizer, "REM PRINT X : GOTO 10", "REM with ignored code");

        // Compact code
        test(recognizer, "REMCOMMAND", "Compact REM");

        // Invalid REM
        testInvalid(recognizer, "NOT A REM", "Invalid start");
        
        // Partial match
        testInvalid(recognizer, "RE", "Incomplete REM");
    }

    private static void test(TokenClassREM recognizer, String input, String testName)
    {
        String result = recognizer.recognize(input, 0);
        boolean passed = input.equals(result);
        
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, 
            (passed ? "PASSED" : "FAILED"), 
            (result != null ? result : "null"));
    }

    private static void testInvalid(TokenClassREM recognizer, String input, String testName)
    {
        String result = recognizer.recognize(input, 0);
        boolean passed = (result == null);
        
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, 
            (passed ? "PASSED" : "FAILED"), 
            (result != null ? "Matched unexpected string" : "null"));
    }
}