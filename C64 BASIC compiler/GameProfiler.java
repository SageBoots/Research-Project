import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/**
 * GameProfiler
 * ------------
 * Builds a "Game" category profile the same way CorpusProfiler builds author
 * profiles: extract a small set of concrete, explainable signals from every
 * program, aggregate them across a labelled set, and score any given program
 * against that aggregate.
 *
 * The 14 files the user confirmed as games (from the source repo's own
 * categorisation) are the positive-label set. There is no equivalent negative
 * ground truth, so a negative set is inferred from program titles/content
 * that are unambiguously non-game utilities (disk tools, checksummers, text
 * editors, terminal programs, hardware/monitor tools, BASIC extensions) --
 * this inference is mine, not sourced from the repo, and is flagged as such
 * in the report.
 *
 * Signals are computed by regex over the raw source text rather than the
 * Lexer's token stream, so the classifier still works on the one confirmed
 * game (Invaders.txt) that uses a non-standard PROC/EXEC compiler dialect
 * the Lexer can't tokenize cleanly.
 */
public class GameProfiler
{
    static final Set<String> LABEL_GAME = new HashSet<>(Arrays.asList(
        "Apocalypse_Now.txt", "Crown_No1.txt", "Fight_like_in_Ancient_Rome.txt", "PAC-BOY_data.txt",
        "Space_Invaders.txt", "Brain_training_with_Supermemory.txt", "Driving_SImulator.txt",
        "Emergency_Landing.txt", "Hot_Wheels.txt", "Invaders.txt", "Mastermind_as_a_4-line_poem.txt",
        "PAC-BOY.txt", "Playing_in_the_third_dimension.txt", "Race_without_a_helmet.txt"
    ));

    // Inferred by title/content, NOT source-repo ground truth -- see class javadoc.
    static final Set<String> LABEL_NOT_GAME = new HashSet<>(Arrays.asList(
        "Floppy_Disk_Master.txt", "Internal_floppy_disk.txt", "Checksum_C64", "Checksum_VC20",
        "New_check_number_64.txt", "toolkit_1.txt", "toolkit_2.txt", "View_BAM.txt",
        "Save_machine_programs_to_diskette.txt", "Save_machine_programs_to_diskette.xt",
        "Copy_program_for_relative_files.txt", "Copy_with_ease-_Super_Copy.txt",
        "List_and_deletion_protection_made_easy.txt", "Floppy_Lister.txt",
        "Track_18_-_Organizing_the_chaos.txt", "RAM_floppy.txt", "File_protect.txt",
        "Software-based_gluing.txt", "Disk_designer.txt", "Floppy_disk_magic.txt",
        "First_aid_for_the_C64_-_RENEW.txt", "Troubleshooting_made_easy_LIST-STOP.txt",
        "Read_Error_-_Theory_and_Practice.txt", "The_perfect_disk_sorter.txt",
        "Autostart_with_reverse_gear_1.txt", "Autostart_with_reverse_gear_2.txt",
        "Hypra-Load_times_four_1.txt", "Hypra-Load_times_four_2.txt", "Hypra-Load_times_four_3.txt",
        "News_from_Hypra_Load_Hypra-Perfect.txt", "SMON_Part_3.txt", "SMON_Part_4.txt",
        "User_port_display.txt", "User_port_keyboard.txt", "Character_editor.txt",
        "Supersprite_editor.txt", "Image_storage.txt", "HiRes_under_control_1.txt",
        "HiRes_under_control_2.txt", "Tiny_forth_compiler.txt",
        "Command_extension_for_Simon_s_Basic_1.txt", "Command_extension_for_Simon_s_Basic_2.txt",
        "Command_extension_for_Simon_s_Basic_3.txt", "Command_extension_for_Simon_s_Basic_4.txt",
        "Command_extension_for_Simon_s_Basic_5.txt", "Worktool.txt", "Print_list.txt",
        "Printing_like_a_painting.txt", "Formatted_listing.txt", "Newsroom_prints_in_German_1.txt",
        "Newsroom_prints_in_German_2.txt", "Top_Class_Terminal_Program_1.txt",
        "Top_Class_Terminal_Program_2.txt", "Top_Class_Terminal_Program_3.txt",
        "Black_on_white_1.txt", "Black_on_white_2.txt", "MSE_-_Typing_made_safe_and_easy.txt",
        "Typing_made_safe_and_easy.txt", "MSE_-_Cursor_control_made_easy",
        "The_search_for_synthetic.txt", "VIC_-_The_intelligent_program.txt", "KEYS.txt",
        "Programmed_LISTing_LISTX-Y_1.txt", "Programmed_LISTing_LISTX-Y_2.txt",
        "Programmed_LISTing_LISTX-Y_3.txt", "More_about_SYS.txt", "Restore_for_subroutines.txt",
        "Family_Planning_for_VC20.txt", "From_screen_to_cassette_floppy_disk.txt",
        "Keyboard_beep.txt", "Competition_Screen_page_Top_programs_on_one_screen_-_X_Equation.txt",
        "Hex-DATA_machine.txt", "DATA_generator.txt", "Electrical_engineering_drawing_with_the_VC20"
    ));

    // ---- signal regexes (raw text, case-insensitive) ------------------------------------
    static final Pattern GET_RE    = Pattern.compile("(?i)\\bGET#?");
    static final Pattern INPUT_RE  = Pattern.compile("(?i)\\bINPUT#?");
    static final Pattern RND_RE    = Pattern.compile("(?i)\\bRND\\b");
    static final Pattern SHORT_FOR_RE = Pattern.compile(
        "(?i)FOR\\s*[A-Z][A-Z0-9]*\\s*=\\s*[^:\\n]{1,20}?\\s*:?\\s*NEXT\\b");

    // Direct literal address: POKE/PEEK (53248 / 53269 / 56320 / ...)
    static final Pattern DIRECT_ADDR_RE = Pattern.compile("(?i)(POKE|PEEK)\\s*\\(?\\s*(\\d{3,5})");
    // Symbolic or literal base + small offset: POKEV+21, POKE53248+21, PEEKSI+24
    static final Pattern OFFSET_ADDR_RE = Pattern.compile(
        "(?i)(POKE|PEEK)\\s*\\(?\\s*(?:([A-Z]{1,4})|(53248|54272))\\s*\\+\\s*(\\d{1,2})");

    static final Pattern VIC_BASE_RE = Pattern.compile("(?i)\\b[A-Z]{1,3}\\s*=\\s*53248\\b");
    static final Pattern SID_BASE_RE = Pattern.compile("(?i)\\b[A-Z]{1,4}\\s*=\\s*5427[0-9]\\b");

    static final Pattern GAME_VOCAB_RE = Pattern.compile("(?i)\\b(score|highscore|punkte|spiel|spieler|spielfeld|game|" +
        "play|level|crash|crashes|win|lose|gewonnen|verloren|joystick|taste|tasten|press|gegner|schuss|treffer|leben|" +
        "angriff|feind|feindlich\\w*|vernicht\\w*|verteidig\\w*|feuer|enemy|monster|invader|invaders|ghost|alien|" +
        "shoot|fire|bomb|sieger|congratulat|herzlichen|glueck|rekorde)\\b");
    static final Pattern UTIL_VOCAB_RE = Pattern.compile("(?i)\\b(checksum|pruefsumme|diskette|directory|disk|byte|" +
        "block|sector|track|device|baud|terminal|editor|compiler|assembler|parameter|backup|format|verify|catalog|" +
        "filename|kopieren|copy)\\b");

    /** Counts POKE/PEEK hits whose *effective* address (direct literal, or base+offset,
     *  symbolic or literal base) falls within [lo, hi]. */
    static int countAddrRange(String text, int lo, int hi)
    {
        int n = 0;
        Matcher m = DIRECT_ADDR_RE.matcher(text);
        while (m.find())
        {
            try { int v = Integer.parseInt(m.group(2)); if (v >= lo && v <= hi) n++; } catch (Exception ignored) {}
        }
        Matcher m2 = OFFSET_ADDR_RE.matcher(text);
        while (m2.find())
        {
            String litBase = m2.group(3);
            int base = litBase != null ? Integer.parseInt(litBase) : -1;
            // only meaningful when the base is a known hardware base (literal 53248/54272);
            // a bare symbolic base by itself is ambiguous, so it's handled via VIC/SID_BASE_RE instead
            if (base < 0) continue;
            try
            {
                int off = Integer.parseInt(m2.group(4));
                int v = base + off;
                if (v >= lo && v <= hi) n++;
            }
            catch (Exception ignored) {}
        }
        return n;
    }

    /** Symbolic base+offset (POKEV+21 style) where V was assigned a hardware base earlier
     *  in the file -- counted once per matching offset occurrence, gated by presence of the
     *  corresponding base-assignment idiom anywhere in the file. */
    static int countSymbolicOffset(String text, boolean vicBaseSeen, boolean sidBaseSeen, int loOff, int hiOff, int base)
    {
        if (base == 53248 && !vicBaseSeen) return 0;
        if (base == 54272 && !sidBaseSeen) return 0;
        int n = 0;
        Matcher m = OFFSET_ADDR_RE.matcher(text);
        while (m.find())
        {
            if (m.group(2) == null) continue; // symbolic-base branch only
            try
            {
                int off = Integer.parseInt(m.group(4));
                if (off >= loOff && off <= hiOff) n++;
            }
            catch (Exception ignored) {}
        }
        return n;
    }

    static class Signals
    {
        String fileName, title;
        int lines;
        double getRate, inputRate, rndRate, shortForRate, spritePtrRate, joystickRate,
               collisionRate, spriteEnRate, sidBaseRate, vicBaseRate, gameVocabRate, utilVocabRate,
               getInputLogRatio;
        double score;
        boolean predictedGame;
        String label; // "GAME", "NOT_GAME", or "" (unlabeled)
    }

    static Signals compute(String fileName, String text)
    {
        Signals s = new Signals();
        s.fileName = fileName;
        s.title = fileName.replaceAll("\\.[a-zA-Z0-9]+$", "").replace("_", " ");
        int lines = 0;
        for (String l : text.split("\n", -1)) if (!l.trim().isEmpty()) lines++;
        s.lines = Math.max(1, lines);

        int get = count(GET_RE, text), input = count(INPUT_RE, text), rnd = count(RND_RE, text);
        int shortFor = count(SHORT_FOR_RE, text);
        boolean vicBase = VIC_BASE_RE.matcher(text).find();
        boolean sidBase = SID_BASE_RE.matcher(text).find();

        int spritePtr = countAddrRange(text, 2040, 2047);
        int spriteReg = countAddrRange(text, 53248, 53294)
                       + countSymbolicOffset(text, vicBase, sidBase, 0, 46, 53248);
        int collision = countAddrRange(text, 53278, 53279); // subset of spriteReg, tracked separately too
        int joystick  = countAddrRange(text, 56320, 56322);
        int sidReg    = countAddrRange(text, 54272, 54296)
                       + countSymbolicOffset(text, vicBase, sidBase, 0, 24, 54272);
        int gameVocab = count(GAME_VOCAB_RE, text), utilVocab = count(UTIL_VOCAB_RE, text);

        s.getRate = (double) get / s.lines;
        s.inputRate = (double) input / s.lines;
        s.rndRate = (double) rnd / s.lines;
        s.shortForRate = (double) shortFor / s.lines;
        s.spritePtrRate = (double) spritePtr / s.lines;
        s.joystickRate = (double) joystick / s.lines;
        s.collisionRate = (double) collision / s.lines;
        s.spriteEnRate = (double) spriteReg / s.lines;
        s.sidBaseRate = (double) sidReg / s.lines;
        s.vicBaseRate = vicBase ? 1.0 / s.lines : 0.0;
        s.gameVocabRate = (double) gameVocab / s.lines;
        s.utilVocabRate = (double) utilVocab / s.lines;
        s.getInputLogRatio = Math.log((get + 1.0) / (input + 1.0));

        return s;
    }

    static int count(Pattern p, String text)
    {
        Matcher m = p.matcher(text);
        int n = 0;
        while (m.find()) ++n;
        return n;
    }

    // ---- weighted-centroid scoring, calibrated from the labelled sets -------------------
    interface Getter { double get(Signals s); }
    static class Signal { String name; Getter g; double posMean, negMean, weight; Signal(String n, Getter g){name=n;this.g=g;} }

    static List<Signal> buildSignalDefs()
    {
        List<Signal> defs = new ArrayList<>();
        defs.add(new Signal("GET / line", s -> s.getRate));
        defs.add(new Signal("INPUT / line", s -> s.inputRate));
        defs.add(new Signal("RND / line", s -> s.rndRate));
        defs.add(new Signal("Short delay FOR..NEXT / line", s -> s.shortForRate));
        defs.add(new Signal("Sprite pointer POKE (2040-2047) / line", s -> s.spritePtrRate));
        defs.add(new Signal("Joystick PEEK (56320-56322) / line", s -> s.joystickRate));
        defs.add(new Signal("Sprite collision PEEK (53278/53279) / line", s -> s.collisionRate));
        defs.add(new Signal("Sprite register access, full VIC range (53248-53294) / line", s -> s.spriteEnRate));
        defs.add(new Signal("SID register access, full range (54272-54296) / line", s -> s.sidBaseRate));
        defs.add(new Signal("VIC base assignment (X=53248) / line", s -> s.vicBaseRate));
        defs.add(new Signal("Game-vocabulary hits / line", s -> s.gameVocabRate));
        defs.add(new Signal("Utility-vocabulary hits / line", s -> s.utilVocabRate));
        defs.add(new Signal("log(GET+1 / INPUT+1)", s -> s.getInputLogRatio));
        return defs;
    }

    static void calibrate(List<Signal> defs, List<Signals> pos, List<Signals> neg)
    {
        for (Signal d : defs)
        {
            d.posMean = pos.stream().mapToDouble(d.g::get).average().orElse(0);
            d.negMean = neg.stream().mapToDouble(d.g::get).average().orElse(0);
            d.weight = Math.abs(d.posMean - d.negMean);
        }
    }

    static double score(Signals s, List<Signal> defs)
    {
        double num = 0, den = 0;
        for (Signal d : defs)
        {
            double span = d.posMean - d.negMean;
            double t = Math.abs(span) < 1e-9 ? 0.5 : (d.g.get(s) - d.negMean) / span; // 0..1-ish position
            num += d.weight * t;
            den += d.weight;
        }
        return den == 0 ? 0.5 : num / den;
    }

    // =====================================================================================
    // GUI-facing API: classify a single in-editor program against the labelled corpus,
    // the same pattern CorpusProfiler.identifyAuthorWithCorpus() uses for authorship.
    // =====================================================================================
    public static class TypeClassificationResult
    {
        public final String predictedType;   // "Game" or "Not a Game"; null if undetermined
        public final double score;
        public final boolean determined;
        public final List<String> topSignals;

        TypeClassificationResult(String predictedType, double score, boolean determined, List<String> topSignals)
        {
            this.predictedType = predictedType;
            this.score = score;
            this.determined = determined;
            this.topSignals = topSignals;
        }

        public String getDisplayMessage()
        {
            if (!determined || predictedType == null)
                return "Program type could not be determined (labelled comparison corpus not available).";
            StringBuilder sb = new StringBuilder();
            sb.append("Predicted type: ").append(predictedType)
              .append(String.format("  (score %.2f, threshold 0.50)", score)).append("\n\n");
            /*sb.append("Note: only Game vs. Not-a-Game is currently supported. Finance / Hardware / Music / ")
              .append("Word Processing / Graphics / Extension / General Application are not yet implemented ")
              .append("as separate categories.\n");
            if (!topSignals.isEmpty())
            {
                sb.append("\nMost influential signals for this corpus:\n");
                for (String s : topSignals) sb.append("  - ").append(s).append("\n");
            }*/
            return sb.toString();
        }
    }

    /** Loads only the labelled (positive/negative) files from a corpus directory. */
    private static List<Signals>[] loadLabelled(Path corpusDirectory) throws IOException
    {
        List<Signals> pos = new ArrayList<>();
        List<Signals> neg = new ArrayList<>();
        if (corpusDirectory != null && Files.isDirectory(corpusDirectory))
        {
            try (java.util.stream.Stream<Path> stream = Files.walk(corpusDirectory))
            {
                for (Path path : (Iterable<Path>) stream.filter(Files::isRegularFile)::iterator)
                {
                    String name = path.getFileName().toString();
                    boolean isPos = LABEL_GAME.contains(name), isNeg = LABEL_NOT_GAME.contains(name);
                    if (!isPos && !isNeg) continue;
                    try
                    {
                        String text = Files.readString(path, StandardCharsets.UTF_8);
                        Signals s = compute(name, text);
                        (isPos ? pos : neg).add(s);
                    }
                    catch (Exception ignored) {}
                }
            }
        }
        @SuppressWarnings("unchecked")
        List<Signals>[] result = new List[]{pos, neg};
        return result;
    }

    /** Classify a program's source text against every labelled file found under corpusDirectory. */
    public static TypeClassificationResult classifyProgram(String fileName, String sourceText, Path corpusDirectory)
            throws IOException
    {
        if (sourceText == null || sourceText.trim().isEmpty())
            return new TypeClassificationResult(null, 0, false, Collections.emptyList());

        List<Signals>[] labelled = loadLabelled(corpusDirectory);
        List<Signals> pos = labelled[0], neg = labelled[1];
        if (pos.isEmpty() || neg.isEmpty())
            return new TypeClassificationResult(null, 0, false, Collections.emptyList());

        List<Signal> defs = buildSignalDefs();
        calibrate(defs, pos, neg);

        Signals target = compute(fileName == null ? "editor_program.bas" : fileName, sourceText);
        double sc = score(target, defs);

        List<Signal> sorted = new ArrayList<>(defs);
        sorted.sort((a, b) -> Double.compare(b.weight, a.weight));
        List<String> topSignals = new ArrayList<>();
        for (int i = 0; i < Math.min(3, sorted.size()); i++) topSignals.add(sorted.get(i).name);

        return new TypeClassificationResult(sc >= 0.5 ? "Game" : "Not a Game", sc, true, topSignals);
    }

    /** Resolves Root/BASIC Programs when C64 Compiler is the current working directory
     *  (same convention CorpusProfiler uses for stylometric author attribution). */
    public static TypeClassificationResult classifyProgram(String fileName, String sourceText) throws IOException
    {
        Path compilerDir = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path corpusDir = compilerDir.getParent() != null
                ? compilerDir.getParent().resolve("BASIC Programs")
                : compilerDir.resolve("BASIC Programs");
        return classifyProgram(fileName, sourceText, corpusDir);
    }

    public static void main(String[] args) throws Exception
    {
        String corpusDir = args.length > 0 ? args[0] : "/home/claude/corpus";
        String outDir = args.length > 1 ? args[1] : "/home/claude/work/analysis";
        Files.createDirectories(Paths.get(outDir));

        File[] files = new File(corpusDir).listFiles(File::isFile);
        Arrays.sort(files, Comparator.comparing(File::getName));

        List<Signals> all = new ArrayList<>();
        for (File f : files)
        {
            String text = Files.readString(f.toPath(), StandardCharsets.UTF_8);
            Signals s = compute(f.getName(), text);
            if (LABEL_GAME.contains(f.getName())) s.label = "GAME";
            else if (LABEL_NOT_GAME.contains(f.getName())) s.label = "NOT_GAME";
            else s.label = "";
            all.add(s);
        }

        List<Signals> pos = all.stream().filter(s -> s.label.equals("GAME")).collect(java.util.stream.Collectors.toList());
        List<Signals> neg = all.stream().filter(s -> s.label.equals("NOT_GAME")).collect(java.util.stream.Collectors.toList());

        List<Signal> defs = buildSignalDefs();
        calibrate(defs, pos, neg);

        double threshold = 0.5; // midpoint between the two calibration group means, by construction
        int tp = 0, fn = 0, tn = 0, fp = 0;
        for (Signals s : all)
        {
            s.score = score(s, defs);
            s.predictedGame = s.score >= threshold;
            if (s.label.equals("GAME")) { if (s.predictedGame) tp++; else fn++; }
            if (s.label.equals("NOT_GAME")) { if (!s.predictedGame) tn++; else fp++; }
        }

        writeProfileReport(defs, pos, neg, all, tp, fn, tn, fp, outDir);
        writeClassificationCsv(all, outDir);

        System.out.println("Positive (labelled game) files: " + pos.size());
        System.out.println("Negative (inferred non-game) files: " + neg.size());
        System.out.println("Calibration recall on labelled games: " + tp + "/" + (tp + fn));
        System.out.println("Calibration specificity on labelled non-games: " + tn + "/" + (tn + fp));
        System.out.println("Total files scored: " + all.size());
        System.out.println("Predicted GAME overall: " + all.stream().filter(s -> s.predictedGame).count());
    }

    private static void writeClassificationCsv(List<Signals> all, String outDir) throws IOException
    {
        StringBuilder csv = new StringBuilder("file,label,predicted,score\n");
        for (Signals s : all)
            csv.append(csvEsc(s.fileName)).append(",").append(s.label.isEmpty() ? "unlabeled" : s.label)
               .append(",").append(s.predictedGame ? "GAME" : "NOT_GAME")
               .append(",").append(String.format("%.3f", s.score)).append("\n");
        Files.writeString(Paths.get(outDir, "game_classification.csv"), csv.toString());
    }

    private static String csvEsc(String s)
    {
        if (s.contains(",") || s.contains("\"")) return "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    private static void writeProfileReport(List<Signal> defs, List<Signals> pos, List<Signals> neg,
                                            List<Signals> all, int tp, int fn, int tn, int fp,
                                            String outDir) throws IOException
    {
        StringBuilder md = new StringBuilder();
        md.append("# Game category profile\n\n");
        md.append("A weighted-centroid classifier: each signal is a regex-derived rate computed directly from the ");
        md.append("raw source text (not the Lexer token stream), so it still works on the one confirmed game that ");
        md.append("uses a non-standard PROC/EXEC compiler dialect (`Invaders.txt`). Each signal's weight is how far ");
        md.append("apart its average value is between the labelled game and labelled non-game groups; a file's score ");
        md.append("is the weighted average of where its own rate falls between those two group means (0 = typical ");
        md.append("non-game, 1 = typical game). Files scoring >= 0.5 are predicted GAME.\n\n");

        md.append("**Positive label set:** ").append(pos.size())
          .append(" files confirmed as games in the source repo (user-supplied ground truth).\n\n");
        md.append("**Negative label set:** ").append(neg.size())
          .append(" files inferred by Claude from titles/content as non-game utilities (disk tools, checksummers, ");
        md.append("editors, terminal programs, hardware tools, BASIC extensions) -- **not** source-repo ground truth.\n\n");

        md.append("## Calibration fit (on the labelled files themselves)\n\n");
        md.append(String.format("- Recall on labelled games: %d/%d correctly predicted GAME\n", tp, tp + fn));
        md.append(String.format("- Specificity on labelled non-games: %d/%d correctly predicted NOT_GAME\n", tn, tn + fp));
        md.append("\n");

        md.append("## Signal weights and group means\n\n");
        md.append("| Signal | Game mean | Non-game mean | Weight |\n|---|---:|---:|---:|\n");
        List<Signal> sorted = new ArrayList<>(defs);
        sorted.sort((a, b) -> Double.compare(b.weight, a.weight));
        for (Signal d : sorted)
            md.append(String.format("| %s | %.4f | %.4f | %.4f |\n", d.name, d.posMean, d.negMean, d.weight));
        md.append("\n");

        md.append("## Labelled games -- individual scores\n\n");
        md.append("| Program | Score | Predicted |\n|---|---:|---|\n");
        for (Signals s : pos.stream().sorted((a, b) -> Double.compare(b.score, a.score)).collect(java.util.stream.Collectors.toList()))
            md.append(String.format("| %s | %.3f | %s |\n", s.title, s.score, s.predictedGame ? "GAME" : "NOT_GAME"));
        md.append("\n");

        md.append("## Labelled non-games -- individual scores\n\n");
        md.append("| Program | Score | Predicted |\n|---|---:|---|\n");
        for (Signals s : neg.stream().sorted((a, b) -> Double.compare(b.score, a.score)).collect(java.util.stream.Collectors.toList()))
            md.append(String.format("| %s | %.3f | %s |\n", s.title, s.score, s.predictedGame ? "GAME" : "NOT_GAME"));
        md.append("\n");

        md.append("## Every other (unlabeled) corpus file, scored\n\n");
        md.append("These were not used to calibrate the classifier; scoring them is a sanity check / demonstration ");
        md.append("of applying the profile to an arbitrary program.\n\n");
        md.append("| Program | Score | Predicted |\n|---|---:|---|\n");
        List<Signals> unlabeled = all.stream().filter(s -> s.label.isEmpty())
                .sorted((a, b) -> Double.compare(b.score, a.score)).collect(java.util.stream.Collectors.toList());
        for (Signals s : unlabeled)
            md.append(String.format("| %s | %.3f | %s |\n", s.title, s.score, s.predictedGame ? "GAME" : "NOT_GAME"));

        md.append("## Known confusions and limitations\n\n");
        md.append("- **Menu-driven utilities vs. games**: programs with heavy `GET`-based key-press menus (disk ");
        md.append("directory tools, terminal programs) can score as GAME purely on the GET/INPUT signal even ");
        md.append("with no actual gameplay -- e.g. `Track 18 - Organizing the chaos.txt`, the `Top Class Terminal ");
        md.append("Program` series.\n");
        md.append("- **Music vs. games**: SID register access is a strong game signal (sound effects), but it ");
        md.append("fires just as hard for pure music pieces -- e.g. `Sound Master 3.txt` (\"Moonlight Shadow\") ");
        md.append("scores as GAME.\n");
        md.append("- **Loader-only visible logic**: `PAC-BOY.txt`/`PAC-BOY_data.txt` load and hand off to a machine-");
        md.append("code binary (`LOAD\"ma-pac\",8,1`); the actual gameplay (ghost AI, collision, scoring) runs in ");
        md.append("that binary and is invisible to a BASIC-source classifier -- the visible BASIC is mostly a menu/");
        md.append("loader wrapper, which structurally resembles a utility.\n");
        md.append("- **Non-standard dialect**: `Invaders.txt` abstracts hardware access through custom `PROC`/`EXEC`/");
        md.append("`fill`/`mem:design` commands rather than `POKE`/`PEEK`, so the hardware-address signals don't ");
        md.append("apply to it at all; only its `GET` usage and English/German game vocabulary carry any signal.\n");
        md.append("- **Minimalist, non-visual games**: `Mastermind as a 4-line poem.txt` is a 4-line, code-golfed, ");
        md.append("purely numeric logic game with no sprites, sound, or vocabulary cues -- nothing in the current ");
        md.append("signal set is built to catch this.\n");
        md.append("- **Turn-based / board games without sound**: unlabeled `Chess for the C64` and `Samurai Strategy ");
        md.append("game` both score NOT_GAME -- they render a board with `PRINT`/colour codes and take moves via ");
        md.append("`INPUT`-based coordinate entry rather than `GET`/joystick, and have no SID sound effects, so ");
        md.append("none of the current signals fire. `Playing in the third dimension` (also board-based) escapes ");
        md.append("this only because it adds SID move-sound effects. A signal for a rendered coordinate grid / ");
        md.append("board (repeated `PRINT` cells in a loop) would likely help catch this whole sub-category.\n\n");

        Files.writeString(Paths.get(outDir, "game_profile.md"), md.toString());
    }
}