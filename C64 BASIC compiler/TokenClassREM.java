import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class TokenClassREM implements TokenRecognizer
{
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Set<State> acceptingStates;

    private enum State
    {
        START, R, E, M, CONSUME_ALL
    }

    public TokenClassREM()
    {
        this.transitionTable = new HashMap<>();
        this.acceptingStates = Set.of(State.CONSUME_ALL);
        initializeTransitionTable();
    }

    private void initializeTransitionTable()
    {
        for (State state : State.values())
        {
            transitionTable.put(state, new HashMap<>());
        }

        transitionTable.get(State.START).put('R', State.R);
        transitionTable.get(State.R).put('E', State.E);
        transitionTable.get(State.E).put('M', State.M);
    }

    public void reset() {
        currentState = State.START;
    }

    @Override
    public String recognize(String input, int startIndex)
    {
        reset();
        int index = startIndex;

        // Match REM keyword
        while (index < input.length() && currentState != State.M)
        {
            char c = Character.toUpperCase(input.charAt(index));
            Map<Character, State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c))
            {
                currentState = transitions.get(c);
                ++index;
            }
            else
            {
                return null;
            }
        }

        // Consume rest of line
        if (currentState == State.M)
        {
            currentState = State.CONSUME_ALL;

            return input.substring(startIndex); 
        }

        return null;
    }

    @Override
    public String getTokenClass()
    {
        return "remark";
    }
}