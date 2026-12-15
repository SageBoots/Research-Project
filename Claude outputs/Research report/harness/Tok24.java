import java.util.*;
public class Tok24 {
  public static void main(String[] a) throws Exception {
    Lexer lx = new Lexer();
    for (String s : a) { lx.tokenizeLine(s, 1); }
    for (Token t : lx.getTokens()) System.out.println(t.getType()+"	"+t.getValue());
    System.out.println("errors " + lx.getLexicalErrors().size());
  }
}
