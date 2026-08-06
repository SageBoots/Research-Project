public class TokenClassComparisonTest
{
    public static void main(String[] args)
    {
        TokenClassComparison recognizer = new TokenClassComparison();

        System.out.println("--- Comparison Operator Tests ---");
        test(recognizer, "<>", "Not Equal");
        test(recognizer, "<=", "Less Than or Equal");
        test(recognizer, ">=", "Greater Than or Equal");
        test(recognizer, "<", "Simple Less Than");
        test(recognizer, ">", "Simple Greater Than");
        
        String res = recognizer.recognize("=", 0);
        System.out.println("Test '=': " + (res == null ? "PASSED (Ignored)" : "FAILED"));
    }

    private static void test(TokenClassComparison recognizer, String input, String name)
    {
        String result = recognizer.recognize(input, 0);
        System.out.println(name + ": " + (input.equals(result) ? "PASS" : "FAIL") + " [" + result + "]");
    }
}