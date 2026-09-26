import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Parser
 * ------
 * A recursive-descent parser over the flat Token stream produced by Lexer, built in the
 * same style as the reference Parser (SyntaxNode/SyntaxTree parse tree, match()-style
 * helpers, checked SyntaxError) but for C64 BASIC V2's actual structure rather than a
 * block-structured toy language.
 *
 * BASIC's line-numbered, GOTO-driven control flow isn't a clean context-free grammar the
 * way begin/end blocks are, so this parser doesn't attempt a full expression grammar --
 * expressions are consumed generically as token runs. What it *does* parse structurally
 * are exactly the constructs the four requested metrics need: FOR/NEXT pairing (with
 * nesting), IF...THEN IF...THEN chains, and GOTO/GOSUB/THEN/ON..GOTO jump targets. Those
 * metrics are computed as a side effect of a single linear pass, using a small stack for
 * open loops and recursion depth for IF chains -- the standard way compilers handle paired
 * constructs, and a natural fit here since BASIC's FOR/NEXT isn't guaranteed to be
 * perfectly block-nested at the token level the way it would be in an ALGOL-like grammar.
 *
 * Grammar (informal):
 *   PROGRAM    -> LINE*
 *   LINE       -> LINENUM STATEMENT (":" STATEMENT)*
 *   STATEMENT  -> FOR_STMT | NEXT_STMT | IF_STMT | GOTO_STMT | GOSUB_STMT | ON_STMT | OTHER
 *   FOR_STMT   -> "FOR" VAR "=" EXPR "TO" EXPR ("STEP" EXPR)?
 *   NEXT_STMT  -> "NEXT" (VAR ("," VAR)*)?
 *
 * Line starts come from the physical source line recorded on each token (the Lexer writes
 * it to the token XML), so a line ending in RUN, RESTORE or a comma is not confused with a
 * jump target. Token streams without line information fall back to guessing from the
 * previous token.
 *   IF_STMT    -> "IF" EXPR ("THEN" (LINENUM | STATEMENT) | "GOTO" LINENUM) (":" STATEMENT)*
 *                 (everything after THEN/GOTO up to the end of the line is the IF's branch,
 *                  so an IF later in that branch is nested inside it)
 *   GOTO_STMT  -> "GOTO" LINENUM
 *   GOSUB_STMT -> "GOSUB" LINENUM
 *   ON_STMT    -> "ON" EXPR ("GOTO"|"GOSUB") LINENUM ("," LINENUM)*
 *   OTHER      -> <token run up to ':' / next line / EOF>
 *   EXPR       -> <token run, consumed generically -- no expression grammar>
 */
public class Parser
{
    private final List<Token> tokens;
    private int currentTokenIndex = 0;
    private final SyntaxTree tree;
    private int nodeId = 1;
    private static final Token END_OF_TOKEN_STREAM = new Token("END", "EOF");

    // ---- structural bookkeeping for the four metrics ----
    private int currentLineNumber = -1;
    private int globalStatementCounter = 0;

    private static class OpenLoop
    {
        String varName;
        int depth;
        int statementCountAtOpen;
        int forLine;
        long openedAt;          // event sequence number of the FOR
        long closedAt;          // event sequence number of the NEXT that last closed it
        int recordIndex = -1;   // position in loopBodyLengths/loopNestingDepths once recorded
    }

    private final Deque<OpenLoop> loopStack = new ArrayDeque<>();
    private long eventSequence = 0;

    // Loops closed by a NEXT inside an IF...THEN branch. At run time such a NEXT only
    // continues the loop when the condition holds; a later NEXT for the same loop is its
    // real end, so it extends the recorded body instead of closing some outer loop.
    private final List<OpenLoop> conditionallyClosed = new ArrayList<>();

    // IF nesting: depth of the IF whose branch is being parsed (0 = not inside an IF), and
    // the deepest IF reached so far in the current chain.
    private int ifDepth = 0;
    private int chainDepth = 0;
    private final List<Integer> loopBodyLengths = new ArrayList<>();
    private final List<Integer> loopNestingDepths = new ArrayList<>();
    private final List<Integer> branchWidths = new ArrayList<>();
    private final List<Integer> jumpDistances = new ArrayList<>();
    private final List<String> syntaxErrors = new ArrayList<>();

    // Mirrors TokenClassLineNum's own trigger set: a line_number token immediately after
    // one of these (or a comma in an ON..GOTO/LIST list) is a jump TARGET, not a new
    // physical line's line-start definition.
    private static final Set<String> LINE_TARGET_TRIGGERS =
        new HashSet<>(Arrays.asList("GOTO", "GOSUB", "THEN", "RESTORE", "LIST", "DEL", "RUN"));

    public Parser(List<Token> tokens)
    {
        this.tokens = tokens;
        this.tree = new SyntaxTree();
    }

    // =====================================================================================
    // Grammar
    // =====================================================================================
    public void parseProgram() throws SyntaxError
    {
        SyntaxNode root = new SyntaxNode(nodeId++, "PROGRAM");
        tree.addRoot(root);

        while (!isAtEnd())
        {
            try
            {
                parseLine(root);
            }
            catch (SyntaxError e)
            {
                // Panic-mode recovery: note the error, skip to the next line and carry on, so
                // one bad line (often a transcription slip in a printed listing) doesn't lose
                // the metrics for the whole program.
                syntaxErrors.add(e.getMessage());
                ifDepth = 0;
                while (!isAtEnd() && !isLineStart()) advance();
            }
        }
        // Loops still open at EOF (an unterminated FOR) are simply not counted -- only
        // well-matched FOR/NEXT pairs contribute to the averages.
    }

    private void parseLine(SyntaxNode parent) throws SyntaxError
    {
        if (!isLineStart())
        {
            advance(); // defensive recovery: never spin forever on unexpected input
            return;
        }

        int lineNum = Integer.parseInt(currentToken().getValue());
        currentLineNumber = lineNum;

        SyntaxNode lineNode = new SyntaxNode(nodeId++, "LINE " + lineNum, false);
        parent.addChild(lineNode);
        lineNode.addChild(new SyntaxNode(nodeId++, currentToken().getValue(), true));
        advance();

        parseStatementList(lineNode);
    }

    private void parseStatementList(SyntaxNode parent) throws SyntaxError
    {
        if (isAtEnd() || isLineStart()) return;

        parseStatement(parent);
        while (isSymbol(":"))
        {
            advance();
            if (isAtEnd() || isLineStart()) return;
            parseStatement(parent);
        }
    }

    private void parseStatement(SyntaxNode parent) throws SyntaxError
    {
        globalStatementCounter++;

        String kw = keywordOrNull();
        if ("FOR".equals(kw)) { parseFor(parent); return; }
        if ("NEXT".equals(kw)) { parseNext(parent); return; }
        if ("IF".equals(kw)) { parseIf(parent, ifDepth + 1); return; }
        if ("GOTO".equals(kw)) { parseGoto(parent); return; }
        if ("GOSUB".equals(kw)) { parseGosub(parent); return; }
        if ("ON".equals(kw)) { parseOnGoto(parent); return; }
        parseOtherStatement(parent);
    }

    // ---- FOR / NEXT -----------------------------------------------------------------------
    private void parseFor(SyntaxNode parent) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(nodeId++, "FOR_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "FOR");

        if (!isVariable())
            throw new SyntaxError("Expected loop variable after FOR near line " + currentLineNumber);
        String varName = currentToken().getValue();
        node.addChild(new SyntaxNode(nodeId++, "VAR:" + varName, true));
        advance();

        matchSymbol(node, "=");
        skipExpressionUntil(node, Set.of("TO"));
        matchKeyword(node, "TO");
        skipExpressionUntil(node, Set.of("STEP"));
        if (isKeyword("STEP"))
        {
            matchKeyword(node, "STEP");
            skipExpressionUntil(node, Set.of());
        }

        // C64 semantics: a FOR on a variable that already has an open loop replaces that
        // loop (and abandons any loops opened inside it) instead of nesting a new one.
        OpenLoop existing = findOpenLoop(varName);
        if (existing != null)
        {
            while (loopStack.peek() != existing) discardLoop(loopStack.pop());
            discardLoop(loopStack.pop());
        }
        conditionallyClosed.removeIf(l -> sameVariable(l.varName, varName));

        OpenLoop loop = new OpenLoop();
        loop.varName = varName;
        loop.depth = loopStack.size() + 1;
        loop.statementCountAtOpen = globalStatementCounter;
        loop.forLine = currentLineNumber;
        loop.openedAt = ++eventSequence;
        loopStack.push(loop);
    }

    private void parseNext(SyntaxNode parent) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(nodeId++, "NEXT_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "NEXT");

        List<String> names = new ArrayList<>();
        if (isVariable())
        {
            names.add(currentToken().getValue());
            node.addChild(new SyntaxNode(nodeId++, "VAR:" + currentToken().getValue(), true));
            advance();
            while (isSymbol(","))
            {
                advance();
                if (isVariable())
                {
                    names.add(currentToken().getValue());
                    node.addChild(new SyntaxNode(nodeId++, "VAR:" + currentToken().getValue(), true));
                    advance();
                }
            }
        }

        boolean conditional = ifDepth > 0;
        if (names.isEmpty()) closeInnermostLoop(conditional);
        else for (String name : names) closeNamedLoop(name, conditional);
    }

    /** Unnamed NEXT: the innermost loop -- including one an earlier conditional NEXT closed. */
    private void closeInnermostLoop(boolean conditional)
    {
        OpenLoop reopened = conditionallyClosed.isEmpty() ? null
                          : conditionallyClosed.get(conditionallyClosed.size() - 1);
        OpenLoop top = loopStack.peek();
        if (reopened != null && (top == null || reopened.closedAt > top.openedAt))
        {
            extendLoop(reopened, conditional);
        }
        else if (top != null)
        {
            closeLoop(loopStack.pop(), conditional);
        }
        // otherwise NEXT WITHOUT FOR: nothing to close
    }

    /** NEXT name: that loop (abandoning loops opened inside it), or a later end for a loop a
     *  conditional NEXT already closed. A name with no loop at all closes nothing. */
    private void closeNamedLoop(String name, boolean conditional)
    {
        OpenLoop open = findOpenLoop(name);
        if (open != null)
        {
            while (loopStack.peek() != open) discardLoop(loopStack.pop());
            closeLoop(loopStack.pop(), conditional);
            return;
        }
        for (int i = conditionallyClosed.size() - 1; i >= 0; --i)
        {
            if (sameVariable(conditionallyClosed.get(i).varName, name))
            {
                extendLoop(conditionallyClosed.get(i), conditional);
                return;
            }
        }
    }

    private OpenLoop findOpenLoop(String name)
    {
        for (OpenLoop loop : loopStack)
            if (sameVariable(loop.varName, name)) return loop;
        return null;
    }

    /** C64 BASIC only distinguishes the first two characters of a name (plus its $ or % type),
     *  so COUNT and CO are the same loop variable. */
    private static boolean sameVariable(String a, String b)
    {
        return a != null && b != null && significantName(a).equals(significantName(b));
    }

    private static String significantName(String name)
    {
        String upper = name.toUpperCase();
        String suffix = "";
        if (upper.endsWith("(")) upper = upper.substring(0, upper.length() - 1);
        if (upper.endsWith("$") || upper.endsWith("%"))
        {
            suffix = upper.substring(upper.length() - 1);
            upper = upper.substring(0, upper.length() - 1);
        }
        return (upper.length() > 2 ? upper.substring(0, 2) : upper) + suffix;
    }

    private void closeLoop(OpenLoop loop, boolean conditional)
    {
        loop.recordIndex = loopBodyLengths.size();
        loopBodyLengths.add(currentBodyLength(loop));
        loopNestingDepths.add(loop.depth);
        loop.closedAt = ++eventSequence;
        forgetLoopsNestedIn(loop);
        if (conditional) conditionallyClosed.add(loop);
    }

    private void extendLoop(OpenLoop loop, boolean conditional)
    {
        loopBodyLengths.set(loop.recordIndex, currentBodyLength(loop));
        loop.closedAt = ++eventSequence;
        forgetLoopsNestedIn(loop);
        if (!conditional) conditionallyClosed.remove(loop); // this NEXT is the loop's real end
    }

    /** A loop abandoned without its own NEXT (C64 discards it); not counted, like loops left open at EOF. */
    private void discardLoop(OpenLoop loop)
    {
        forgetLoopsNestedIn(loop);
    }

    /** Conditionally closed loops inside this loop's region can no longer be extended. */
    private void forgetLoopsNestedIn(OpenLoop outer)
    {
        conditionallyClosed.removeIf(l -> l != outer && l.openedAt > outer.openedAt);
    }

    private int currentBodyLength(OpenLoop loop)
    {
        // globalStatementCounter was already bumped for the NEXT statement itself when
        // this is called (parseStatement increments before dispatch), so back it out to
        // measure only what's strictly between the FOR and this NEXT.
        return Math.max(0, (globalStatementCounter - 1) - loop.statementCountAtOpen);
    }

    // ---- IF / THEN chains -------------------------------------------------------------------
    private void parseIf(SyntaxNode parent, int depth) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(nodeId++, "IF_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "IF");
        skipExpressionUntil(node, Set.of("THEN", "GOTO"));

        chainDepth = (depth == 1) ? 1 : Math.max(chainDepth, depth);
        int enclosingDepth = ifDepth;
        ifDepth = depth;
        try
        {
            if (isKeyword("GOTO"))
            {
                // IF cond GOTO n -- valid V2 shorthand for IF cond THEN n
                matchKeyword(node, "GOTO");
                if (!isLineNumberToken())
                    throw new SyntaxError("Expected line number after IF...GOTO near line " + currentLineNumber);
                parseImpliedGoto(node);
            }
            else
            {
                matchKeyword(node, "THEN");
                if (isLineNumberToken()) parseImpliedGoto(node);
                else if (!isAtEnd() && !isLineStart() && !isSymbol(":")) parseStatement(node);
            }

            // Everything else up to the end of the line only runs when the condition holds,
            // so it belongs to this IF's branch; an IF found here nests one level deeper.
            while (isSymbol(":"))
            {
                advance();
                if (isAtEnd() || isLineStart()) break;
                parseStatement(node);
            }
        }
        finally
        {
            ifDepth = enclosingDepth;
        }

        // The outermost IF records its chain's width: how deep the IF nesting went.
        if (depth == 1) branchWidths.add(chainDepth);
    }

    private void parseImpliedGoto(SyntaxNode node)
    {
        int target = Integer.parseInt(currentToken().getValue());
        node.addChild(new SyntaxNode(nodeId++, "IMPLIED_GOTO:" + target, true));
        advance();
        recordJump(target);
    }

    // ---- GOTO / GOSUB / ON..GOTO -------------------------------------------------------------
    private void parseGoto(SyntaxNode parent) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(nodeId++, "GOTO_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "GOTO");
        if (!isLineNumberToken())
            throw new SyntaxError("Expected line number after GOTO near line " + currentLineNumber);
        int target = Integer.parseInt(currentToken().getValue());
        node.addChild(new SyntaxNode(nodeId++, String.valueOf(target), true));
        advance();
        recordJump(target);
    }

    private void parseGosub(SyntaxNode parent) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(nodeId++, "GOSUB_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "GOSUB");
        if (!isLineNumberToken())
            throw new SyntaxError("Expected line number after GOSUB near line " + currentLineNumber);
        int target = Integer.parseInt(currentToken().getValue());
        node.addChild(new SyntaxNode(nodeId++, String.valueOf(target), true));
        advance();
        recordJump(target);
    }

    private void parseOnGoto(SyntaxNode parent) throws SyntaxError
    {
        // ON <expr> GOTO/GOSUB n1,n2,... -- each target is its own jump-distance sample.
        // Not one of the four requested metrics on its own, but GOTO/GOSUB with multiple
        // targets is common enough in this corpus that skipping it would silently under-
        // count jump distances on real programs, so it's folded into the same bookkeeping.
        SyntaxNode node = new SyntaxNode(nodeId++, "ON_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "ON");
        skipExpressionUntil(node, Set.of("GOTO", "GOSUB"));
        boolean isGotoForm = isKeyword("GOTO");
        matchKeyword(node, isGotoForm ? "GOTO" : "GOSUB");

        if (!isLineNumberToken())
            throw new SyntaxError("Expected line number list after ON..." + (isGotoForm ? "GOTO" : "GOSUB")
                + " near line " + currentLineNumber);
        while (isLineNumberToken())
        {
            int target = Integer.parseInt(currentToken().getValue());
            node.addChild(new SyntaxNode(nodeId++, String.valueOf(target), true));
            advance();
            recordJump(target);
            if (isSymbol(",")) advance(); else break;
        }
    }

    private void recordJump(int targetLine)
    {
        jumpDistances.add(currentLineNumber - targetLine);
    }

    // ---- generic / fallback -----------------------------------------------------------------
    private void parseOtherStatement(SyntaxNode parent) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(nodeId++, "STATEMENT", false);
        parent.addChild(node);
        if (isAtEnd() || isLineStart() || isSymbol(":")) return;
        skipExpressionUntil(node, Set.of());
    }

    // =====================================================================================
    // Token-stream helpers
    // =====================================================================================
    private boolean isAtEnd()
    {
        return currentTokenIndex >= tokens.size();
    }

    private Token currentToken()
    {
        return isAtEnd() ? END_OF_TOKEN_STREAM : tokens.get(currentTokenIndex);
    }

    private void advance()
    {
        if (!isAtEnd()) currentTokenIndex++;
    }

    private boolean isLineStart()
    {
        if (isAtEnd()) return false;
        Token t = currentToken();
        if (!t.getType().equalsIgnoreCase("line_number")) return false;
        if (currentTokenIndex == 0) return true;
        Token prev = tokens.get(currentTokenIndex - 1);

        // With source line information, a line starts exactly where a line number is the
        // first token on its physical line.
        if (t.getLine() >= 0 && prev.getLine() >= 0) return t.getLine() != prev.getLine();

        // Fallback for token streams without line information: guess from the previous token.
        if (prev.getType().equalsIgnoreCase("reserved_keyword")
            && LINE_TARGET_TRIGGERS.contains(prev.getValue().toUpperCase())) return false;
        if (prev.getType().equalsIgnoreCase("symbol") && prev.getValue().equals(",")) return false;
        return true;
    }

    private boolean isLineNumberToken()
    {
        return !isAtEnd() && currentToken().getType().equalsIgnoreCase("line_number");
    }

    private boolean isVariable()
    {
        return !isAtEnd() && (currentToken().getType().equalsIgnoreCase("variable")
            || currentToken().getType().equalsIgnoreCase("array_identifier"));
    }

    private boolean isSymbol(String sym)
    {
        return !isAtEnd() && currentToken().getType().equalsIgnoreCase("symbol")
            && currentToken().getValue().equals(sym);
    }

    private String keywordOrNull()
    {
        if (isAtEnd()) return null;
        Token t = currentToken();
        if (!t.getType().equalsIgnoreCase("reserved_keyword")) return null;
        return t.getValue().toUpperCase();
    }

    private boolean isKeyword(String kw)
    {
        String k = keywordOrNull();
        return k != null && k.equals(kw);
    }

    private void matchKeyword(SyntaxNode parent, String expected) throws SyntaxError
    {
        if (!isKeyword(expected))
            throw new SyntaxError("Expected " + expected + " but found '" + currentToken().getValue()
                + "' near line " + currentLineNumber);
        parent.addChild(new SyntaxNode(nodeId++, expected, true));
        advance();
    }

    private void matchSymbol(SyntaxNode parent, String expected) throws SyntaxError
    {
        if (!isSymbol(expected))
            throw new SyntaxError("Expected '" + expected + "' but found '" + currentToken().getValue()
                + "' near line " + currentLineNumber);
        parent.addChild(new SyntaxNode(nodeId++, expected, true));
        advance();
    }

    /** Consumes tokens generically (as EXPR) until a stopping keyword, ':', a new line, or EOF. */
    private void skipExpressionUntil(SyntaxNode node, Set<String> stopKeywords) throws SyntaxError
    {
        while (!isAtEnd() && !isLineStart() && !isSymbol(":"))
        {
            String kw = keywordOrNull();
            if (kw != null && stopKeywords.contains(kw)) return;
            node.addChild(new SyntaxNode(nodeId++, currentToken().getValue(), true));
            advance();
        }
    }

    // =====================================================================================
    // Metrics
    // =====================================================================================
    public double getAverageLoopBodyLength() { return average(loopBodyLengths); }
    public double getAverageNestingDepth()   { return average(loopNestingDepths); }
    public double getAverageBranchingWidth() { return average(branchWidths); }
    public double getAverageJumpDistance()   { return average(jumpDistances); }

    public int getLoopCount()   { return loopBodyLengths.size(); }
    public int getBranchCount() { return branchWidths.size(); }
    public int getJumpCount()   { return jumpDistances.size(); }

    public List<Integer> getLoopBodyLengths()   { return loopBodyLengths; }
    public List<Integer> getLoopNestingDepths() { return loopNestingDepths; }
    public List<Integer> getBranchWidths()      { return branchWidths; }
    public List<Integer> getJumpDistances()     { return jumpDistances; }

    /** Syntax errors met while parsing; each one skipped the rest of its line. */
    public List<String> getSyntaxErrors()       { return syntaxErrors; }

    private double average(List<Integer> values)
    {
        if (values.isEmpty()) return 0.0;
        long sum = 0;
        for (int v : values) sum += v;
        return (double) sum / values.size();
    }

    public String generateStructuralReport()
    {
        StringBuilder sb = new StringBuilder();
        sb.append("[CODE STRUCTURE - PARSED]\n");
        sb.append(String.format("  Loop Body Length (avg over %d loop(s)): %.2f statement(s)  %s%n",
            getLoopCount(), getAverageLoopBodyLength(), loopBodyLengths));
        sb.append(String.format("  Nesting Depth    (avg over %d loop(s)): %.2f  %s%n",
            getLoopCount(), getAverageNestingDepth(), loopNestingDepths));
        sb.append(String.format("  Branching Width  (avg over %d IF-chain(s)): %.2f  %s%n",
            getBranchCount(), getAverageBranchingWidth(), branchWidths));
        sb.append(String.format("  Jump Distance    (avg over %d GOTO/GOSUB/THEN/ON-target(s)): %.2f line(s)  %s%n",
            getJumpCount(), getAverageJumpDistance(), jumpDistances));
        if (!syntaxErrors.isEmpty())
            sb.append(String.format("  Syntax errors (rest of line skipped): %d  %s%n", syntaxErrors.size(), syntaxErrors));
        return sb.toString();
    }

    // =====================================================================================
    public String printTree(SyntaxNode node, int level)
    {
        String indent = " ".repeat(level * 2);
        StringBuilder result = new StringBuilder(indent + node.getSymbol() + "\n");
        for (SyntaxNode child : node.getChildren())
            result.append(printTree(child, level + 1));
        return result.toString();
    }

    public SyntaxTree getSyntaxTree()
    {
        return tree;
    }
}