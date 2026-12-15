import java.util.List;

/**
 * Checks the Lexer's context rules on whole lines: C64 keyword crunching (keywords win over
 * variable/array names, except inside DATA), line numbers only in line-number positions,
 * whole numbers up to 65535 as integers, and unary vs binary + / -.
 */
public class LexerContextTest
{
    public static void main(String[] args)
    {
        System.out.println("--- Lexer Context Tests ---\n");

        // 1. Crunched keywords (no spaces), as typed in most magazine listings
        test("Crunched POKE/GOSUB", "10 poke53281,14:gosub58",
             "LN:10 KW:poke INT:53281 ,  INT:14 :  KW:gosub LN:58");
        test("Crunched FOR/TO/NEXT", "20 fori=0to7:nexti",
             "LN:20 KW:for VAR:i =  INT:0 KW:to INT:7 :  KW:next VAR:i");
        test("Crunched IF/THEN after digit", "30 ifx=1then100",
             "LN:30 KW:if VAR:x =  INT:1 KW:then LN:100");
        test("Function, not array", "40 ifpeek(197)=64goto40",
             "LN:40 KW:if KW:peek (  INT:197 )  =  INT:64 KW:goto LN:40");
        test("String functions", "50 a$=left$(b$,2)+chr$(13)",
             "LN:50 VAR:a$ =  KW:left$ (  VAR:b$ ,  INT:2 )  +  KW:chr$ (  INT:13 )");
        test("TAB( and SPC(", "60 printtab(5)spc(2)",
             "LN:60 KW:print KW:tab (  INT:5 )  KW:spc (  INT:2 )");
        test("Keyword inside a name", "70 pokepl%+i,a",
             "LN:70 KW:poke VAR:pl% +  VAR:i ,  VAR:a");

        // 2. Names that only look like keywords are left whole
        test("Reserved-variable text kept", "80 first=1:tabx=2",
             "LN:80 VAR:first =  INT:1 :  VAR:tabx =  INT:2");

        // 3. DATA items are literal (no crunching until ':')
        test("DATA not crunched", "90 data fore,a9:fori=1to2",
             "LN:90 KW:data VAR:fore ,  VAR:a9 :  KW:for VAR:i =  INT:1 KW:to INT:2");

        // 4. Line numbers only in line-number positions
        test("POKE value after comma", "100 poke 53280,0",
             "LN:100 KW:poke INT:53280 ,  INT:0");
        test("ON..GOSUB target list", "110 on x gosub 1000,2000:a=5",
             "LN:110 KW:on VAR:x KW:gosub LN:1000 ,  LN:2000 :  VAR:a =  INT:5");
        test("Indented line number", "   120 end",
             "LN:120 KW:end");
        test("LIST range", "130 list 10-50",
             "LN:130 KW:list LN:10 -  LN:50");

        // 5. Unary vs binary sign
        test("Binary minus", "140 x=y-5",
             "LN:140 VAR:x =  VAR:y -  INT:5");
        test("Unary minus", "150 fori=9to1step-1",
             "LN:150 KW:for VAR:i =  INT:9 KW:to INT:1 KW:step INT:-1");

        // 6. Integer range
        test("Integer up to 65535", "160 sys64738:a=65536",
             "LN:160 KW:sys INT:64738 :  VAR:a =  float:65536");

        // 7. REM and strings are untouched
        test("REM keeps the rest of the line", "170 xrem goto 10, 20",
             "LN:170 VAR:x remark:rem goto 10, 20");

        // 8. Petcat {codes} count as one character each in a string (max 255)
        String box = "{SHIFT-*}".repeat(38);
        test("Long petcat string", "180 t1$=\"{CBM-A}" + box + "{CBM-S}\"",
             "LN:180 VAR:t1$ =  string:\"{CBM-A}" + box + "{CBM-S}\"");

        // 9. Unquoted DATA items with characters outside every token class stay one item
        test("DATA note names", "190 data c0,c#0,d0",
             "LN:190 KW:data VAR:c0 ,  string:c#0 ,  VAR:d0");
        test("DATA lone symbols", "200 data,,#,@,;",
             "LN:200 KW:data ,  ,  string:# ,  string:@ ,  ;");

        // 10. Invisible characters left by copying from a web page are whitespace
        test("Zero-width spaces", "269 \u200b\u200bprint#2",
             "LN:269 KW:print# INT:2");

        // 11. Pi written as ~ or {pi}
        test("Pi as ~", "210 uu=~/180",
             "LN:210 VAR:uu =  KW:\u03c0 /  INT:180");
        test("Pi as {pi}", "220 a=2*{pi}",
             "LN:220 VAR:a =  INT:2 *  KW:\u03c0");

        // 12. Channel keywords written with blanks before the '#'
        test("PRINT # with blanks", "410 PRINT # 4, \"LOG\"",
             "LN:410 KW:PRINT# INT:4 ,  string:\"LOG\"");
        test("GET # and INPUT #", "370 GET #1,A$:INPUT # 15, EN",
             "LN:370 KW:GET# INT:1 ,  VAR:A$ :  KW:INPUT# INT:15 ,  VAR:EN");

        // 13. A lone '.' is the number 0 (but stays text inside DATA)
        test("Lone dot as zero", "190 forx=.to9:ifv=.then340",
             "LN:190 KW:for VAR:x =  float:. KW:to INT:9 :  KW:if VAR:v =  float:. KW:then LN:340");
        test("Dot in DATA text", "1950 data you drowned.,x9",
             "LN:1950 KW:data string:you drowned. ,  VAR:x9");

        // 14. COMPUTE!'s {SPACE} outside a string is a blank
        test("{SPACE} outside a string", "180 IF H<SC THEN{SPACE}H=SC:READ{2 SPACES}B",
             "LN:180 KW:IF VAR:H comparison_operator:< VAR:SC KW:THEN VAR:H =  VAR:SC :  KW:READ VAR:B");
    }

    private static void test(String name, String line, String expected)
    {
        Lexer lexer = new Lexer();
        lexer.tokenizeLine(line, 1);
        String actual = describe(lexer.getTokens());
        boolean passed = actual.equals(expected);
        System.out.printf("Test: %-32s | %-6s%n", name, passed ? "PASS" : "FAIL");
        if (!passed)
        {
            System.out.println("   Input:    " + line);
            System.out.println("   Expected: " + expected);
            System.out.println("   Actual:   " + actual);
        }
    }

    private static String describe(List<Token> tokens)
    {
        StringBuilder sb = new StringBuilder();
        for (Token t : tokens)
        {
            String cls;
            switch (t.getType())
            {
                case "line_number":      cls = "LN:"; break;
                case "reserved_keyword": cls = "KW:"; break;
                case "variable":         cls = "VAR:"; break;
                case "integer":          cls = "INT:"; break;
                case "symbol":           cls = ""; break;
                default:                 cls = t.getType() + ":"; break;
            }
            if (sb.length() > 0) sb.append(' ');
            sb.append(cls).append(t.getValue());
            if (cls.isEmpty()) sb.append(' ');
        }
        return sb.toString().trim();
    }
}
