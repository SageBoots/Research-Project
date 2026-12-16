public class Token
{
    private String type;
    private String value;
    // Physical source line the token came from (1-based), or -1 when unknown.
    private int line;

    public Token(String type, String value)
    {
        this(type, value, -1);
    }

    public Token(String type, String value, int line)
    {
        this.type = type;
        this.value = value;
        this.line = line;
    }

    public String getType()
    {
        return type;
    }

    public String getValue()
    {
        return value;
    }

    public int getLine()
    {
        return line;
    }
}
