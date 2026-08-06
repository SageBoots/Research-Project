public class TokenClassFloatTest {
    public static void main(String[] args) {
        TokenClassFloat recognizer = new TokenClassFloat();

        System.out.println("--- Starting C64 Float DFA & Bounds Tests ---\n");

        // 1. Standard Range Tests
        test(recognizer, "123.45", "Standard Decimal");
        test(recognizer, "1E38", "Large Valid Number");

        // 2. Overflow Test (C64 Max: ~1.70141183E38)
        // This should be rejected or flagged by your post-DFA bounds check
        test(recognizer, "1.71E38", "Overflow (Too Large)");
        test(recognizer, "1E40", "Overflow (Exponent Too High)");

        // 3. Underflow Test (C64 Min: ~2.93873588E-39)
        // C64 BASIC would typically treat this as 0
        test(recognizer, "1E-40", "Underflow (Result: 0)");

        // 4. Precision Limit Test (9-digit limit)
        // Syntax is accepted, but internal value would be rounded/truncated
        test(recognizer, "1.234567890123", "High Precision (Internal Truncation)");

        // 5. Signed Bounds
        test(recognizer, "-1.7E38", "Negative Near Limit (Valid)");
        test(recognizer, "-1.8E38", "Negative Overflow (Too Small)");

        // 6. Practical Shorthand
        test(recognizer, ".0000001", "Small Decimal");
        test(recognizer, "170141183", "Max Mantissa Integer");
    }

    private static void test(TokenClassFloat recognizer, String input, String testName) {
        String result = recognizer.recognize(input, 0);
        
        // Success criteria: 
        // 1. The DFA must accept the string.
        // 2. The post-DFA check must not return null (due to overflow).
        boolean accepted = (result != null);
        
        System.out.printf("Test: %-30s | %-10s | Result: %s%n", 
            testName, 
            (accepted ? "ACCEPTED" : "REJECTED"), 
            (result != null ? result : "null (OVERFLOW/INVALID)"));
    }
}