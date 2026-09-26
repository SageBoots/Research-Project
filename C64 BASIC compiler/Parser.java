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
 *   IF_STMT    -> "IF" EXPR "THEN" (LINENUM | IF_STMT | STATEMENT (":" STATEMENT)*)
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
    }

    private final Deque<OpenLoop> loopStack = new ArrayDeque<>();
    private final List<Integer> loopBodyLengths = new ArrayList<>();
    private final List<Integer> loopNestingDepths = new ArrayList<>();
    private final List<Integer> branchWidths = new ArrayList<>();
    private final List<Integer> jumpDistances = new ArrayList<>();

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
            parseLine(root);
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
        if ("IF".equals(kw)) { parseIf(parent, 1); return; }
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

        OpenLoop loop = new OpenLoop();
        loop.varName = varName;
        loop.depth = loopStack.size() + 1;
        loop.statementCountAtOpen = globalStatementCounter;
        loop.forLine = currentLineNumber;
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

        if (names.isEmpty()) closeOneLoop();
        else for (String name : names) closeLoopsUntilNamed(name);
    }

    private void closeOneLoop()
    {
        if (!loopStack.isEmpty()) recordClosedLoop(loopStack.pop());
    }

    private void closeLoopsUntilNamed(String name)
    {
        while (!loopStack.isEmpty())
        {
            OpenLoop loop = loopStack.pop();
            recordClosedLoop(loop);
            if (loop.varName != null && loop.varName.equalsIgnoreCase(name)) break;
        }
    }

    private void recordClosedLoop(OpenLoop loop)
    {
        // globalStatementCounter was already bumped for the NEXT statement itself when
        // this is called (parseStatement increments before dispatch), so back it out to
        // measure only what's strictly between the FOR and this NEXT.
        int bodyLength = (globalStatementCounter - 1) - loop.statementCountAtOpen;
        loopBodyLengths.add(Math.max(0, bodyLength));
        loopNestingDepths.add(loop.depth);
    }

    // ---- IF / THEN chains -------------------------------------------------------------------
    private void parseIf(SyntaxNode parent, int chainWidth) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(nodeId++, "IF_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "IF");
        skipExpressionUntil(node, Set.of("THEN"));
        matchKeyword(node, "THEN");

        if (isLineNumberToken())
        {
            int target = Integer.parseInt(currentToken().getValue());
            node.addChild(new SyntaxNode(nodeId++, "IMPLIED_GOTO:" + target, true));
            advance();
            recordJump(target);
            branchWidths.add(chainWidth);
            return;
        }

        if (isKeyword("IF"))
        {
            // Nested IF -- extends the chain. The recursive call's own base case is what
            // records the chain's total width exactly once; nothing to add at this level.
            parseIf(node, chainWidth + 1);
            return;
        }

        parseStatement(node);
        while (isSymbol(":"))
        {
            advance();
            if (isAtEnd() || isLineStart()) break;
            parseStatement(node);
        }
        branchWidths.add(chainWidth);
    }

    // ---- GOTO / GOSUB / ON..GOTO -------------------------------------------------------------
    private void parseGoto(SyntaxNode parent) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(++nodeId, "GOTO_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "GOTO");
        if (!isLineNumberToken())
            throw new SyntaxError("Expected line number after GOTO near line " + currentLineNumber);
        int target = Integer.parseInt(currentToken().getValue());
        node.addChild(new SyntaxNode(++nodeId, String.valueOf(target), true));
        advance();
        recordJump(target);
    }

    private void parseGosub(SyntaxNode parent) throws SyntaxError
    {
        SyntaxNode node = new SyntaxNode(++nodeId, "GOSUB_STMT", false);
        parent.addChild(node);
        matchKeyword(node, "GOSUB");
        if (!isLineNumberToken())
            throw new SyntaxError("Expected line number after GOSUB near line " + currentLineNumber);
        int target = Integer.parseInt(currentToken().getValue());
        node.addChild(new SyntaxNode(++nodeId, String.valueOf(target), true));
        advance();
        recordJump(target);
    }

    private void parseOnGoto(SyntaxNode parent) throws SyntaxError
    {
        // ON <expr> GOTO/GOSUB n1,n2,... -- each target is its own jump-distance sample.
        // Not one of the four requested metrics on its own, but GOTO/GOSUB with multiple
        // targets is common enough in this corpus that skipping it would silently under-
        // count jump distances on real programs, so it's folded into the same bookkeeping.
        SyntaxNode node = new SyntaxNode(++nodeId, "ON_STMT", false);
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
            node.addChild(new SyntaxNode(++nodeId, String.valueOf(target), true));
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
        SyntaxNode node = new SyntaxNode(++nodeId, "STATEMENT", false);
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