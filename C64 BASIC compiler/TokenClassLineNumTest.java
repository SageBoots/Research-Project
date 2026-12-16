public class TokenClassLineNumTest
{
    public static void main(String[] args)
    {
        TokenClassLineNum recognizer = new TokenClassLineNum();

        System.out.println("--- Testing Context-Aware Line Numbers ---\n");

        // 1. Line Definitions (Start of Line)
        test(recognizer, "10 PRINT", 0, "Line Definition (Index 0)");

        // 2. Branching Keywords (Valid Context)
        test(recognizer, "10 GOTO 100", 8, "GOTO Reference");
        test(recognizer, "IF X THEN 500", 10, "THEN Reference");
        test(recognizer, "ON X GOSUB 1000, 2000", 11, "ON...GOSUB First Target");
        test(recognizer, "ON X GOSUB 1000, 2000", 17, "ON...GOSUB Second Target (Comma)");

        // 3. Range Operations (Valid Context)
        test(recognizer, "LIST 10-50", 5, "LIST Start Range");
        test(recognizer, "LIST 10-50", 8, "LIST End Range (Dash)");

        // 4. Assignments (Invalid Context - Should be NULL)
        // These should return null so the Integer DFA can handle them
        testInvalid(recognizer, "20 A% = 100", 8, "Assignment Value");
        testInvalid(recognizer, "POKE 32768, 0", 5, "Memory Address (POKE)");
        testInvalid(recognizer, "WAIT 1024, 1", 5, "Memory Address (WAIT)");

        // 5. Bounds and Formatting (Still enforced)
        testInvalid(recognizer, "GOTO 70000", 5, "Out of Range Reference");
        testInvalid(recognizer, "THEN 10.5", 5, "Float Lookahead");
    }

    private static void test(TokenClassLineNum recognizer, String input, int index, String testName)
    {
        String result = recognizer.recognize(input, index);
        boolean passed = (result != null);
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, (passed ? "PASSED" : "FAILED"), (result != null ? result : "null"));
    }

    private static void testInvalid(TokenClassLineNum recognizer, String input, int index, String testName)
    {
        String result = recognizer.recognize(input, index);
        boolean passed = (result == null);
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, (passed ? "PASSED" : "FAILED"), (result != null ? "Matched '" + result + "'" : "null"));
    }
}