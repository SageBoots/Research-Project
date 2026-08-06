public class TokenClassStringTest {
    public static void main(String[] args) {
        TokenClassString recognizer = new TokenClassString();

        System.out.println("--- Starting C64 PETSCII String DFA Tests ---\n");

        // Full PETSCII Range (Stress Test)
        StringBuilder petsciiVault = new StringBuilder("\"");
        for (int i = 1; i <= 255; i++) {
            if (i == 34) continue; 
            petsciiVault.append((char) i);
        }
        petsciiVault.append("\"");
        test(recognizer, petsciiVault.toString(), "Full PETSCII Range (1-255)");

        // Control Characters (CLR/RED/BLU)
        String controlChars = "\"" + (char)147 + (char)28 + "C64" + (char)154 + "\"";
        test(recognizer, controlChars, "Control Codes (CLR/RED/BLU)");

        // Graphic Symbols
        String graphics = "\"" + "▀▄█▌▐░▒▓ ■□▬▲△▼▽◆◇ ♠♣♥♦" + "\"";
        test(recognizer, graphics, "Graphic Symbols");

        // 4. Unclosed String (Valid in C64)
        test(recognizer, "\"UNCLOSED STRING", "Unclosed String (Valid EOL)");

        // 5. Length Constraint
        StringBuilder maxBuilder = new StringBuilder("\"");
        for(int i=0; i<255; i++) maxBuilder.append('X');
        maxBuilder.append("\"");
        test(recognizer, maxBuilder.toString(), "255 Character Limit");

        // Early Termination
        String earlyQuote = "\"PART1\"PART2";
        String result = recognizer.recognize(earlyQuote, 0);
        System.out.println("Test: Early Termination        | ACCEPTED   | Result: " + result);
        System.out.println("   Status: " + ("\"PART1\"".equals(result) ? "PASS" : "FAIL"));
    }

    private static void test(TokenClassString recognizer, String input, String testName) {
        String result = recognizer.recognize(input, 0);
        boolean passed = result != null;
        
        System.out.printf("Test: %-26s | %-10s | Result Length: %d%n", 
            testName, 
            (passed ? "ACCEPTED" : "REJECTED"), 
            (result != null ? result.length() : 0));
    }
}