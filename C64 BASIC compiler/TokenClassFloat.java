import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class TokenClassFloat implements TokenRecognizer {
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Set<State> acceptingStates;

    private enum State {
        START,
        LEADING_SIGN,
        INT_PART,
        DECIMAL_POINT,
        FRACTION_PART,
        EXPONENT_START,
        EXPONENT_SIGN,
        EXPONENT_DIGIT
    }

    public TokenClassFloat() {
        this.transitionTable = new HashMap<>();

        this.acceptingStates = Set.of(
            State.INT_PART, 
            State.DECIMAL_POINT,
            State.FRACTION_PART, 
            State.EXPONENT_DIGIT
        );

        initializeTransitionTable();
    }

    private void initializeTransitionTable() {
        for (State state : State.values()) {
            transitionTable.put(state, new HashMap<>());
        }

        // --- START ---
        addRangeTransition(State.START, '0', '9', State.INT_PART);
        transitionTable.get(State.START).put('.', State.DECIMAL_POINT);
        transitionTable.get(State.START).put('+', State.LEADING_SIGN);
        transitionTable.get(State.START).put('-', State.LEADING_SIGN);

        // --- LEADING_SIGN ---
        addRangeTransition(State.LEADING_SIGN, '0', '9', State.INT_PART);
        transitionTable.get(State.LEADING_SIGN).put('.', State.DECIMAL_POINT);

        // --- INT_PART --- (e.g., "123")
        addRangeTransition(State.INT_PART, '0', '9', State.INT_PART);
        transitionTable.get(State.INT_PART).put('.', State.FRACTION_PART);
        transitionTable.get(State.INT_PART).put('e', State.EXPONENT_START);
        transitionTable.get(State.INT_PART).put('E', State.EXPONENT_START);

        // --- DECIMAL_POINT --- (e.g., ".")
        addRangeTransition(State.DECIMAL_POINT, '0', '9', State.FRACTION_PART);

        // --- FRACTION_PART --- (e.g., ".5" or "1.5")
        addRangeTransition(State.FRACTION_PART, '0', '9', State.FRACTION_PART);
        transitionTable.get(State.FRACTION_PART).put('e', State.EXPONENT_START);
        transitionTable.get(State.FRACTION_PART).put('E', State.EXPONENT_START);

        // --- EXPONENT_START --- (e.g., "1E")
        addRangeTransition(State.EXPONENT_START, '0', '9', State.EXPONENT_DIGIT);
        transitionTable.get(State.EXPONENT_START).put('+', State.EXPONENT_SIGN);
        transitionTable.get(State.EXPONENT_START).put('-', State.EXPONENT_SIGN);

        // --- EXPONENT_SIGN --- (e.g., "1E+")
        addRangeTransition(State.EXPONENT_SIGN, '0', '9', State.EXPONENT_DIGIT);

        // --- EXPONENT_DIGIT --- (e.g., "1E+10")
        addRangeTransition(State.EXPONENT_DIGIT, '0', '9', State.EXPONENT_DIGIT);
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
                double val = Double.parseDouble(result);
                double absVal = Math.abs(val);

                // Check for C64 Overflow
                if (absVal > 1.70141183E38) {
                    System.err.println("Warning: C64 ?OVERFLOW ERROR");
                    return null; 
                }
                
                // Check for C64 Underflow
                if (absVal > 0 && absVal < 2.93873588E-39) {
                    return "0"; // Force to zero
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
        return "float";
    }
}