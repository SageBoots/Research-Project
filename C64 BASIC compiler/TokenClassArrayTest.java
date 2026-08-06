public class TokenClassArrayTest {
    public static void main(String[] args) {
        TokenClassArray recognizer = new TokenClassArray();

        System.out.println("--- Starting C64 Array & Content Transition Tests ---\n");

        // 1. Multi-Dimensional Array Identification
        // The lexer only cares about the start: Name + (
        test(recognizer, "MATRIX(5,5)", "MATRIX(", "Multi-Dimensional Float");
        test(recognizer, "NAMES$(100)", "NAMES$(", "Large String Array");

        // 2. Variable-Based Indexing
        // Testing if it stops correctly at the variable index
        test(recognizer, "A%(I,J)", "A%(", "Integer Array with Var Index");

        // 3. Nested Expressions in Contents
        // C64 BASIC allows math inside the parentheses: A(X+1*2)
        test(recognizer, "SCR(X+Y*40)", "SCR(", "Array with Expression Index");

        // 4. Content Delimiter Check
        // Ensure the recognizer doesn't accidentally swallow the comma or indices
        String multiDim = "VOICE(1,15,255)";
        String result = recognizer.recognize(multiDim, 0);
        System.out.println("Test: Multi-index Delimiter Check");
        System.out.println("   Input:  " + multiDim);
        System.out.println("   Result: " + result);
        System.out.println("   Status: " + ("VOICE(".equals(result) ? "PASS" : "FAIL (Swallowed contents)"));

        // 5. C64 "Same Name" Collision Test
        // C64 only uses first 2 chars. Test if recognizer allows longer names 
        // (the Parser/Symbol Table will handle the collision later).
        test(recognizer, "APPLE(", "APPLE(", "Long Name 1");
        test(recognizer, "APRICOT(", "APRICOT(", "Long Name 2");
    }

    private static void test(TokenClassArray recognizer, String input, String expected, String testName) {
        String result = recognizer.recognize(input, 0);
        boolean passed = expected.equals(result);
        
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, 
            (passed ? "SUCCESS" : "FAILED"), 
            (result != null ? result : "null"));
    }
}