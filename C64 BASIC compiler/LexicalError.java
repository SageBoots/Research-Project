public class LexicalError {

    private final String message;

    private final int line;

    private final int column;

    private final int startOffset;

    private final int endOffset;

    public LexicalError(
            String message,
            int line,
            int column,
            int startOffset,
            int endOffset) {

        this.message = message;
        this.line = line;
        this.column = column;
        this.startOffset = startOffset;
        this.endOffset = endOffset;

    }

    public String getMessage() {
        return message;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }

    public int getStartOffset() {
        return startOffset;
    }

    public int getEndOffset() {
        return endOffset;
    }

}