import java.util.List;

/**
 * Runs the full pipeline (Lexer -> token XML -> Parser -> parse tree + metrics) on a
 * single BASIC source file, the same role the reference ParserTest.java plays for the
 * toy-language parser, but self-contained (it runs the Lexer itself rather than assuming
 * output.xml already exists).
 *
 * Usage: java ParserDemo <source-file> [--tree]
 *   --tree   also print the full parse tree (verbose; omitted by default)
 */
public class ParserDemo
{
    public static void main(String[] args) throws Exception
    {
        if (args.length < 1)
        {
            System.err.println("Usage: java ParserDemo <source-file> [--tree]");
            System.exit(1);
        }

        String inputFile = args[0];
        boolean printTree = args.length > 1 && args[1].equals("--tree");
        String tokenXml = "output.xml";
        String treeXml = "syntax_tree.xml";

        Lexer lexer = new Lexer();
        lexer.analyze(inputFile, tokenXml);

        if (!lexer.getLexicalErrors().isEmpty())
        {
            System.err.println(lexer.getLexicalErrors().size()
                + " lexical error(s) found; parsing the recognized tokens anyway.");
        }

        List<Token> tokens = XMLTokenReader.readTokensFromXML(tokenXml);
        Parser parser = new Parser(tokens);

        System.out.println("=== " + inputFile + " ===");
        try
        {
            parser.parseProgram();
            SyntaxTree tree = parser.getSyntaxTree();
            tree.toXML(treeXml);

            if (printTree)
            {
                System.out.println(parser.printTree(tree.getRoot(), 0));
            }
            System.out.println(parser.generateStructuralReport());
        }
        catch (SyntaxError e)
        {
            System.err.println("Syntax error: " + e.getMessage());
        }
    }
}
