import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Reads the token stream XML produced by Lexer.analyze()/writeXML() back into a List<Token>. */
public class XMLTokenReader
{
    public static List<Token> readTokensFromXML(String filePath)
    {
        List<Token> tokens = new ArrayList<>();
        try
        {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new File(filePath));
            doc.getDocumentElement().normalize();

            NodeList tokNodes = doc.getElementsByTagName("TOK");
            for (int i = 0; i < tokNodes.getLength(); i++)
            {
                Element tok = (Element) tokNodes.item(i);
                String cls = textOf(tok, "CLASS");
                String word = textOf(tok, "WORD");
                tokens.add(new Token(cls, word, lineOf(tok)));
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
        return tokens;
    }

    /** The token's physical source line, or -1 for token XML written without LINE elements. */
    private static int lineOf(Element tok)
    {
        String line = textOf(tok, "LINE").trim();
        if (line.isEmpty()) return -1;
        try
        {
            return Integer.parseInt(line);
        }
        catch (NumberFormatException e)
        {
            return -1;
        }
    }

    private static String textOf(Element parent, String tag)
    {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() == 0) return "";
        return list.item(0).getTextContent();
    }
}