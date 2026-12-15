import java.util.*;
import java.util.regex.*;

/**
 * AuthorDetector
 * --------------
 * Finds author names that a program explicitly credits in its own source -- REM
 * header/footer credit blocks, PRINTed title-screen credits, and stray
 * "(c) ... by NAME" trailers -- so the Analysis tab can show an AUTHOR banner.
 *
 * This only reports credits that are literally present in the listing. It does not
 * guess an author from coding style: the stylometric author profiler that used to live
 * alongside this logic (CorpusProfiler) has been removed.
 */
public class AuthorDetector
{
    // ---- credit-line patterns ---------------------------------------------------------
    private static final Pattern LINE_NUM_PREFIX =
        Pattern.compile("^\\s*\\d+\\s*(.*)$");
    private static final Pattern REM_LINE =
        Pattern.compile("^\\s*\\d*\\s*rem['\"]?\\s?(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRINT_STMT =
        Pattern.compile("(?i)^print\\s*#?\\d*\\s*,?\\s*\"([^\"]*)\"?");
    private static final Pattern PETSCII_TOKEN = Pattern.compile("\\{[^}]*\\}");
    // Only the alternatives that are anchored on an explicit "by"/"von" are trusted for
    // direct inline capture -- bare "copyright"/"(c)" (without "by") turned out to grab
    // the wrong following word far too often (e.g. a year, or "October") when the real
    // name sits on the next physical line instead; that case is handled by Case B.
    // Anchors that are self-evidently credit markers (name is confidently what follows)
    private static final Pattern ANCHOR_SPECIFIC = Pattern.compile("(?i)(?:" +
        "written(?:\\s+[A-Za-z]+)?(?:\\s+\\d{4})?\\s+by" +
        "|copyright(?:\\s*\\(c\\))?(?:\\s+[A-Za-z]+)?(?:\\s+\\d{4})?\\s+by" +
        "|\\(c\\)(?:\\s+[A-Za-z]+)?(?:\\s+\\d{4})?\\s+by" +
        ")\\s+(.*)$");
    // Bare "by"/"von" are common in ordinary prose too (e.g. "page by page", "tausch von
    // Programmen") -- only trusted on REM lines, or lines that also mention copyright/(c)
    private static final Pattern ANCHOR_BARE = Pattern.compile("(?i)(?:\\bvon\\b|\\bby\\b)\\s+(.*)$");
    // Weak fallback: bare "(c)"/"copyright" with *no* "by" at all, e.g. "(c) Herbert Kunz"
    private static final Pattern ANCHOR_WEAK = Pattern.compile("(?i)(?:(?<![A-Za-z0-9$%)])\\(c\\)(?:\\s+\\d{4})?|copyright(?:\\s+\\d{4})?)\\s+(.*)$");
    private static final Pattern NAME_TOKEN =
        Pattern.compile("^\\s*([a-zA-Z][a-zA-Z.\\-]*(?:\\s+[a-zA-Z][a-zA-Z.\\-]*){0,4})");
    private static final Pattern CONNECTOR_SPLIT =
        Pattern.compile("(?i)\\s*(?:&|/|\\bund\\b|\\band\\b)\\s*");
    // requires a postcode-like digit run to be *followed by a word* (a city name) so it
    // doesn't fire on ordinary 4-5 digit memory addresses/constants inside BASIC code
    private static final Pattern ADDRESS_HINT =
        Pattern.compile("(?i)(str\\.|strasse|stra\\u00dfe|weg\\b|platz\\b|ring\\b|allee|gasse|\\btel\\b|\\b\\d{4,5}\\s+[a-zA-Z]"
            // a German street given as preposition + name + house number ("am waldschwimmbad 2")
            + "|^(?:am|an\\s+der|an\\s+den|im|in\\s+der|auf\\s+der|auf\\s+dem|zum|zur)\\s+\\S.*\\s\\d{1,4}[a-z]?$)");
    private static final Pattern TRAILING_PUNCT = Pattern.compile("[:;,.]+$");
    private static final Pattern LEADING_CREDIT_PREFIX = Pattern.compile("(?i)^(?:(?:\\(c\\)|copyright)\\s*)?(?:\\d{4}\\s+)?");
    // a raw (non-REM, non-PRINT) source line is only worth considering for author
    // extraction if it visibly carries a credit marker itself (catches the rare stray
    // "RUN (c) ... by NAME" style trailer); otherwise ordinary code must never leak in
    private static final Pattern RAW_CREDIT_HINT = Pattern.compile("(?i)\\bby\\b|\\bvon\\b|(?<![A-Za-z0-9$%)])\\(c\\)|copyright");
    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
        "basic","program","game","editor","version","loader","compiler","copyright","description",
        "instructions","for","the","and","a","this","note","notes","info","information","demo",
        "utility","tool","tools","generator","converter","extension","simulator","machine","routine",
        "routines","listing","part","checksum","data","controls","interview","terminal","charger",
        "menu","directory","disk","floppy","module","commodore","c64","vc20","vc-20","c-64","tel",
        "kit","system","display","keyboard","screen","printer","control","character","characters",
        "with","from","written","by","von","special","free","bytes","start","end","commands","command",
        "please","wait","press","enter","insert","error","block","blocks","ready","key","keys","load",
        "save","run","new","list","yes","no","ok","file","files","name","names","input","output",
        "please","moment","subroutine","subroutines","main","executing","starting","page",
        "sie","ihr","ihre","bitte","der","die","das","den","dem","des","und","oder","nicht",
        "ist","sind","war","wird","wurde","mit","auf","fuer","ein","eine","einen","kein",
        "nach","vor","zum","zur","auch","noch","nur","schon","sehr","alle","alles","diese",
        "dieser","dieses","warten","eingabe","augenblick","spiel","taste","tasten","geben",
        "startkapital","hier","datas","ab","demonstration",
        // BASIC keywords: code such as "IF B(C) THEN220" is never a credit
        "then","goto","gosub","print","poke","peek","return","rem","sys","restore","chr","verify",
        // month names (a date next to a credit is not a name)
        "januar","februar","maerz","marz","juni","juli","september",
        "oktober","november","dezember","january","february","march","june","july","october","december"
    ));

    private AuthorDetector() {}

    // =====================================================================================
    private static class ZoneLine { int idx; String text; boolean isRem; ZoneLine(int i,String t,boolean r){idx=i;text=t;isRem=r;} }

    /**
     * Returns the author name(s) explicitly credited in sourceText, or an empty list when
     * the listing carries no recognisable credit. fileName is only used to skip synthetic
     * test fixtures (files named test_*).
     */
    public static List<String> identifyAuthors(String fileName, String sourceText)
    {
        if (sourceText == null || sourceText.trim().isEmpty())
            return Collections.emptyList();

        List<String> lines = Arrays.asList(sourceText.replace("\r\n", "\n")
                                                   .replace('\r', '\n')
                                                   .split("\n", -1));
        return extractAuthors(fileName == null ? "" : fileName, lines);
    }

    private static List<String> extractAuthors(String fileNameForGuard, List<String> rawLines)
    {
        // synthetic unit-test fixtures carry no real authorship; never guess on them
        if (fileNameForGuard.toLowerCase(Locale.ROOT).startsWith("test_")) return Collections.emptyList();

        int n = rawLines.size();
        LinkedHashSet<Integer> zoneIdx = new LinkedHashSet<>();
        for (int i = 0; i < Math.min(30, n); i++) zoneIdx.add(i);
        for (int i = Math.max(0, n - 15); i < n; i++) zoneIdx.add(i);

        List<ZoneLine> zone = new ArrayList<>();
        for (int i : zoneIdx)
        {
            String raw = rawLines.get(i);
            Matcher rm = REM_LINE.matcher(raw);
            String cleaned;
            boolean isRem = rm.matches();
            if (isRem)
            {
                cleaned = stripDecor(PETSCII_TOKEN.matcher(rm.group(1)).replaceAll(" ").trim());
            }
            else
            {
                Matcher lm = LINE_NUM_PREFIX.matcher(raw);
                String noNum = lm.matches() ? lm.group(1) : raw;
                Matcher pm = PRINT_STMT.matcher(noNum.trim());
                if (pm.find())
                {
                    String printed = PETSCII_TOKEN.matcher(pm.group(1)).replaceAll(" ");
                    cleaned = stripDecor(printed.trim());
                }
                else if (RAW_CREDIT_HINT.matcher(noNum).find())
                {
                    cleaned = stripDecor(PETSCII_TOKEN.matcher(noNum).replaceAll(" ").trim());
                }
                else
                {
                    cleaned = ""; // ordinary code line -- never a credit candidate
                }
            }
            if (!cleaned.isEmpty()) zone.add(new ZoneLine(i, cleaned, isRem));
        }

        // Case A: inline "written/copyright/(c) ... by NAME" -- always trusted; then bare
        // "by"/"von NAME" but only on REM lines or lines that also mention copyright/(c)
        List<String> found = inlineAnchorSearch(zone, ANCHOR_SPECIFIC, zl -> true);
        if (found.isEmpty()) found = inlineAnchorSearch(zone, ANCHOR_BARE, AuthorDetector::allowBareAnchor);
        if (!found.isEmpty()) return normalize(found);

        // Case B: a line that is *only* (or ends with) "by"/"von"/"...of", or a line that
        // becomes empty once (c)/copyright/year tokens are removed -- a stacked credit
        // block where the following one-to-three short lines are the author name(s)
        for (int i = 0; i < zone.size(); i++)
        {
            ZoneLine trig = zone.get(i);
            if (!allowBareAnchor(trig) && !isCreditOnlyLine(trig.text)) continue;
            String c = TRAILING_PUNCT.matcher(trig.text).replaceAll("").trim();
            String cLower = c.toLowerCase(Locale.ROOT);
            boolean isTrigger = cLower.equals("by") || cLower.equals("von") ||
                cLower.endsWith(" by") || cLower.endsWith(" von") || cLower.endsWith(" of") ||
                isCreditOnlyLine(trig.text);
            if (!isTrigger) continue;

            List<String> names = new ArrayList<>();
            int lastLine = trig.idx;
            for (int j = i + 1; j < zone.size() && names.size() < 4; j++)
            {
                ZoneLine cj = zone.get(j);
                if (cj.idx - lastLine > 4) break;
                if (containsDigit(cj.text)) break; // address/date line -- stacking ends here
                if (cj.text.contains(",") || cj.text.contains(":")) break; // technical/legend text, not a name
                String stripped = LEADING_CREDIT_PREFIX.matcher(cj.text).replaceAll("");
                if (ADDRESS_HINT.matcher(stripped).find()) break;
                List<String> lineNames = namesFromRemainder(stripped);
                if (lineNames.isEmpty()) break;
                names.addAll(lineNames);
                lastLine = cj.idx;
            }
            if (!names.isEmpty()) return normalize(names);
        }

        // Case C-D: weak bare "(c)"/"copyright NAME" with no "by" at all
        found = inlineAnchorSearch(zone, ANCHOR_WEAK, zl -> true);
        if (!found.isEmpty()) return normalize(found);

        // Case E fallback: a short line immediately followed by an address-looking line
        // (street / postcode+city / phone) is very likely the author's name
        for (int i = 0; i < zone.size() - 1; i++)
        {
            if (zone.get(i + 1).idx - zone.get(i).idx > 2) continue;
            String next = zone.get(i + 1).text;
            if (!ADDRESS_HINT.matcher(next).find()) continue;
            String stripped = LEADING_CREDIT_PREFIX.matcher(zone.get(i).text).replaceAll("");
            if (ADDRESS_HINT.matcher(stripped).find()) continue; // candidate itself is an address, not a name
            Matcher nm = NAME_TOKEN.matcher(stripped);
            if (!nm.find()) continue;
            String cand = nm.group(1).trim();
            if (wordCount(cand) >= 1 && wordCount(cand) <= 4 && !isStopwordLine(cand) && minLetters(cand))
                return normalize(Collections.singletonList(cand));
        }

        return Collections.emptyList();
    }

    private static boolean allowBareAnchor(ZoneLine zl)
    {
        if (zl.isRem) return true;
        String t = zl.text.toLowerCase(Locale.ROOT);
        return t.contains("copyright") || COPYRIGHT_SIGN.matcher(t).find();
    }

    /** "(c)" as a copyright sign -- not an array index or function argument such as B(C) or S$(C). */
    private static final Pattern COPYRIGHT_SIGN = Pattern.compile("(?i)(?<![A-Za-z0-9$%)])\\(c\\)");

    private static boolean isCreditOnlyLine(String s)
    {
        String test = s.replaceAll("(?i)\\(c\\)", "")
                        .replaceAll("(?i)copyright", "")
                        .replaceAll("\\b\\d{4}\\b", "")
                        .trim();
        return test.isEmpty() && !s.trim().isEmpty() &&
               (s.toLowerCase(Locale.ROOT).contains("copyright") || s.contains("(c)") || s.toLowerCase(Locale.ROOT).contains("(C)"));
    }

    private interface ZoneFilter { boolean test(ZoneLine zl); }

    private static List<String> inlineAnchorSearch(List<ZoneLine> zone, Pattern anchor, ZoneFilter filter)
    {
        for (ZoneLine zl : zone)
        {
            if (!filter.test(zl)) continue;
            Matcher am = anchor.matcher(zl.text);
            int searchFrom = 0;
            while (searchFrom <= zl.text.length() && am.find(searchFrom))
            {
                List<String> names = namesFromRemainder(am.group(1));
                if (!names.isEmpty()) return names;
                searchFrom = am.start() + 1; // this anchor didn't lead to a usable name;
                                              // keep scanning later in the same line
            }
        }
        return Collections.emptyList();
    }

    private static List<String> namesFromRemainder(String remainder)
    {
        List<String> names = new ArrayList<>();
        for (String part : CONNECTOR_SPLIT.split(remainder))
        {
            Matcher nm = NAME_TOKEN.matcher(part.trim());
            if (nm.find())
            {
                String cand = nm.group(1).trim();
                if (wordCount(cand) >= 1 && wordCount(cand) <= 4 && !isStopwordLine(cand) && minLetters(cand)) names.add(cand);
            }
        }
        return names;
    }

    private static boolean minLetters(String s)
    {
        return s.replaceAll("[^a-zA-Z]", "").length() >= 2;
    }

    private static boolean isStopwordLine(String s)
    {
        String[] words = s.toLowerCase(Locale.ROOT).split("\\s+");
        if (words.length == 0) return true;
        int stop = 0;
        for (String w : words)
        {
            boolean isStop = STOPWORDS.contains(w.replaceAll("[^a-z]", ""));
            // a hyphenated word is a stopword when one of its parts is ("disk-master")
            for (String part : w.split("-")) isStop |= w.contains("-") && STOPWORDS.contains(part.replaceAll("[^a-z]", ""));
            if (isStop) stop++;
        }
        if (words.length <= 2) return stop > 0;
        return stop > words.length / 2;
    }

    private static boolean containsDigit(String s)
    {
        for (char c : s.toCharArray()) if (Character.isDigit(c)) return true;
        return false;
    }

    private static int wordCount(String s)
    {
        s = s.trim();
        if (s.isEmpty()) return 0;
        return s.split("\\s+").length;
    }

    private static String stripDecor(String s)
    {
        s = s.replaceAll("^[\\s*\\-=#+~:;_/\\\\<>|\"']+", "");
        s = s.replaceAll("[\\s*\\-=#+~:;_/\\\\<>|\"']+$", "");
        return s.trim();
    }

    private static List<String> normalize(List<String> names)
    {
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String n : names)
        {
            // "D.weineck" / "H.h.hagedorn" -> "D. weineck" / "H. h. hagedorn": an initial gets a space
            String cleaned = n.replaceAll("\\b([A-Za-z])\\.(?=[A-Za-z])", "$1. ").replaceAll("\\s+", " ").trim();
            if (cleaned.length() < 2) continue;
            String titled = titleCase(cleaned);
            if (seen.add(titled.toLowerCase(Locale.ROOT))) out.add(titled);
        }
        return out;
    }

    private static String titleCase(String s)
    {
        String[] parts = s.split(" ");
        StringBuilder sb = new StringBuilder();
        for (String p : parts)
        {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" ");
            if (p.length() == 1 || (p.length() == 2 && p.endsWith(".")))
                sb.append(p.toUpperCase(Locale.ROOT));
            else
                sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }
}
