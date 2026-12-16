import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class TokenClassInteger implements TokenRecognizer {
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Set<State> acceptingStates;

    private enum State {
        START,
        LEADING_SIGN,
        DIGIT_PART
    }

    public TokenClassInteger() {
        this.transitionTable = new HashMap<>();

        // Only the DIGIT_PART is a valid accepting state for an integer
        this.acceptingStates = Set.of(
            State.DIGIT_PART
        );

        initializeTransitionTable();
    }

    private void initializeTransitionTable() {
        for (State state : State.values()) {
            transitionTable.put(state, new HashMap<>());
        }

        // --- START ---
        // Integers can start with a digit or an optional sign
        addRangeTransition(State.START, '0', '9', State.DIGIT_PART);
        transitionTable.get(State.START).put('+', State.LEADING_SIGN);
        transitionTable.get(State.START).put('-', State.LEADING_SIGN);

        // --- LEADING_SIGN ---
        // A sign must be followed by at least one digit
        addRangeTransition(State.LEADING_SIGN, '0', '9', State.DIGIT_PART);

        // --- DIGIT_PART ---
        // Continue consuming digits
        addRangeTransition(State.DIGIT_PART, '0', '9', State.DIGIT_PART);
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
            char c = input.charAt(index);
            Map<Character, State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c)) {
                currentState = transitions.get(c);
                index++;
            }
            else {
                break;
            }
        }

        if (acceptingStates.contains(currentState)) {
            String result = input.substring(startIndex, index);
            
            try {
                // A whole-number literal counts as an integer when its magnitude fits in
                // 16 bits unsigned (0-65535): the C64 address space used by POKE, PEEK,
                // SYS and WAIT (e.g. 53280, 54272), and the line-number range. The
                // -32768..32767 limit only applies to integer variables (A%), not to
                // literals, so larger values like 53280 are not an overflow. Anything
                // beyond 65535 is left to the float recognizer.
                long val = Long.parseLong(result);

                if (Math.abs(val) > 65535) {
                    return null;
                }

            }
            catch (NumberFormatException e) {
                return null;
            }

            return result;
        }
        return null;
    }

    @Override
    public String getTokenClass() {
        return "integer";
    }
}