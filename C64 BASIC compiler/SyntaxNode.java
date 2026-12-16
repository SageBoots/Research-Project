import java.util.ArrayList;
import java.util.List;

public class SyntaxNode
{
    private final int id;
    private final String symbol;
    private final boolean terminal;
    private final List<SyntaxNode> children = new ArrayList<>();

    public SyntaxNode(int id, String symbol)
    {
        this(id, symbol, false);
    }

    public SyntaxNode(int id, String symbol, boolean terminal)
    {
        this.id = id;
        this.symbol = symbol;
        this.terminal = terminal;
    }

    public void addChild(SyntaxNode child)
    {
        children.add(child);
    }

    public List<SyntaxNode> getChildren()
    {
        return children;
    }

    public String getSymbol()
    {
        return symbol;
    }

    public int getId()
    {
        return id;
    }

    public boolean isTerminal()
    {
        return terminal;
    }
}