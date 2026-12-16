import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;

public class SyntaxTree
{
    private SyntaxNode root;

    public void addRoot(SyntaxNode root)
    {
        this.root = root;
    }

    public SyntaxNode getRoot()
    {
        return root;
    }

    public void toXML(String outputFilePath) throws IOException
    {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(outputFilePath)))
        {
            writer.write("<SYNTAXTREE>\n");
            if (root != null) writeNode(writer, root, 1);
            writer.write("</SYNTAXTREE>\n");
        }
    }

    private void writeNode(BufferedWriter writer, SyntaxNode node, int indent) throws IOException
    {
        String pad = "  ".repeat(indent);
        writer.write(pad + "<NODE id=\"" + node.getId() + "\" terminal=\"" + node.isTerminal() + "\">\n");
        writer.write(pad + "  <SYMBOL>" + escape(node.getSymbol()) + "</SYMBOL>\n");
        for (SyntaxNode child : node.getChildren())
            writeNode(writer, child, indent + 1);
        writer.write(pad + "</NODE>\n");
    }

    private String escape(String s)
    {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}