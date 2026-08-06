import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class TokenClassArray implements TokenRecognizer
{
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Set<State> acceptingStates;

    private enum State
    {
        START,
        FIRST_CHAR,
        SECOND_CHAR,
        TYPE_SUFFIX,
        OPEN_PAREN
    }

    public TokenClassArray()
    {
        this.transitionTable = new HashMap<>();
        this.acceptingStates = Set.of(State.OPEN_PAREN);
        initializeTransitionTable();
    }

    private void initializeTransitionTable()
    {
        for (State state : State.values())
        {
            transitionTable.put(state, new HashMap<>());
        }

        // --- START ---
        addRangeTransition(State.START, 'A', 'Z', State.FIRST_CHAR);

        // --- FIRST_CHAR ---
        addRangeTransition(State.FIRST_CHAR, 'A', 'Z', State.SECOND_CHAR);
        addRangeTransition(State.FIRST_CHAR, '0', '9', State.SECOND_CHAR);

        transitionTable.get(State.FIRST_CHAR).put('$', State.TYPE_SUFFIX);
        transitionTable.get(State.FIRST_CHAR).put('%', State.TYPE_SUFFIX);
        transitionTable.get(State.FIRST_CHAR).put('(', State.OPEN_PAREN);

        // --- SECOND_CHAR ---
        addRangeTransition(State.SECOND_CHAR, 'A', 'Z', State.SECOND_CHAR);
        addRangeTransition(State.SECOND_CHAR, '0', '9', State.SECOND_CHAR);
        transitionTable.get(State.SECOND_CHAR).put('$', State.TYPE_SUFFIX);
        transitionTable.get(State.SECOND_CHAR).put('%', State.TYPE_SUFFIX);
        transitionTable.get(State.SECOND_CHAR).put('(', State.OPEN_PAREN);

        // --- TYPE_SUFFIX ---
        transitionTable.get(State.TYPE_SUFFIX).put('(', State.OPEN_PAREN);
    }

    private void addRangeTransition(State fromState, char start, char end, State toState)
    {
        Map<Character, State> transitions = transitionTable.get(fromState);

        for (char c = start; c <= end; ++c)
        {
            transitions.put(c, toState);
        }
    }

    public void reset()
    {
        currentState = State.START;
    }

    @Override
    public String recognize(String input, int startIndex)
    {
        reset();
        int index = startIndex;

        while (index < input.length())
        {
            char c = Character.toUpperCase(input.charAt(index));
            Map<Character, State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c))
            {
                currentState = transitions.get(c);
                ++index;
                // If we hit the paren, the array token is complete
                if (currentState == State.OPEN_PAREN) break;
            }
            else
            {
                break;
            }
        }

        if (acceptingStates.contains(currentState))
        {
            return input.substring(startIndex, index);
        }

        return null;
    }

    @Override
    public String getTokenClass()
    {
        return "array_identifier";
    }
}