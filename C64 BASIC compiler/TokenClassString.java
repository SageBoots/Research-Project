import java.util.Set;

public class TokenClassString implements TokenRecognizer
{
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
                    ++index;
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