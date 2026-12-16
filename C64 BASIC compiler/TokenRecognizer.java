public interface TokenRecognizer {
    String recognize(String input, int startIndex);

    String getTokenClass();
}