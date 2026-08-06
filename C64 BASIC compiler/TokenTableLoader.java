import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.util.List;

/**
 * Populates the Tokens JTable in the GUI from the results of the last
 * lexical analysis run.
 */
public class TokenTableLoader
{
    private static final String[] COLUMN_NAMES = { "ID", "Class", "Word" };

    /**
     * Loads the token table with the tokens produced by the most recent
     * call to AnalyzerRunner.runLexer().
     */
    public static void load(JTable table)
    {
        load(table, AnalyzerRunner.getTokens());
    }

    /**
     * Loads the token table with an explicit list of tokens.
     */
    public static void load(JTable table, List<Token> tokens)
    {
        DefaultTableModel model = new DefaultTableModel(COLUMN_NAMES, 0)
        {
            @Override
            public boolean isCellEditable(int row, int column)
            {
                return false;
            }
        };

        int id = 1;

        for (Token token : tokens)
        {
            model.addRow(new Object[] { id++, token.getType(), token.getValue() });
        }

        table.setModel(model);
    }
}