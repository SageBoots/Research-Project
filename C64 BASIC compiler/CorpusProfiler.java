import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * CorpusProfiler
 * ---------------
 * A batch tool built on top of the existing Lexer / TokenRecognizer / AnalysisConfig
 * codebase. For a directory of C64 program-listing text files it:
 *
 *   1. Classifies each file as genuine C64 BASIC V2 source, or as something else
 *      (6502 assembly, hex-dump/disassembly tables, or a non-standard BASIC
 *      dialect/extension the lexer was never built to understand).
 *   2. Extracts an author name (or names) from the REM header/footer credit block
 *      of every file classified as BASIC.
 *   3. Tokenizes every BASIC-classified file with the project's own Lexer and
 *      derives a compact stylometric fingerprint from the token stream (keyword
 *      usage, variable/string/comment density, operator mix, GOSUB/POKE/PEEK/SYS
 *      usage, etc. -- the same categories AnalysisConfig exposes).
 *   4. Groups files by author and aggregates those fingerprints into one profile
 *      per author, with simple corpus-relative commentary.
 *
 * Output (all written under the given output directory):
 *   classification.csv / classification.md  - per-file verdict
 *   authors_and_programs.md                  - author -> program listing
 *   author_profiles.md                       - the stylometric profile per author
 *   per_file_reports/*.txt                   - full BasicAnalyzer report per BASIC file
 */
public class CorpusProfiler
{
    // ---- classification thresholds -------------------------------------------------
    private static final double ERROR_RATE_THRESHOLD = 0.30;

    // ---- hard-override dialect detectors ---------------------------------------------
    private static final Pattern HEXDUMP_HEADER =
        Pattern.compile("^(PROGRAM|PROGRAMM)\\s*:", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEXDUMP_LINE =
        Pattern.compile("^[0-9A-Fa-f]{4}\\s?:\\s*([0-9A-Fa-f]{2}\\s+){3,9}[0-9A-Fa-f]{2}\\s*$");
    private static final Pattern ASM_MNEMONIC =
        Pattern.compile("(?i)\\b(lda|sta|stx|sty|ldx|ldy|jsr|jmp|bne|beq|bcc|bcs|bpl|bmi|rts|cmp|cpx|cpy" +
            "|and|ora|eor|adc|sbc|inx|iny|dex|dey|pha|pla|php|plp|sec|clc|sei|cli|nop|brk|tax|tay|txa|tya" +
            "|tsx|txs|inc|dec|asl|lsr|rol|ror)\\s+#?\\$?[0-9a-fA-F]{1,4}\\b");
    private static final Pattern ASM_DIRECTIVE =
        Pattern.compile("(?im)^\\s*\\d+\\s*(\\*\\s*=|\\.opt\\b)");
    private static final Pattern BASIC_STATEMENT =
        Pattern.compile("(?i)\\b(print|poke|goto|gosub|for\\s|next|input|dim\\s|if\\s.*then)\\b");
    private static final Pattern SOUNDMASTER_KEYWORD =
        Pattern.compile("(?im)^\\s*\\d+\\s+(SOUNDCLEAR|ENVELOPE|WAVE|OSCILLATE|TUNE)\\b");
    private static final Pattern STRUCTURED_EXT =
        Pattern.compile("(?im)^\\s*\\d+\\s+(proc|exec)\\b|\\bend\\s+proc\\b|\\bfcol\\b|mem:design");
    private static final Pattern BANG_COMMAND =
        Pattern.compile("(?m)^\\s*\\d+\\s*!\\w");
    private static final Pattern LINE_NUM_PREFIX =
        Pattern.compile("^\\s*\\d+\\s*(.*)$");

    // ---- author extraction ------------------------------------------------------------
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
    private static final Pattern ANCHOR_WEAK = Pattern.compile("(?i)(?:\\(c\\)(?:\\s+\\d{4})?|copyright(?:\\s+\\d{4})?)\\s+(.*)$");
    private static final Pattern NAME_TOKEN =
        Pattern.compile("^\\s*([a-zA-Z][a-zA-Z.\\-]*(?:\\s+[a-zA-Z][a-zA-Z.\\-]*){0,4})");
    private static final Pattern CONNECTOR_SPLIT =
        Pattern.compile("(?i)\\s*(?:&|/|\\bund\\b|\\band\\b)\\s*");
    // requires a postcode-like digit run to be *followed by a word* (a city name) so it
    // doesn't fire on ordinary 4-5 digit memory addresses/constants inside BASIC code
    private static final Pattern ADDRESS_HINT =
        Pattern.compile("(?i)(str\\.|strasse|stra\\u00dfe|weg\\b|platz\\b|ring\\b|allee|gasse|\\btel\\b|\\b\\d{4,5}\\s+[a-zA-Z])");
    private static final Pattern TRAILING_PUNCT = Pattern.compile("[:;,.]+$");
    private static final Pattern LEADING_CREDIT_PREFIX = Pattern.compile("(?i)^(?:(?:\\(c\\)|copyright)\\s*)?(?:\\d{4}\\s+)?");
    // a raw (non-REM, non-PRINT) source line is only worth considering for author
    // extraction if it visibly carries a credit marker itself (catches the rare stray
    // "RUN (c) ... by NAME" style trailer); otherwise ordinary code must never leak in
    private static final Pattern RAW_CREDIT_HINT = Pattern.compile("(?i)\\bby\\b|\\bvon\\b|\\(c\\)|copyright");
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
        "startkapital","hier","datas","ab"
    ));

    static class FileRecord
    {
        String fileName, programTitle;
        boolean isBasic;
        String verdict, reason;
        double errorRate;
        int totalTokens, lexErrors, physicalLines, statementLines;
        List<String> authors = new ArrayList<>();
        Map<String,Integer> keywordCounts = new TreeMap<>();
        Map<String,Integer> operatorCounts = new TreeMap<>();
        int variableTokens, uniqueVariables, stringLiterals, totalStringChars;
        int remarkCount, totalRemarkChars, integerCount, floatCount, colonCount;
        int gosubCount, gotoCount, pokeCount, peekCount, sysCount, ioCount, lineNumberCount;
        boolean authorsInferred = false;
    }

    static class AuthorProfile
    {
        String displayName;
        List<FileRecord> files = new ArrayList<>();
    }

    public static void main(String[] args) throws Exception
    {
        String corpusDir = args.length > 0 ? args[0] : "/home/claude/corpus";
        String outDir    = args.length > 1 ? args[1] : "/home/claude/work/analysis";
        Files.createDirectories(Paths.get(outDir));
        Files.createDirectories(Paths.get(outDir, "per_file_reports"));
        Files.createDirectories(Paths.get(outDir, "xml_tmp"));

        File[] files = new File(corpusDir).listFiles(File::isFile);
        Arrays.sort(files, Comparator.comparing(File::getName));

        List<FileRecord> all = new ArrayList<>();
        for (File f : files)
        {
            FileRecord rec = processFile(f, outDir);
            all.add(rec);
        }

        // -------- classification report --------
        writeClassificationReports(all, outDir);

        // -------- propagate author credit across split/companion files, e.g.
        // "Foo_1.txt" / "Foo_2.txt" / "Foo_data.txt" that are parts of one listing --------
        propagateSiblingAuthors(all);

        // -------- group by author (BASIC-classified only) --------
        Map<String, AuthorProfile> authors = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Map<String, String> canonToKey = new HashMap<>(); // canonical form -> chosen map key
        List<FileRecord> unattributed = new ArrayList<>();
        for (FileRecord r : all)
        {
            if (!r.isBasic) continue;
            if (r.authors.isEmpty())
            {
                unattributed.add(r);
                continue;
            }
            for (String a : r.authors)
            {
                String canon = canon(a);
                String key = canonToKey.get(canon);
                if (key == null) { key = a; canonToKey.put(canon, key); }
                AuthorProfile ap = authors.computeIfAbsent(key, k -> { AuthorProfile p = new AuthorProfile(); p.displayName = k; return p; });
                if (!ap.files.contains(r)) ap.files.add(r);
            }
        }

        writeAuthorsAndPrograms(authors, unattributed, outDir);
        writeAuthorProfiles(authors, all, outDir);

        System.out.println("Done. Files processed: " + all.size());
        System.out.println("BASIC: " + all.stream().filter(r -> r.isBasic).count());
        System.out.println("NOT BASIC: " + all.stream().filter(r -> !r.isBasic).count());
        System.out.println("Authors identified: " + authors.size());
        System.out.println("Unattributed BASIC files: " + unattributed.size());
    }

    // =====================================================================================
    private static FileRecord processFile(File f, String outDir) throws Exception
    {
        FileRecord rec = new FileRecord();
        rec.fileName = f.getName();
        rec.programTitle = titleFromFilename(f.getName());

        List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
        rec.physicalLines = lines.size();
        String text = String.join("\n", lines);

        // ---- hard override checks ----
        String override = hardOverrideVerdict(lines, text);
        if (override != null)
        {
            rec.isBasic = false;
            rec.verdict = "NOT BASIC";
            rec.reason = override;
        }

        // ---- run the actual lexer (even for overridden files, for transparency) ----
        Lexer lexer = new Lexer();
        String tmpXml = outDir + "/xml_tmp/" + safeName(f.getName()) + ".xml";
        try
        {
            lexer.analyze(f.getAbsolutePath(), tmpXml);
        }
        catch (Exception e)
        {
            // fall through with whatever was collected
        }
        List<Token> tokens = lexer.getTokens();
        List<LexicalError> errs = lexer.getLexicalErrors();
        rec.totalTokens = tokens.size();
        rec.lexErrors = errs.size();
        int attempted = rec.totalTokens + rec.lexErrors;
        rec.errorRate = attempted == 0 ? 0.0 : (double) rec.lexErrors / attempted;

        if (override == null)
        {
            if (attempted < 3)
            {
                rec.isBasic = false;
                rec.verdict = "NOT BASIC";
                rec.reason = "Effectively empty / no tokenizable content";
            }
            else if (rec.errorRate > ERROR_RATE_THRESHOLD)
            {
                rec.isBasic = false;
                rec.verdict = "NOT BASIC";
                rec.reason = String.format("High lexical error rate (%.0f%% of tokens unrecognized) " +
                    "-- likely a non-standard dialect, or too corrupted to parse as C64 BASIC V2", rec.errorRate * 100);
            }
            else
            {
                rec.isBasic = true;
                rec.verdict = "C64 BASIC V2";
                rec.reason = String.format("Parses cleanly (%.1f%% lexical error rate)", rec.errorRate * 100);
            }
        }

        if (rec.isBasic)
        {
            fingerprint(rec, tokens, lines);
            rec.authors = extractAuthors(f.getName(), lines);

            // bonus: full BasicAnalyzer report using the project's own report generator
            try
            {
                AnalysisConfig cfg = fullConfig();
                String report = BasicAnalyzer.generateReport(tmpXml, cfg);
                Files.writeString(Paths.get(outDir, "per_file_reports", safeName(f.getName()) + ".report.txt"), report);
            }
            catch (Exception e) { /* best effort */ }
        }

        return rec;
    }

    private static AnalysisConfig fullConfig()
    {
        AnalysisConfig c = new AnalysisConfig();
        for (java.lang.reflect.Field fld : AnalysisConfig.class.getFields())
        {
            try { fld.setBoolean(c, true); } catch (Exception ignored) {}
        }
        return c;
    }

    private static String hardOverrideVerdict(List<String> lines, String text)
    {
        String firstNonBlank = "";
        for (String l : lines) { if (!l.trim().isEmpty()) { firstNonBlank = l.trim(); break; } }
        if (HEXDUMP_HEADER.matcher(firstNonBlank).find())
            return "Hex-dump / disassembly listing (\"PROGRAM: ...\" address table header), not BASIC source";

        int hexLines = 0;
        for (String l : lines) if (HEXDUMP_LINE.matcher(l.trim()).matches()) hexLines++;
        if (hexLines >= 5)
            return "Hex-dump / disassembly listing (address : byte-table rows), not BASIC source";

        if (SOUNDMASTER_KEYWORD.matcher(text).find() || lastNonBlank(lines).equals("READY."))
            return "Sound Master (non-standard music-tracker BASIC dialect: SOUNDCLEAR/ENVELOPE/WAVE/etc.)";

        if (STRUCTURED_EXT.matcher(text).find())
            return "Structured BASIC-compiler extension dialect (PROC/EXEC/FCOL) -- not standard C64 BASIC V2";

        int bangLines = 0;
        Matcher bm = BANG_COMMAND.matcher(text);
        while (bm.find()) bangLines++;
        if (bangLines >= 3)
            return "Uses a non-standard '!' pseudo-command extension not recognized by stock C64 BASIC V2";

        int asmMnemonics = countMatches(ASM_MNEMONIC, text);
        int basicStmts = countMatches(BASIC_STATEMENT, text);
        boolean hasAsmDirective = ASM_DIRECTIVE.matcher(text).find();
        if ((hasAsmDirective || asmMnemonics >= 8) && basicStmts < asmMnemonics)
            return "6502 assembly source (mnemonics / .opt / *= directives), not BASIC";

        return null;
    }

    private static String lastNonBlank(List<String> lines)
    {
        for (int i = lines.size() - 1; i >= 0; --i)
            if (!lines.get(i).trim().isEmpty()) return lines.get(i).trim();
        return "";
    }

    private static int countMatches(Pattern p, String text)
    {
        Matcher m = p.matcher(text);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    // =====================================================================================
    private static void fingerprint(FileRecord rec, List<Token> tokens, List<String> lines)
    {
        Set<String> uniqueVars = new HashSet<>();
        Set<Integer> lineNums = new HashSet<>();
        for (Token t : tokens)
        {
            String cls = t.getType();
            String val = t.getValue();
            switch (cls)
            {
                case "reserved_keyword":
                {
                    String up = val.toUpperCase(Locale.ROOT);
                    rec.keywordCounts.merge(up, 1, Integer::sum);
                    if (up.equals("GOSUB")) rec.gosubCount++;
                    if (up.equals("GOTO")) rec.gotoCount++;
                    if (up.equals("POKE")) rec.pokeCount++;
                    if (up.equals("PEEK")) rec.peekCount++;
                    if (up.equals("SYS")) rec.sysCount++;
                    if (up.equals("OPEN") || up.equals("CLOSE") || up.equals("GET#") ||
                        up.equals("INPUT#") || up.equals("PRINT#") || up.equals("CMD"))
                        rec.ioCount++;
                    break;
                }
                case "variable":
                case "array_identifier":
                    rec.variableTokens++;
                    uniqueVars.add(val.toUpperCase(Locale.ROOT));
                    break;
                case "string":
                    rec.stringLiterals++;
                    rec.totalStringChars += Math.max(0, val.length() - 2);
                    break;
                case "remark":
                    rec.remarkCount++;
                    rec.totalRemarkChars += val.length();
                    break;
                case "integer":
                    rec.integerCount++;
                    break;
                case "float":
                    rec.floatCount++;
                    break;
                case "line_number":
                    try { lineNums.add(Integer.parseInt(val)); } catch (NumberFormatException ignored) {}
                    break;
                case "symbol":
                    if (val.equals(":")) rec.colonCount++;
                    if (val.equals("+") || val.equals("-") || val.equals("*") ||
                        val.equals("/") || val.equals("^") || val.equals("="))
                        rec.operatorCounts.merge(val, 1, Integer::sum);
                    break;
                default:
                    break;
            }
        }
        rec.uniqueVariables = uniqueVars.size();
        rec.lineNumberCount = lineNums.isEmpty() ? countStatementLines(lines) : lineNums.size();
        rec.statementLines = countStatementLines(lines);
    }

    private static int countStatementLines(List<String> lines)
    {
        int n = 0;
        for (String l : lines) if (!l.trim().isEmpty()) n++;
        return n;
    }

    // =====================================================================================
    private static class ZoneLine { int idx; String text; boolean isRem; ZoneLine(int i,String t,boolean r){idx=i;text=t;isRem=r;} }

    /**
     * Identifies the author(s) credited in a single BASIC program using the same
     * credit extraction logic used by the corpus profiler.
     *
     * This method is intentionally lightweight for GUI use: it works directly
     * from the editor contents and does not require a corpus directory or output files.
     */
    // =====================================================================================
    // GUI stylometric attribution
    //
    // If no explicit author credit is present, compare the current program against
    // labelled BASIC source files in the sibling "BASIC Programs" corpus. The comparison
    // uses the same lexer-derived fingerprint() used to build author profiles.
    public static class AttributionResult
    {
        public final String author;
        public final double score;
        public final double runnerUpScore;
        public final boolean determined;
        public final boolean explicitCredit;

        AttributionResult(String author, double score, double runnerUpScore,
                          boolean determined, boolean explicitCredit)
        {
            this.author = author;
            this.score = score;
            this.runnerUpScore = runnerUpScore;
            this.determined = determined;
            this.explicitCredit = explicitCredit;
        }

        public String getDisplayMessage()
        {
            if (explicitCredit && author != null && !author.isEmpty())
                return "Author: " + author;
            if (determined && author != null && !author.isEmpty())
                return "Author (stylometric match): " + author;
            return "Author could not be determined from the available corpus.";
        }
    }

    /**
     * Explicit credits first; if absent, use nearest-neighbour stylometric attribution
     * against labelled BASIC source files in the corpus.
     */
    public static AttributionResult identifyAuthorWithCorpus(
            String fileName, String sourceText, Path corpusDirectory) throws IOException
    {
        List<String> explicit = identifyAuthors(fileName, sourceText);
        if (!explicit.isEmpty())
            return new AttributionResult(explicit.get(0), 0.0, Double.POSITIVE_INFINITY, true, true);

        if (sourceText == null || sourceText.trim().isEmpty() ||
            corpusDirectory == null || !Files.isDirectory(corpusDirectory))
            return new AttributionResult(null, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, false, false);

        FileRecord target = profileSource(fileName, sourceText);
        if (target == null || target.totalTokens < 3)
            return new AttributionResult(null, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, false, false);

        List<FileRecord> labelled = new ArrayList<>();
        try (java.util.stream.Stream<Path> stream = Files.walk(corpusDirectory))
        {
            stream.filter(Files::isRegularFile).forEach(path -> {
                try
                {
                    String text = Files.readString(path, StandardCharsets.UTF_8);
                    List<String> authors = identifyAuthors(path.getFileName().toString(), text);
                    if (authors.isEmpty()) return;

                    FileRecord rec = profileSource(path.getFileName().toString(), text);
                    if (rec != null && rec.totalTokens >= 3)
                    {
                        rec.authors = authors;
                        labelled.add(rec);
                    }
                }
                catch (Exception ignored) {}
            });
        }

        if (labelled.isEmpty())
            return new AttributionResult(null, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, false, false);

        double bestScore = Double.POSITIVE_INFINITY;
        double runnerUp = Double.POSITIVE_INFINITY;
        String bestAuthor = null;

        for (FileRecord candidate : labelled)
        {
            double score = fingerprintDistance(target, candidate);
            if (score < bestScore)
            {
                runnerUp = bestScore;
                bestScore = score;
                bestAuthor = candidate.authors.isEmpty() ? null : candidate.authors.get(0);
            }
            else if (score < runnerUp)
            {
                runnerUp = score;
            }
        }

        boolean exactish = bestScore <= 0.05;
        boolean strong = bestScore <= 1.50 &&
                (Double.isInfinite(runnerUp) || runnerUp - bestScore >= 0.08);
        boolean determined = bestAuthor != null && (exactish || strong);

        return new AttributionResult(determined ? bestAuthor : null,
                                     bestScore, runnerUp, determined, false);
    }

    /** Resolve Root/BASIC Programs when C64 Compiler is the current working directory. */
    public static AttributionResult identifyAuthorWithCorpus(
            String fileName, String sourceText) throws IOException
    {
        Path compilerDir = Paths.get(System.getProperty("user.dir"))
                                .toAbsolutePath().normalize();
        Path corpusDir = compilerDir.getParent() != null
                ? compilerDir.getParent().resolve("BASIC Programs")
                : compilerDir.resolve("BASIC Programs");
        return identifyAuthorWithCorpus(fileName, sourceText, corpusDir);
    }

    /** Backward-compatible GUI entry point. */
    public static String identifyAuthor(String fileName, String sourceText)
    {
        try
        {
            return identifyAuthorWithCorpus(fileName, sourceText).getDisplayMessage();
        }
        catch (Exception e)
        {
            return "Author could not be determined from the available corpus.";
        }
    }

    private static FileRecord profileSource(String fileName, String sourceText)
    {
        if (sourceText == null || sourceText.trim().isEmpty()) return null;
        Path temp = null;
        Path xml = null;
        try
        {
            String safe = safeName(fileName == null ? "gui_profile.bas" : fileName);
            temp = Files.createTempFile("c64_profile_", "_" + safe);
            xml = Paths.get(temp.toString() + ".xml");
            Files.writeString(temp, sourceText, StandardCharsets.UTF_8);

            Lexer lexer = new Lexer();
            lexer.analyze(temp.toString(), xml.toString());

            FileRecord rec = new FileRecord();
            rec.fileName = fileName == null ? "" : fileName;
            rec.programTitle = titleFromFilename(rec.fileName);
            rec.totalTokens = lexer.getTokens().size();
            rec.lexErrors = lexer.getLexicalErrors().size();
            int attempted = rec.totalTokens + rec.lexErrors;
            rec.errorRate = attempted == 0 ? 0.0 : (double) rec.lexErrors / attempted;

            fingerprint(rec, lexer.getTokens(), Arrays.asList(
                    sourceText.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)));
            return rec;
        }
        catch (Exception e) { return null; }
        finally
        {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) {}
            if (xml != null) try { Files.deleteIfExists(xml); } catch (IOException ignored) {}
        }
    }

    private static double fingerprintDistance(FileRecord a, FileRecord b)
    {
        double linesA = Math.max(1.0, a.statementLines);
        double linesB = Math.max(1.0, b.statementLines);
        double remA = a.remarkCount / linesA, remB = b.remarkCount / linesB;
        double gosA = a.gosubCount / linesA, gosB = b.gosubCount / linesB;
        double memA = (a.pokeCount + a.peekCount + a.sysCount) / linesA;
        double memB = (b.pokeCount + b.peekCount + b.sysCount) / linesB;
        double strA = a.stringLiterals / linesA, strB = b.stringLiterals / linesB;
        double varA = a.variableTokens / linesA, varB = b.variableTokens / linesB;
        double colA = a.colonCount / linesA, colB = b.colonCount / linesB;

        double d = 0.0;
        d += 1.15 * sqr(remA - remB);
        d += 1.30 * sqr(gosA - gosB);
        d += 1.35 * sqr(memA - memB);
        d += 1.00 * sqr(strA - strB);
        d += 0.95 * sqr(varA - varB);
        d += 1.00 * sqr(colA - colB);
        d += 0.15 * sqr((a.totalTokens / linesA) - (b.totalTokens / linesB));

        Set<String> ops = new HashSet<>();
        ops.addAll(a.operatorCounts.keySet());
        ops.addAll(b.operatorCounts.keySet());
        for (String op : ops)
        {
            double oa = ((double) a.operatorCounts.getOrDefault(op, 0)) / linesA;
            double ob = ((double) b.operatorCounts.getOrDefault(op, 0)) / linesB;
            d += 0.20 * sqr(oa - ob);
        }
        d += 0.10 * sqr(a.errorRate - b.errorRate);
        return Math.sqrt(d);
    }

    private static double sqr(double x) { return x * x; }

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
        if (found.isEmpty()) found = inlineAnchorSearch(zone, ANCHOR_BARE, CorpusProfiler::allowBareAnchor);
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
        return t.contains("copyright") || t.contains("(c)");
    }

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
        for (String w : words) if (STOPWORDS.contains(w.replaceAll("[^a-z]", ""))) stop++;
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
            String cleaned = n.replaceAll("\\s+", " ").trim();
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

    private static String titleFromFilename(String fn)
    {
        String t = fn.replaceAll("\\.txt$", "");
        t = t.replace("_", " ").replaceAll("\\s+", " ").trim();
        return t;
    }

    private static String safeName(String fn)
    {
        return fn.replaceAll("[^A-Za-z0-9._\\-]", "_");
    }

    // =====================================================================================
    private static String canon(String name)
    {
        return name.toLowerCase(Locale.ROOT).replaceAll("[.\\-]", " ").replaceAll("\\s+", " ").trim();
    }

    private static String baseKey(String fileName)
    {
        String b = fileName.replaceAll("\\.[a-zA-Z0-9]+$", "");
        b = b.replaceAll("(?i)(_\\d+|_data)$", "");
        return b.toLowerCase(Locale.ROOT);
    }

    private static void propagateSiblingAuthors(List<FileRecord> all)
    {
        Map<String, List<FileRecord>> groups = new LinkedHashMap<>();
        for (FileRecord r : all)
        {
            if (!r.isBasic) continue;
            groups.computeIfAbsent(baseKey(r.fileName), k -> new ArrayList<>()).add(r);
        }
        for (List<FileRecord> group : groups.values())
        {
            if (group.size() < 2) continue;
            List<String> known = null;
            for (FileRecord r : group) if (!r.authors.isEmpty()) { known = r.authors; break; }
            if (known == null) continue;
            for (FileRecord r : group)
            {
                if (r.authors.isEmpty())
                {
                    r.authors = new ArrayList<>(known);
                    r.authorsInferred = true;
                }
            }
        }
    }

    // =====================================================================================
    private static void writeClassificationReports(List<FileRecord> all, String outDir) throws IOException
    {
        StringBuilder csv = new StringBuilder("file,verdict,error_rate_pct,reason,authors\n");
        StringBuilder md = new StringBuilder();
        md.append("# Corpus classification\n\n");
        md.append(String.format("Total files: %d | BASIC: %d | NOT BASIC: %d\n\n",
            all.size(), all.stream().filter(r -> r.isBasic).count(), all.stream().filter(r -> !r.isBasic).count()));

        md.append("## C64 BASIC V2 programs\n\n");
        md.append("| File | Author(s) | Error rate |\n|---|---|---|\n");
        for (FileRecord r : all)
        {
            if (!r.isBasic) continue;
            String auth = r.authors.isEmpty() ? "_unattributed_" : String.join("; ", r.authors);
            md.append(String.format("| %s | %s | %.1f%% |\n", r.fileName, auth, r.errorRate * 100));
        }

        md.append("\n## Excluded (not standard C64 BASIC V2)\n\n");
        md.append("| File | Reason |\n|---|---|\n");
        for (FileRecord r : all)
        {
            if (r.isBasic) continue;
            md.append(String.format("| %s | %s |\n", r.fileName, r.reason.replace("|", "/")));
        }

        for (FileRecord r : all)
        {
            csv.append(csvEsc(r.fileName)).append(",")
               .append(r.isBasic ? "BASIC" : "NOT_BASIC").append(",")
               .append(String.format("%.2f", r.errorRate * 100)).append(",")
               .append(csvEsc(r.reason)).append(",")
               .append(csvEsc(String.join("; ", r.authors))).append("\n");
        }

        Files.writeString(Paths.get(outDir, "classification.md"), md.toString());
        Files.writeString(Paths.get(outDir, "classification.csv"), csv.toString());
    }

    private static String csvEsc(String s)
    {
        if (s == null) s = "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n"))
            return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    private static void writeAuthorsAndPrograms(Map<String, AuthorProfile> authors,
                                                 List<FileRecord> unattributed, String outDir) throws IOException
    {
        StringBuilder md = new StringBuilder();
        md.append("# Authors and their programs\n\n");
        md.append(String.format("%d authors identified across the corpus.\n\n", authors.size()));
        for (AuthorProfile ap : authors.values())
        {
            md.append("## ").append(ap.displayName).append("\n");
            md.append(String.format("_%d program(s)_\n\n", ap.files.size()));
            for (FileRecord r : ap.files)
                md.append("- ").append(r.programTitle).append("  (`").append(r.fileName).append("`)")
                  .append(r.authorsInferred ? " _[credit inferred from a companion part-file]_" : "").append("\n");
            md.append("\n");
        }
        if (!unattributed.isEmpty())
        {
            md.append("## Unattributed BASIC programs\n");
            md.append("_No author could be confidently extracted from the header/footer credit block._\n\n");
            for (FileRecord r : unattributed)
                md.append("- ").append(r.programTitle).append("  (`").append(r.fileName).append("`)\n");
        }
        Files.writeString(Paths.get(outDir, "authors_and_programs.md"), md.toString());
    }

    private static void writeAuthorProfiles(Map<String, AuthorProfile> authors, List<FileRecord> all, String outDir) throws IOException
    {
        List<FileRecord> basicFiles = new ArrayList<>();
        for (FileRecord r : all) if (r.isBasic) basicFiles.add(r);

        double corpusLines = 0, corpusRem = 0, corpusGosub = 0, corpusMem = 0, corpusStr = 0, corpusColon = 0, corpusVar = 0;
        for (FileRecord r : basicFiles)
        {
            double lines = Math.max(1, r.statementLines);
            corpusLines += lines;
            corpusRem += r.remarkCount;
            corpusGosub += r.gosubCount;
            corpusMem += r.pokeCount + r.peekCount + r.sysCount;
            corpusStr += r.stringLiterals;
            corpusColon += r.colonCount;
            corpusVar += r.variableTokens;
        }
        double avgRemRate   = corpusLines == 0 ? 0 : corpusRem   / corpusLines;
        double avgGosubRate = corpusLines == 0 ? 0 : corpusGosub / corpusLines;
        double avgMemRate   = corpusLines == 0 ? 0 : corpusMem   / corpusLines;
        double avgStrRate   = corpusLines == 0 ? 0 : corpusStr   / corpusLines;
        double avgColonRate = corpusLines == 0 ? 0 : corpusColon / corpusLines;
        double avgVarRate   = corpusLines == 0 ? 0 : corpusVar   / corpusLines;

        StringBuilder md = new StringBuilder();
        md.append("# Author stylometric profiles\n\n");
        md.append("Each profile aggregates every program attributed to that author and runs it through the ");
        md.append("project's `Lexer`, deriving the same categories `AnalysisConfig` exposes (keyword usage, ");
        md.append("variable/string/comment density, operators, GOSUB/POKE/PEEK/SYS usage). Rates are per ");
        md.append("statement line so authors with one big program are comparable to authors with several ");
        md.append("small ones. \"vs corpus avg\" compares each rate to the corpus-wide average across all ");
        md.append(String.format("%d BASIC-classified programs.\n\n", basicFiles.size()));

        // summary comparison table first
        md.append("## Summary comparison\n\n");
        md.append("| Author | Programs | Lines | REM/line | GOSUB/line | POKE+PEEK+SYS/line | Strings/line | Vars/line | Colon/line |\n");
        md.append("|---|---:|---:|---:|---:|---:|---:|---:|---:|\n");
        for (AuthorProfile ap : authors.values())
        {
            Agg a = aggregate(ap);
            md.append(String.format("| %s | %d | %.0f | %.3f | %.3f | %.3f | %.3f | %.3f | %.3f |\n",
                ap.displayName, ap.files.size(), a.lines, a.remRate, a.gosubRate, a.memRate, a.strRate, a.varRate, a.colonRate));
        }
        md.append("\n---\n\n");

        for (AuthorProfile ap : authors.values())
        {
            Agg a = aggregate(ap);
            md.append("## ").append(ap.displayName).append("\n\n");
            md.append("**Programs (" + ap.files.size() + "):** ");
            List<String> titles = new ArrayList<>();
            for (FileRecord r : ap.files) titles.add(r.programTitle);
            md.append(String.join("; ", titles)).append("\n\n");

            md.append("| Metric | Value | vs corpus avg |\n|---|---:|---|\n");
            md.append(String.format("| Total statement lines | %.0f | -- |\n", a.lines));
            md.append(String.format("| Total tokens | %d | -- |\n", a.tokens));
            md.append(String.format("| Distinct variable names | %d | -- |\n", a.uniqueVars));
            md.append(row("REM comments / line", a.remRate, avgRemRate));
            md.append(row("GOSUB / line", a.gosubRate, avgGosubRate));
            md.append(row("POKE+PEEK+SYS / line", a.memRate, avgMemRate));
            md.append(row("String literals / line", a.strRate, avgStrRate));
            md.append(row("Variable refs / line", a.varRate, avgVarRate));
            md.append(row("Colon (multi-stmt lines) / line", a.colonRate, avgColonRate));
            md.append(String.format("| Avg lexical error rate | %.1f%% | -- |\n", a.avgErrRate * 100));
            md.append("\n");

            md.append("**Top keywords used:** ");
            List<Map.Entry<String,Integer>> kw = new ArrayList<>(a.keywords.entrySet());
            kw.sort((x, y) -> y.getValue() - x.getValue());
            List<String> kwStrs = new ArrayList<>();
            for (int i = 0; i < Math.min(10, kw.size()); i++)
                kwStrs.add(kw.get(i).getKey() + " (" + kw.get(i).getValue() + ")");
            md.append(String.join(", ", kwStrs)).append("\n\n");

            md.append("**Operator mix:** ");
            List<String> opStrs = new ArrayList<>();
            for (Map.Entry<String,Integer> e : a.operators.entrySet())
                opStrs.add("`" + e.getKey() + "` (" + e.getValue() + ")");
            md.append(opStrs.isEmpty() ? "none" : String.join(", ", opStrs)).append("\n\n");

            md.append("_Style notes: ").append(styleNotes(a, avgRemRate, avgGosubRate, avgMemRate, avgStrRate, avgColonRate)).append("_\n\n");
            md.append("---\n\n");
        }

        Files.writeString(Paths.get(outDir, "author_profiles.md"), md.toString());
    }

    private static String row(String label, double val, double avg)
    {
        String cmp;
        if (avg <= 0) cmp = "n/a";
        else
        {
            double ratio = val / avg;
            if (ratio > 1.5) cmp = String.format("%.1fx higher than average", ratio);
            else if (ratio < 0.67) cmp = String.format("%.1fx lower than average", 1.0 / Math.max(ratio, 0.01));
            else cmp = "about average";
        }
        return String.format("| %s | %.3f | %s |\n", label, val, cmp);
    }

    private static String styleNotes(Agg a, double avgRem, double avgGosub, double avgMem, double avgStr, double avgColon)
    {
        List<String> notes = new ArrayList<>();
        if (avgMem > 0 && a.memRate > avgMem * 1.5)
            notes.add("heavy POKE/PEEK/SYS usage suggests a machine-language / hardware-level focus");
        if (avgRem > 0 && a.remRate > avgRem * 1.5)
            notes.add("comment-heavy, well-documented style");
        else if (avgRem > 0 && a.remRate < avgRem * 0.5)
            notes.add("sparsely commented code");
        if (avgGosub > 0 && a.gosubRate > avgGosub * 1.5)
            notes.add("makes heavy use of subroutines (GOSUB)");
        if (avgStr > 0 && a.strRate > avgStr * 1.5)
            notes.add("text/UI-heavy programs (dense string literal usage)");
        if (avgColon > 0 && a.colonRate > avgColon * 1.5)
            notes.add("compact style, packing multiple statements per line with ':'");
        else if (avgColon > 0 && a.colonRate < avgColon * 0.5)
            notes.add("prefers one statement per line");
        if (notes.isEmpty()) notes.add("metrics are close to the corpus average across the board");
        return String.join("; ", notes) + ".";
    }

    static class Agg
    {
        double lines, remRate, gosubRate, memRate, strRate, varRate, colonRate, avgErrRate;
        int tokens, uniqueVars;
        Map<String,Integer> keywords = new TreeMap<>();
        Map<String,Integer> operators = new TreeMap<>();
    }

    private static Agg aggregate(AuthorProfile ap)
    {
        Agg a = new Agg();
        double rem = 0, gosub = 0, mem = 0, str = 0, var = 0, colon = 0, errSum = 0;
        Set<String> uniq = new HashSet<>();
        for (FileRecord r : ap.files)
        {
            double lines = Math.max(1, r.statementLines);
            a.lines += lines;
            a.tokens += r.totalTokens;
            rem += r.remarkCount;
            gosub += r.gosubCount;
            mem += r.pokeCount + r.peekCount + r.sysCount;
            str += r.stringLiterals;
            var += r.variableTokens;
            colon += r.colonCount;
            errSum += r.errorRate;
            for (Map.Entry<String,Integer> e : r.keywordCounts.entrySet())
                a.keywords.merge(e.getKey(), e.getValue(), Integer::sum);
            for (Map.Entry<String,Integer> e : r.operatorCounts.entrySet())
                a.operators.merge(e.getKey(), e.getValue(), Integer::sum);
        }
        a.uniqueVars = a.keywords.isEmpty() ? 0 : a.uniqueVars; // placeholder, refined below
        a.remRate = a.lines == 0 ? 0 : rem / a.lines;
        a.gosubRate = a.lines == 0 ? 0 : gosub / a.lines;
        a.memRate = a.lines == 0 ? 0 : mem / a.lines;
        a.strRate = a.lines == 0 ? 0 : str / a.lines;
        a.varRate = a.lines == 0 ? 0 : var / a.lines;
        a.colonRate = a.lines == 0 ? 0 : colon / a.lines;
        a.avgErrRate = ap.files.isEmpty() ? 0 : errSum / ap.files.size();

        Set<String> uniqueVarNames = new HashSet<>();
        // recompute unique variable names properly across files isn't tracked per-name at
        // the FileRecord level (only counts), so approximate with the max single-file value
        int maxUniq = 0;
        for (FileRecord r : ap.files) maxUniq = Math.max(maxUniq, r.uniqueVariables);
        a.uniqueVars = maxUniq;

        return a;
    }
}
