import java.util.Set;

/**
 * A string literal: a double quote, then up to 255 characters, then the closing quote (or the
 * end of the line, which C64 BASIC also accepts). Listings in petcat notation write one
 * PETSCII character as a {code} such as {clr}, {SHIFT-*} or {$a0}; each such code counts as
 * one character towards the 255, as it is one byte in the program.
 */
public class TokenClassString implements TokenRecognizer
{
    /** Longest petcat {code} accepted as a single character, e.g. "{SHIFT-POUND}". */
    private static final int MAX_CODE_LENGTH = 16;

    private State currentState;
    private final State initialState;
    private final Set<State> acceptingStates;

    private enum State
    {
        START,          
        IN_STRING,      
        QUOTE_CLOSED    
    }

    public TokenClassString()
    {
        this.initialState = State.START;
        this.currentState = initialState;
        this.acceptingStates = Set.of(State.IN_STRING, State.QUOTE_CLOSED);
    }

    @Override
    public String recognize(String input, int startIndex)
    {
        reset();
        int index = startIndex;
        int length = input.length();
        int charCount = 0;

        while (index < length)
        {
            char c = input.charAt(index);

            if (currentState == State.START)
            {
                if (c == '"')
                {
                    currentState = State.IN_STRING;
                    ++index;
                }
                else
                {
                    return null;
                }
            } 
            else if (currentState == State.IN_STRING)
            {
                if (c == '"')
                {
                    currentState = State.QUOTE_CLOSED;
                    ++index;
                    break; 
                } 
                else
                {
                    if (charCount >= 255)
                    {
                        break; 
                    }

                    ++charCount;
                    index += petsciiCodeLength(input, index);
                }
            }
        }

        if (acceptingStates.contains(currentState))
        {
            return input.substring(startIndex, index);
        }
        else
        {
            return null; 
        }
    }

    /** Length of the petcat {code} starting at index, or 1 for an ordinary character. */
    private static int petsciiCodeLength(String input, int index)
    {
        if (input.charAt(index) != '{') return 1;
        int limit = Math.min(input.length(), index + MAX_CODE_LENGTH);
        for (int j = index + 1; j < limit; ++j)
        {
            char c = input.charAt(j);
            if (c == '}') return j > index + 1 ? j - index + 1 : 1;
            if (c == '"' || c == '{') return 1;
        }
        return 1;
    }

    @Override
    public String getTokenClass()
    {
        return "string";
    }

    public void reset()
    {
        currentState = initialState;
    }

    public boolean isAccepted(String input)
    {
        String result = recognize(input, 0);
        return result != null && result.length() == input.length();
    }
}