import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.Arrays;
import java.util.List;

public class TokenClassLineNum implements TokenRecognizer
{
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Set<State> acceptingStates;
    
    // Keywords that are followed by line numbers in C64 BASIC
    private final List<String> TRIGGER_KEYWORDS = Arrays.asList(
        "GOTO",
        "GOSUB",
        "THEN",
        "RUN",
        "RESTORE",
        "LIST",
        "DEL",
        "TH"
    );

    private enum State
    {
        START,
        DIGIT_PART
    }

    public TokenClassLineNum()
    {
        this.transitionTable = new HashMap<>();
        this.acceptingStates = Set.of(State.DIGIT_PART);
        initializeTransitionTable();
    }

    private void initializeTransitionTable()
    {
        for (State state : State.values()) {
            transitionTable.put(state, new HashMap<>());
        }
        addRangeTransition(State.START, '0', '9', State.DIGIT_PART);
        addRangeTransition(State.DIGIT_PART, '0', '9', State.DIGIT_PART);
    }

    private void addRangeTransition(State fromState, char start, char end, State toState)
    {
        Map<Character, State> transitions = transitionTable.get(fromState);

        for (char c = start; c <= end; ++c) {
            transitions.put(c, toState);
        }
    }

    public void reset()
    {
        currentState = State.START;
    }

    /**
     * Checks if the current index is preceded by a valid line-number context.
     */
    private boolean isValidContext(String input, int startIndex) {
        // Condition 1: Start of the line (Line Definition)
        if (startIndex == 0) return true;

        // Condition 2: Check for Trigger Keywords or commas (for ON...GOTO or LIST)
        String prefix = input.substring(0, startIndex).trim().toUpperCase();
        
        // Check for trailing comma (e.g., ON X GOTO 10, 20) or dash (LIST 10-20)
        if (prefix.endsWith(",") || prefix.endsWith("-")) return true;

        // Check for keywords
        for (String cmd : TRIGGER_KEYWORDS) {
            if (prefix.endsWith(cmd)) {
                // Ensure word boundary (e.g., don't match 'GOTO' inside 'MYGOTO')
                int cmdStart = prefix.lastIndexOf(cmd);
                if (cmdStart == 0 || !Character.isLetterOrDigit(prefix.charAt(cmdStart - 1))) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public String recognize(String input, int startIndex) {
        // New Context Gate: Only proceed if this looks like a line number position
        if (!isValidContext(input, startIndex)) {
            return null;
        }

        reset();
        int index = startIndex;

        while (index < input.length()) {
            char c = input.charAt(index);
            Map<Character, State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c)) {
                currentState = transitions.get(c);
                ++index;
            } else {
                break;
            }
        }

        if (acceptingStates.contains(currentState)) {
            // Peek ahead to ensure it's not a float
            if (index < input.length()) {
                char nextChar = input.charAt(index);
                if (nextChar == '.' || nextChar == 'e' || nextChar == 'E') {
                    return null;
                }
            }

            String result = input.substring(startIndex, index);
            try {
                int val = Integer.parseInt(result);
                // C64 Line Number Range
                if (val < 0 || val > 65535) return null; 
                return result;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    @Override
    public String getTokenClass() {
        return "line_number";
    }
}