import java.util.ArrayList;
import java.util.List;

/**
 * Checks the Parser's four structural metrics (loop body length, nesting depth, branching
 * width, jump distance) on small programs with hand-computed expected values, including
 * the C64 constructs real listings use: IF...GOTO without THEN, lines ending in RUN,
 * RESTORE or a comma, early conditional NEXTs, and FOR re-using an open loop variable.
 */
public class ParserTest
{
    private static int passed = 0, failed = 0;

    public static void main(String[] args)
    {
        System.out.println("--- Parser Metric Tests ---\n");

        // 1. Loops
        test("Simple loop", "loops=[1] depths=[1] branches=[] jumps=[]",
             "10 FOR I=1 TO 10", "20 PRINT I", "30 NEXT I");
        test("Nested loops", "loops=[1, 3] depths=[2, 1] branches=[] jumps=[]",
             "10 FOR I=1 TO 3:FOR J=1 TO 3", "20 PRINT I*J", "30 NEXT J:NEXT I");
        test("NEXT J,I closes both", "loops=[1, 2] depths=[2, 1] branches=[] jumps=[]",
             "10 FOR I=1 TO 3:FOR J=1 TO 3:PRINT:NEXT J,I");
        test("Crunched loop", "loops=[1] depths=[1] branches=[] jumps=[]",
             "230 fori=0to511:pokepl%+i,peek(32768+i):next");

        // 2. Jumps: LineX - Y (negative = forward, positive = backward)
        test("GOTO / GOSUB / THEN n", "loops=[] depths=[] branches=[1] jumps=[50, -90, 20]",
             "100 GOTO 50", "110 GOSUB 200", "120 IF X THEN 100");
        test("ON..GOTO list", "loops=[] depths=[] branches=[] jumps=[-90, -190]",
             "10 ON X GOTO 100,200");

        // 3. Bug 1: IF cond GOTO n (no THEN) is valid C64 BASIC
        test("IF...GOTO without THEN", "loops=[] depths=[] branches=[1] jumps=[-20]",
             "10 IF A=1 GOTO 30", "20 PRINT", "30 END");

        // 4. Bug 2: a line ending in RESTORE, RUN or ',' must not swallow the next line
        test("Line ending in RESTORE", "loops=[1] depths=[1] branches=[] jumps=[]",
             "10 RESTORE", "20 FOR I=1 TO 5:READ A:NEXT", "30 END");
        test("Line ending in RUN", "loops=[0] depths=[1] branches=[1] jumps=[]",
             "10 IF A=1 THEN RUN", "20 FOR I=1 TO 2:NEXT");
        test("Line ending in ','", "loops=[1] depths=[1] branches=[] jumps=[]",
             "10 PRINT A,", "20 FOR I=1 TO 2:PRINT:NEXT");
        test("LIST range on one line", "loops=[1] depths=[1] branches=[] jumps=[]",
             "10 LIST 100-200", "20 FOR I=1 TO 2:PRINT:NEXT");

        // 5. Bug 3: early conditional NEXT, then the loop's real NEXT
        test("Named early NEXT, then real NEXT", "loops=[4, 6] depths=[2, 1] branches=[1] jumps=[-10]",
             "10 FOR J=1 TO 2", "20 FOR I=1 TO 9:IF A(I)=0 THEN NEXT I:GOTO 30",
             "25 PRINT I:NEXT I", "30 NEXT J");
        test("Unnamed early NEXT, then real NEXT", "loops=[3, 5] depths=[2, 1] branches=[1] jumps=[]",
             "10 FOR J=1 TO 2", "20 FOR I=1 TO 9:IF A(I)=0 THEN NEXT",
             "30 PRINT I:NEXT", "40 NEXT J");
        test("Search loop, then sibling loop", "loops=[1, 1] depths=[1, 1] branches=[1] jumps=[-80]",
             "10 FOR I=1 TO 9:IF A(I)<>X THEN NEXT:PRINT \"NONE\":GOTO 90",
             "20 FOR K=1 TO 3:PRINT K:NEXT K");
        test("NEXT without FOR closes nothing", "loops=[1] depths=[1] branches=[] jumps=[]",
             "10 NEXT I", "20 FOR K=1 TO 3:PRINT K:NEXT K");

        // 6. Bug 4: FOR on an already-open variable replaces that loop (C64 semantics)
        test("Conditional re-FOR on same variable", "loops=[1, 0] depths=[1, 1] branches=[1] jumps=[]",
             "10 FOR I=1 TO 5", "20 IF X THEN FOR I=5 TO 1 STEP -1", "30 PRINT I", "40 NEXT",
             "50 FOR J=1 TO 2:NEXT J");

        test("Only 2 name characters count (COUNT = CO)", "loops=[1] depths=[1] branches=[] jumps=[]",
             "10 FOR COUNT=1 TO 5", "20 PRINT COUNT", "30 NEXT CO");

        // 7. Bug 5: later IFs in the same THEN branch are nested (one chain)
        test("IF chain", "loops=[] depths=[] branches=[2] jumps=[]",
             "10 IF A=1 THEN IF B=2 THEN PRINT \"X\"");
        test("Later IF in the THEN branch", "loops=[] depths=[] branches=[2] jumps=[]",
             "10 IF A=1 THEN PRINT:IF B=2 THEN PRINT");
        test("Three levels, mixed forms", "loops=[] depths=[] branches=[3] jumps=[]",
             "10 IF A THEN IF B THEN PRINT:IF C THEN PRINT");
        test("Separate lines are separate chains", "loops=[] depths=[] branches=[1, 1] jumps=[]",
             "10 IF A=1 THEN PRINT", "20 IF B=2 THEN PRINT");

        // 8. Token streams without line information still parse (fallback heuristic)
        testWithoutLineInfo("No line info: GOTO then next line", "loops=[] depths=[] branches=[] jumps=[-10]",
             "10 GOTO 20", "20 END");

        System.out.println("\n" + passed + " passed, " + failed + " failed");
    }

    private static void test(String name, String expected, String... lines)
    {
        check(name, expected, lex(lines));
    }

    private static void testWithoutLineInfo(String name, String expected, String... lines)
    {
        List<Token> stripped = new ArrayList<>();
        for (Token t : lex(lines)) stripped.add(new Token(t.getType(), t.getValue()));
        check(name, expected, stripped);
    }

    private static List<Token> lex(String... lines)
    {
        Lexer lexer = new Lexer();
        for (int i = 0; i < lines.length; i++) lexer.tokenizeLine(lines[i], i + 1);
        return lexer.getTokens();
    }

    private static void check(String name, String expected, List<Token> tokens)
    {
        Parser parser = new Parser(tokens);
        String actual;
        try
        {
            parser.parseProgram();
            actual = "loops=" + parser.getLoopBodyLengths() + " depths=" + parser.getLoopNestingDepths()
                   + " branches=" + parser.getBranchWidths() + " jumps=" + parser.getJumpDistances();
        }
        catch (SyntaxError e)
        {
            actual = "SyntaxError: " + e.getMessage();
        }

        boolean ok = actual.equals(expected);
        if (ok) passed++; else failed++;
        System.out.printf("Test: %-38s | %s%n", name, ok ? "PASS" : "FAIL");
        if (!ok)
        {
            System.out.println("   Expected: " + expected);
            System.out.println("   Actual:   " + actual);
        }
    }
}
