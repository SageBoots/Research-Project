public class ReservedKeywordsDFATest {
    public static void main(String[] args) {
        ReservedKeywordsDFA dfa = new ReservedKeywordsDFA();

        // --- A ---
        testKeyword(dfa, "abs");
        testKeyword(dfa, "and");
        testKeyword(dfa, "asc");
        testKeyword(dfa, "atn");

        // --- C ---
        testKeyword(dfa, "chr");
        testKeyword(dfa, "chr$");
        testKeyword(dfa, "close");
        testKeyword(dfa, "clr");
        testKeyword(dfa, "cmd");
        testKeyword(dfa, "cont");
        testKeyword(dfa, "cos");

        // --- D ---
        testKeyword(dfa, "data");
        testKeyword(dfa, "def");
        testKeyword(dfa, "dim");

        // --- E ---
        testKeyword(dfa, "end");
        testKeyword(dfa, "exp");

        // --- F ---
        testKeyword(dfa, "fn");
        testKeyword(dfa, "for");
        testKeyword(dfa, "fre");

        // --- G ---
        testKeyword(dfa, "get");
        testKeyword(dfa, "get#");
        testKeyword(dfa, "gosub");
        testKeyword(dfa, "goto");

        // --- I ---
        testKeyword(dfa, "if");
        testKeyword(dfa, "input");
        testKeyword(dfa, "input#");
        testKeyword(dfa, "int");

        // --- L ---
        testKeyword(dfa, "left");
        testKeyword(dfa, "left$");
        testKeyword(dfa, "len");
        testKeyword(dfa, "let");
        testKeyword(dfa, "list");
        testKeyword(dfa, "load");
        testKeyword(dfa, "log");

        // --- M ---
        testKeyword(dfa, "mid");
        testKeyword(dfa, "mid$");

        // --- N ---
        testKeyword(dfa, "new");
        testKeyword(dfa, "next");
        testKeyword(dfa, "not");

        // --- O ---
        testKeyword(dfa, "on");
        testKeyword(dfa, "open");
        testKeyword(dfa, "or");

        // --- P ---
        testKeyword(dfa, "peek");
        testKeyword(dfa, "poke");
        testKeyword(dfa, "pos");
        testKeyword(dfa, "print");
        testKeyword(dfa, "print#");

        // --- SHORTHAND ---
        testKeyword(dfa, "?");   // should map to PRINT
        testKeyword(dfa, "π");   // PI constant

        // --- R ---
        testKeyword(dfa, "read");
        testKeyword(dfa, "rem");
        testKeyword(dfa, "restore");
        testKeyword(dfa, "return");
        testKeyword(dfa, "right");
        testKeyword(dfa, "right$");
        testKeyword(dfa, "rnd");
        testKeyword(dfa, "run");

        // --- S ---
        testKeyword(dfa, "save");
        testKeyword(dfa, "sgn");
        testKeyword(dfa, "sin");
        testKeyword(dfa, "sqr");
        testKeyword(dfa, "status");
        testKeyword(dfa, "step");
        testKeyword(dfa, "stop");
        testKeyword(dfa, "str");
        testKeyword(dfa, "str$");
        testKeyword(dfa, "sys");

        // --- T ---
        testKeyword(dfa, "tab");
        testKeyword(dfa, "tan");
        testKeyword(dfa, "then");
        testKeyword(dfa, "time");
        testKeyword(dfa, "time$");
        testKeyword(dfa, "ti$");
        testKeyword(dfa, "to");

        // --- U ---
        testKeyword(dfa, "usr");

        // --- V ---
        testKeyword(dfa, "val");
        testKeyword(dfa, "verify");

        // --- W ---
        testKeyword(dfa, "wait");

        // --- INVALID / EDGE CASES ---
        testKeyword(dfa, "pri");      // partial
        testKeyword(dfa, "prin");     // partial
        testKeyword(dfa, "unknown");  // invalid
        testKeyword(dfa, "random");   // invalid
        testKeyword(dfa, "123");      // invalid
        testKeyword(dfa, "");         // empty
    }

    private static void testKeyword(ReservedKeywordsDFA dfa, String input) {
        String result = dfa.identifyKeyword(input);
        if (result != null) {
            System.out.println("Input '" + input + "' is a recognized keyword: " + result);
        } else {
            System.out.println("Input '" + input + "' is not a recognized keyword.");
        }
    }
}