import java.util.HashMap;
import java.util.Map;

public class SymbolsDFA implements TokenRecognizer
{
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Map<State, String> acceptingStates; 

    private enum State
    {
        START, LPAREN, RPAREN, COMMA, EQUALS, SEMICOLON, COLON,
        PLUS, MINUS, ASTERISK, SLASH, CARET
    }

    public SymbolsDFA()
    {
        this.transitionTable = new HashMap<>();
        this.acceptingStates = new HashMap<>();
        initializeTransitionTable();
        initializeAcceptingStates();
    }

    private void initializeTransitionTable()
    {
        for (State state : State.values()) transitionTable.put(state, new HashMap<>());

        Map<Character, State> start = transitionTable.get(State.START);
        start.put('(', State.LPAREN);
        start.put(')', State.RPAREN);
        start.put(',', State.COMMA);
        start.put('=', State.EQUALS);
        start.put(';', State.SEMICOLON);
        start.put(':', State.COLON);
        start.put('+', State.PLUS);
        start.put('-', State.MINUS);
        start.put('*', State.ASTERISK);
        start.put('/', State.SLASH);
        start.put('^', State.CARET);
    }

    private void initializeAcceptingStates()
    {
        acceptingStates.put(State.LPAREN, "(");
        acceptingStates.put(State.RPAREN, ")");
        acceptingStates.put(State.COMMA, ",");
        acceptingStates.put(State.EQUALS, "=");
        acceptingStates.put(State.SEMICOLON, ";");
        acceptingStates.put(State.COLON, ":");
        acceptingStates.put(State.PLUS, "+");
        acceptingStates.put(State.MINUS, "-");
        acceptingStates.put(State.ASTERISK, "*");
        acceptingStates.put(State.SLASH, "/");
        acceptingStates.put(State.CARET, "^");
    }

    @Override
    public String recognize(String input, int startIndex)
    {
        char c = input.charAt(startIndex);
        Map<Character, State> transitions = transitionTable.get(State.START);

        if (transitions.containsKey(c))
        {
            return acceptingStates.get(transitions.get(c));
        }

        return null;
    }

    @Override
    public String getTokenClass() { return "symbol"; }
}