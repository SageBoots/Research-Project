public class TokenClassIntegerTest {
    public static void main(String[] args) {
        TokenClassInteger recognizer = new TokenClassInteger();

        System.out.println("--- Starting C64 Integer DFA & Bounds Tests ---\n");

        // 1. Standard Positive Integers
        test(recognizer, "123", "Standard Positive");
        test(recognizer, "0", "Zero");
        test(recognizer, "32767", "Maximum Positive Bound");

        // 2. Standard Negative Integers
        test(recognizer, "-123", "Standard Negative");
        test(recognizer, "-32768", "Minimum Negative Bound");

        // 3. Optional Leading Signs
        test(recognizer, "+500", "Explicit Positive Sign");
        test(recognizer, "007", "Leading Zeros");

        // 4. Overflow Tests (Outside 16-bit signed range)
        test(recognizer, "32768", "Positive Overflow (32767 + 1)");
        test(recognizer, "-32769", "Negative Overflow (-32768 - 1)");
        test(recognizer, "99999", "Large Out of Range");

        // 5. Invalid Numeric Formats (For Integers)
        test(recognizer, "12.3", "Invalid (Contains Decimal)");
        test(recognizer, "1E10", "Invalid (Scientific Notation)");
        test(recognizer, "A123", "Invalid (Alpha Prefix)");
        test(recognizer, "+", "Invalid (Sign Only)");

        // 6. Lexer Partial Match Test
        // An integer recognizer should stop before non-digit characters
        String input = "500ABC";
        String result = recognizer.recognize(input, 0);
        System.out.println("\nTest: Partial Recognition (Lexer Context)");
        System.out.println("   Input: " + input);
        System.out.println("   Token Found: " + result);
        System.out.println("   Status: " + ("500".equals(result) ? "PASS" : "FAIL"));
    }

    private static void test(TokenClassInteger recognizer, String input, String testName) {
        String result = recognizer.recognize(input, 0);
        
        // For these test cases, a success means the DFA matched the ENTIRE input and passed the bounds check.
        boolean accepted = (result != null && result.length() == input.length());
        
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, 
            (accepted ? "ACCEPTED" : "REJECTED"), 
            (result != null ? result : "null (OVERFLOW/INVALID)"));
    }
}