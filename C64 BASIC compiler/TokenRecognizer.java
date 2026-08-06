public interface TokenRecognizer {
    /**
     * Recognizes a token from the input string starting at the given index.
     * 
     * @param input      The input string.
     * @param startIndex The starting index to begin recognition.
     * @return The recognized token value, or null if no token is recognized.
     */
    String recognize(String input, int startIndex);

    /**
     * Returns the class of the token recognized by this recognizer.
     * 
     * @return The class of the token.
     */
    String getTokenClass();
}