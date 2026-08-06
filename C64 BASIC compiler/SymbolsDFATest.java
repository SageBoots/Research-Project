public class SymbolsDFATest {
    public static void main(String[] args) {
        SymbolsDFA recognizer = new SymbolsDFA();
        
        // Test strings including complex C64 operators
        String[] testInputs = { "<>", "<=", ">=", "+", ":", "(", "^" };

        System.out.println("--- C64 Symbols Test ---");
        for (String input : testInputs) {
            String result = recognizer.recognize(input, 0);
            System.out.println("Input: " + input + " -> Recognized: " + result);
        }

        // Test multi-symbol string (Lexer Simulation)
        String combined = "A<>B";
        System.out.println("\n--- Lexer Simulation (A<>B) ---");
        // We simulate the lexer finding the symbol at index 1
        String sym = recognizer.recognize(combined, 1); 
        System.out.println("Found symbol at index 1: " + sym); // Should find "<>"
    }
}