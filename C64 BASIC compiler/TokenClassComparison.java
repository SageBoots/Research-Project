import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class TokenClassComparison implements TokenRecognizer
{
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Set<State> acceptingStates;

    private enum State
    {
        START,
        LESS_THAN,
        GREATER_THAN,
        COMPOSITE_MATCH
    }

    public TokenClassComparison()
    {
        this.transitionTable = new HashMap<>();
        this.acceptingStates = Set.of(State.LESS_THAN, State.GREATER_THAN, State.COMPOSITE_MATCH);
        initializeTransitionTable();
    }

    private void initializeTransitionTable()
    {
        for (State state : State.values())
        {
            transitionTable.put(state, new HashMap<>());
        }

        // --- START ---
        transitionTable.get(State.START).put('<', State.LESS_THAN);
        transitionTable.get(State.START).put('>', State.GREATER_THAN);

        // --- LESS_THAN (<) ---
        transitionTable.get(State.LESS_THAN).put('=', State.COMPOSITE_MATCH); // <=
        transitionTable.get(State.LESS_THAN).put('>', State.COMPOSITE_MATCH); // <>

        // --- GREATER_THAN (>) ---
        transitionTable.get(State.GREATER_THAN).put('=', State.COMPOSITE_MATCH); // >=
    }

    public void reset()
    {
        currentState = State.START;
    }

    @Override
    public String recognize(String input, int startIndex) {
        reset();
        int index = startIndex;
        State lastAcceptingState = null;
        int lastAcceptingIndex = -1;

        while (index < input.length())
        {
            char c = input.charAt(index);
            Map<Character, State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c))
            {
                currentState = transitions.get(c);

                if (acceptingStates.contains(currentState))
                {
                    lastAcceptingState = currentState;
                    lastAcceptingIndex = index;
                }

                ++index;
            }
            else
            {
                break;
            }
        }

        if (lastAcceptingState != null)
        {
            return input.substring(startIndex, lastAcceptingIndex + 1);
        }

        return null;
    }

    @Override
    public String getTokenClass()
{
        return "comparison_operator";
    }
}