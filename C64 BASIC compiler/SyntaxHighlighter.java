import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.*;
import java.awt.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SyntaxHighlighter {

    private final JTextPane editor;
    private final StyledDocument document;

    private final Style normalStyle;
    private final Style keywordStyle;
    private final Style stringStyle;
    private final Style numberStyle;
    private final Style commentStyle;
    private final Style operatorStyle;

    private static final String[] KEYWORDS = {
            "PRINT","LET","IF","THEN","ELSE","FOR","TO","STEP",
            "NEXT","GOTO","GOSUB","RETURN","DIM","INPUT",
            "READ","DATA","RESTORE","STOP","END","RUN",
            "LIST","NEW","REM","ON","POKE","PEEK","SYS",
            "OPEN","CLOSE","GET","CLR","WAIT"
    };

    public SyntaxHighlighter(JTextPane editor) {

        this.editor = editor;
        this.document = editor.getStyledDocument();

        normalStyle = document.addStyle("normal", null);
        StyleConstants.setForeground(normalStyle, Color.BLACK);

        keywordStyle = document.addStyle("keyword", null);
        StyleConstants.setForeground(keywordStyle, new Color(0,0,180));
        StyleConstants.setBold(keywordStyle, true);

        stringStyle = document.addStyle("string", null);
        StyleConstants.setForeground(stringStyle, new Color(0,140,0));

        numberStyle = document.addStyle("number", null);
        StyleConstants.setForeground(numberStyle, Color.MAGENTA);

        commentStyle = document.addStyle("comment", null);
        StyleConstants.setForeground(commentStyle, Color.GRAY);
        StyleConstants.setItalic(commentStyle, true);

        operatorStyle = document.addStyle("operator", null);
        StyleConstants.setForeground(operatorStyle, Color.RED);

        editor.getDocument().addDocumentListener(new DocumentListener() {

            @Override
            public void insertUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> highlight());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> highlight());
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> highlight());
            }

        });

        highlight();
    }

    public void highlight() {

        String text = editor.getText();

        document.setCharacterAttributes(
                0,
                text.length(),
                normalStyle,
                true);

        highlightStrings(text);
        highlightComments(text);
        highlightNumbers(text);
        highlightKeywords(text);
        highlightOperators(text);
    }

    private void highlightKeywords(String text) {

        for(String keyword : KEYWORDS) {

            Pattern pattern =
                    Pattern.compile("\\b" + keyword + "\\b",
                            Pattern.CASE_INSENSITIVE);

            Matcher matcher = pattern.matcher(text);

            while(matcher.find()) {

                document.setCharacterAttributes(
                        matcher.start(),
                        matcher.end()-matcher.start(),
                        keywordStyle,
                        true);

            }

        }

    }

    private void highlightStrings(String text) {

        Matcher matcher =
                Pattern.compile("\"[^\"]*\"").matcher(text);

        while(matcher.find()) {

            document.setCharacterAttributes(
                    matcher.start(),
                    matcher.end()-matcher.start(),
                    stringStyle,
                    true);

        }

    }

    private void highlightNumbers(String text) {

        Matcher matcher =
                Pattern.compile("\\b[-+]?\\d+(\\.\\d+)?([eE][-+]?\\d+)?\\b")
                        .matcher(text);

        while(matcher.find()) {

            document.setCharacterAttributes(
                    matcher.start(),
                    matcher.end()-matcher.start(),
                    numberStyle,
                    true);

        }

    }

    private void highlightComments(String text) {

        Matcher matcher =
                Pattern.compile("(?i)REM.*").matcher(text);

        while(matcher.find()) {

            document.setCharacterAttributes(
                    matcher.start(),
                    matcher.end()-matcher.start(),
                    commentStyle,
                    true);

        }

    }

    private void highlightOperators(String text) {

        Matcher matcher =
                Pattern.compile("[+\\-*/=<>^()]").matcher(text);

        while(matcher.find()) {

            document.setCharacterAttributes(
                    matcher.start(),
                    1,
                    operatorStyle,
                    true);

        }

    }

}