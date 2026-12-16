import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class TokenClassVariable implements TokenRecognizer {
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Set<State> acceptingStates;

    private enum State {
        START,
        IDENTIFIER,
        TYPE_SUFFIX
    }

    public TokenClassVariable() {
        this.transitionTable = new HashMap<>();
        this.acceptingStates = Set.of(State.IDENTIFIER, State.TYPE_SUFFIX);
        initializeTransitionTable();
    }

    private void initializeTransitionTable() {
        for (State state : State.values()) {
            transitionTable.put(state, new HashMap<>());
        }

        // --- START ---
        // C64 variables MUST start with a letter
        addRangeTransition(State.START, 'A', 'Z', State.IDENTIFIER);

        // --- IDENTIFIER ---
        // Can be followed by letters or digits
        addRangeTransition(State.IDENTIFIER, 'A', 'Z', State.IDENTIFIER);
        addRangeTransition(State.IDENTIFIER, '0', '9', State.IDENTIFIER);
        
        // Type suffixes
        transitionTable.get(State.IDENTIFIER).put('$', State.TYPE_SUFFIX);
        transitionTable.get(State.IDENTIFIER).put('%', State.TYPE_SUFFIX);
    }

    private void addRangeTransition(State fromState, char start, char end, State toState) {
        Map<Character, State> transitions = transitionTable.get(fromState);
        for (char c = start; c <= end; c++) {
            transitions.put(c, toState);
        }
    }

    public void reset() {
        currentState = State.START;
    }

    @Override
    public String recognize(String input, int startIndex) {
        reset();
        int index = startIndex;

        while (index < input.length()) {
            char c = Character.toUpperCase(input.charAt(index));
            Map<Character, State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c)) {
                currentState = transitions.get(c);
                index++;
            } else {
                break;
            }
        }

        if (acceptingStates.contains(currentState)) {
            return input.substring(startIndex, index);
        }
        return null;
    }

    @Override
    public String getTokenClass() {
        return "variable";
    }
}