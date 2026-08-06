import java.io.*;
import java.nio.file.*;
import java.util.Collections;
import java.util.List;

public class AnalyzerRunner {

    private static Lexer lexer;

    public static void saveEditorToFile(String text) throws IOException {
        Files.write(
                Paths.get("basic_program.txt"),
                text.getBytes());
    }

    public static void runLexer() throws Exception {
        lexer = new Lexer();
        lexer.analyze(
                "basic_program.txt",
                "output.xml");
    }

    public static String readXML() throws IOException {
        return Files.readString(
                Paths.get("output.xml"));
    }

    public static String runStyleAnalysis(AnalysisConfig config) throws Exception {
        return BasicAnalyzer.generateReport("output.xml", config);
    }

    public static List<Token> getTokens() {
        return lexer == null
                ? Collections.emptyList()
                : lexer.getTokens();
    }

    public static List<LexicalError> getLexicalErrors() {
        return lexer == null
                ? Collections.emptyList()
                : lexer.getLexicalErrors();
    }
}