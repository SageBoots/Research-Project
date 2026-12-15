import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.*;

/**
 * PredictionPanel
 * ---------------
 * Plays a CategoryPredictor result back in real time, in the radar chart's place.
 *
 *  1. Analysis. The program's chart is analysed spoke by spoke (all 60 data points). Its
 *     points grow and shrink while they wait to be analysed; as the analysis reaches a
 *     point it swells, springs out and settles at the program's real value. Each analysed
 *     spoke adds its standardised squared difference to every category's distance -- the
 *     running sum of the discriminant score delta_k -- and the categories that currently
 *     fit best show through behind the program, more strongly the more likely they are.
 *     The live standings beside the chart give those running probabilities.
 *  2. Verdict. Once every spoke has been analysed, the predicted category's centroid takes
 *     over the background, the other candidates fade, and the verdict is shown.
 *  3. Next best fits. Smaller charts under the verdict show the program against the 2nd,
 *     3rd and 4th best fitting categories; the probability of every category runs along the
 *     bottom.
 *  4. Switching. Clicking one of the smaller charts swaps it with the big chart: its category
 *     morphs onto the big chart and the one shown there drops into the clicked card (the
 *     predicted category then sits among the small charts, marked 1st). Keys 1-4 show that
 *     best fit. The verdict card always shows the prediction.
 *
 * A click, Space or Enter skips to the verdict; R analyses again; Esc or "Back to chart"
 * calls the back action; "How it works" calls the explain action (algorithm and references).
 *
 * Corpus loop (setLoop): MainGUI plays one labelled corpus program after another, without
 * end. Each verdict is marked right or wrong against the program's own category folder, the
 * header keeps the round's running score, and HOLD_MS after the next best fits appear the
 * next program starts (the countdown runs along the foot of the verdict card). Space, Enter,
 * the right arrow or N go to the next program at once; L or the "Stop the loop" button stop.
 *
 * Normalised view (setNormalised): every chart on the screen is drawn standardised by the
 * prediction's own model (RadarChart.Normalisation.of): the dashed ring is the training
 * programs' mean, each ring one spread s_j + s_0, so the gap between the program and a
 * centroid on a spoke, counted in rings, is exactly the term the predictor squares and adds.
 */
public class PredictionPanel extends JComponent implements Scrollable
{
    /**
     * Below this size the screen would overlap itself, so it stops shrinking and the scroll
     * pane around it (MainGUI) scrolls instead; above it, it fills the view.
     */
    static final Dimension SMALLEST = new Dimension(700, 360);

    // chart chrome, as RadarChartPanel
    private static final Color SURFACE = new Color(0xfcfcfb);
    private static final Color INK_PRIMARY = new Color(0x0b0b0b);
    private static final Color INK_SECONDARY = new Color(0x52514e);
    private static final Color INK_MUTED = new Color(0x898781);
    private static final Color GRIDLINE = new Color(0xe1e0d9);
    private static final Color BASELINE = new Color(0xc3c2b7);
    private static final Color CARD = new Color(0xf4f3ef);
    private static final Color ACCENT = new Color(0x40318d);      // indigo, the analyzer's accent
    private static final Color ANALYSED = new Color(0xc9c4ec);
    private static final Color HIGHLIGHT_ROW = new Color(0xe9e7f6);   // the category on the big chart; hovered cards
    private static final RadarChart.Style PROGRAM_STYLE = RadarChart.Style.BLUE;

    // timeline (milliseconds from the start)
    static final int ANALYSE_MS = 4200;                    // the analysis goes once round all spokes
    static final int SETTLE_MS = 520;                      // an analysed point springs to its value within this time
    static final int VERDICT_START = ANALYSE_MS + 350;
    static final int VERDICT_MS = 650;
    static final int RUNNER_UP_START = VERDICT_START + 550, RUNNER_UP_GAP = 260;
    static final int RUNNERS_UP = 3;
    static final int TOTAL_MS = RUNNER_UP_START + RUNNERS_UP * RUNNER_UP_GAP + 450;
    static final int SWITCH_MS = 420;                      // a swapped-in category morphs onto the big chart
    static final int HOLD_MS = 3500;                       // corpus loop: the verdict stays this long
    private static final Color RIGHT = new Color(0x1b7a3a);   // corpus loop: right / wrong marks
    private static final Color WRONG = new Color(0xb3261e);

    private CategoryPredictor.Result result;
    private RadarChart.Normalisation norm;   // the normalised view of the result's model
    private boolean normalised;
    private String programName = "", author;
    private long startNanos;
    private final Timer timer, switchTimer;
    private Runnable onBack, onExplain, onFinished;

    // the corpus loop: what MainGUI says about the program on show, and the pause before the next
    private LoopStatus loop;
    private final Timer holdTimer;
    private long holdStartNanos;
    private long holdPausedMs = -1;          // >= 0 while the countdown is paused (a dialog is open)
    private boolean holdBlocked;             // a countdown that starts now starts paused
    private Runnable onLoopToggle, onNext;

    // which best fit (0 = the prediction) is on the big chart, and which is in each small card
    private int shownRank, previousRank, switchedSlot = -1;
    private int[] slots = new int[0];
    private long switchNanos;

    // geometry of the last paint (buttons, cards, the big chart for tooltips)
    private Rectangle backButton, explainLink, replayButton, loopButton;
    private Rectangle[] cardRects = new Rectangle[0];
    private double bigCx, bigCy, bigR;
    private boolean hoverBack, hoverExplain, hoverReplay, hoverLoop;
    private int hoverCard = -1;

    public PredictionPanel()
    {
        setOpaque(true);
        setBackground(SURFACE);
        setFocusable(true);
        setToolTipText("");
        timer = new Timer(16, e ->
        {
            repaint();
            if (elapsed() >= TOTAL_MS)
            {
                ((Timer) e.getSource()).stop();
                if (onFinished != null) onFinished.run();
                if (loop != null) startHold();
            }
        });
        holdTimer = new Timer(40, e ->
        {
            repaint();
            if (holdElapsed() >= HOLD_MS) next();
        });
        switchTimer = new Timer(16, e ->
        {
            repaint();
            if (switchProgress() >= 1) ((Timer) e.getSource()).stop();
        });
        MouseAdapter mouse = new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent e)
            {
                requestFocusInWindow();
                Point p = e.getPoint();
                if (backButton != null && backButton.contains(p)) { if (onBack != null) onBack.run(); return; }
                if (explainLink != null && explainLink.contains(p)) { if (onExplain != null) onExplain.run(); return; }
                if (replayButton != null && replayButton.contains(p)) { replay(); return; }
                if (loopButton != null && loopButton.contains(p)) { if (onLoopToggle != null) onLoopToggle.run(); return; }
                int card = cardAt(p);
                if (card >= 0) { swapWithBigChart(card); return; }
                skip();
            }

            @Override
            public void mouseMoved(MouseEvent e)
            {
                Point p = e.getPoint();
                boolean b = backButton != null && backButton.contains(p);
                boolean x = explainLink != null && explainLink.contains(p);
                boolean r = replayButton != null && replayButton.contains(p);
                boolean l = loopButton != null && loopButton.contains(p);
                int c = cardAt(p);
                setCursor(Cursor.getPredefinedCursor(b || x || r || l || c >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                if (b != hoverBack || x != hoverExplain || r != hoverReplay || l != hoverLoop || c != hoverCard)
                {
                    hoverBack = b;
                    hoverExplain = x;
                    hoverReplay = r;
                    hoverLoop = l;
                    hoverCard = c;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e)
            {
                if (hoverCard >= 0 || hoverBack || hoverExplain || hoverReplay || hoverLoop)
                {
                    hoverCard = -1;
                    hoverBack = hoverExplain = hoverReplay = hoverLoop = false;
                    repaint();
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        bind("ESCAPE", "back", () -> { if (onBack != null) onBack.run(); });
        bind("SPACE", "skip", this::skipOrNext);
        bind("ENTER", "skip2", this::skipOrNext);
        bind("R", "replay", this::replay);
        bind("H", "explain", () -> { if (onExplain != null) onExplain.run(); });
        bind("L", "loop", () -> { if (onLoopToggle != null) onLoopToggle.run(); });
        bind("RIGHT", "nextProgram", () -> { if (loop != null) next(); });
        bind("N", "nextProgram2", () -> { if (loop != null) next(); });
        for (int i = 1; i <= RUNNERS_UP + 1; i++)
        {
            final int rank = i - 1;
            bind(String.valueOf(i), "show" + i, () -> showRank(rank));
            bind("NUMPAD" + i, "showPad" + i, () -> showRank(rank));
        }
    }

    private void bind(String key, String name, Runnable action)
    {
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction()
        {
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    public void setOnBack(Runnable r) { onBack = r; }
    public void setOnExplain(Runnable r) { onExplain = r; }
    /** Called once the verdict and the next best fits are fully shown. */
    public void setOnFinished(Runnable r) { onFinished = r; }
    public CategoryPredictor.Result getResult() { return result; }
    /** Called by the loop button and the L key (start or stop the corpus loop). */
    public void setOnLoopToggle(Runnable r) { onLoopToggle = r; }
    /** Called when the corpus loop should move on to the next program. */
    public void setOnNext(Runnable r) { onNext = r; }

    // ---- the corpus loop ---------------------------------------------------------------

    /** What the corpus loop says about the program on show; the counts are before this program. */
    public static final class LoopStatus
    {
        public final int position, total, round;    // program `position` (1-based) of `total`, in round `round`
        public final int rightBefore, doneBefore;   // the round's score before this program
        public final String trueCategory;           // the program's own category folder

        public LoopStatus(int position, int total, int round, int rightBefore, int doneBefore, String trueCategory)
        {
            this.position = position;
            this.total = total;
            this.round = round;
            this.rightBefore = rightBefore;
            this.doneBefore = doneBefore;
            this.trueCategory = trueCategory;
        }
    }

    /** Marks the program on show as part of the corpus loop (null: not looping). */
    public void setLoop(LoopStatus status)
    {
        loop = status;
        holdTimer.stop();
        holdPausedMs = -1;
        if (loop != null && isFinished()) startHold();
        repaint();
    }

    public boolean isLooping() { return loop != null; }

    public LoopStatus getLoop() { return loop; }

    /** Whether the program on show was predicted right (only meaningful while looping). */
    public boolean isRight() { return loop != null && result != null && result.best().equals(loop.trueCategory); }

    /** Pauses (or resumes) the countdown to the next program, e.g. while a dialog is open. */
    public void pauseHold(boolean pause)
    {
        holdBlocked = pause;
        if (!holdTimer.isRunning()) return;
        if (pause && holdPausedMs < 0) holdPausedMs = holdElapsed();
        else if (!pause && holdPausedMs >= 0)
        {
            holdStartNanos = System.nanoTime() - holdPausedMs * 1_000_000L;
            holdPausedMs = -1;
        }
    }

    /** Milliseconds of the pause before the next program so far (0 when not counting down). */
    public long holdElapsed()
    {
        if (!holdTimer.isRunning()) return 0;
        if (holdPausedMs >= 0) return holdPausedMs;
        return (System.nanoTime() - holdStartNanos) / 1_000_000L;
    }

    public boolean isHolding() { return holdTimer.isRunning(); }

    private void startHold()
    {
        holdStartNanos = System.nanoTime();
        holdPausedMs = holdBlocked ? 0 : -1;
        holdTimer.restart();
    }

    /** Corpus loop: on to the next program now. */
    public void next()
    {
        if (loop == null) return;
        holdTimer.stop();
        holdPausedMs = -1;
        if (onNext != null) onNext.run();
    }

    /** Space / Enter: skip to the verdict, or once it is shown in the loop, go to the next program. */
    private void skipOrNext()
    {
        if (loop != null && isFinished()) next();
        else skip();
    }

    // ---- Scrollable: fill the view, but never get smaller than SMALLEST ------------------

    @Override public Dimension getPreferredSize() { return new Dimension(SMALLEST); }
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 16; }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
    {
        return Math.max(16, (orientation == SwingConstants.VERTICAL ? visible.height : visible.width) - 32);
    }

    @Override
    public boolean getScrollableTracksViewportWidth()
    {
        return !(getParent() instanceof JViewport) || getParent().getWidth() >= SMALLEST.width;
    }

    @Override
    public boolean getScrollableTracksViewportHeight()
    {
        return !(getParent() instanceof JViewport) || getParent().getHeight() >= SMALLEST.height;
    }

    /** Draws every chart standardised spoke by spoke, in the units the predictor measures distance in. */
    public void setNormalised(boolean on)
    {
        normalised = on;
        repaint();
    }

    public boolean isNormalised() { return normalised; }

    /**
     * Where a spoke position (0 .. 1, NaN = n/a) is drawn on spoke j, 0 (centre) .. 1 (rim):
     * the position itself, or in the normalised view its standardised position. n/a stays at
     * the centre.
     */
    private double radial(int j, double v)
    {
        if (Double.isNaN(v)) return 0;
        if (!normalised || norm == null) return clamp(v);
        double r = norm.radius(result.dataPoints[j], clamp(v));
        return Double.isNaN(r) ? 0 : r;
    }

    /** Starts playing a prediction for the named program. */
    public void start(CategoryPredictor.Result r, String name, String author)
    {
        this.result = r;
        this.norm = r == null ? null : RadarChart.Normalisation.of(r);
        this.programName = name == null ? "" : name;
        this.author = author;
        replay();
    }

    public void replay()
    {
        if (result == null) return;
        holdTimer.stop();
        holdPausedMs = -1;
        resetView();
        startNanos = System.nanoTime();
        timer.restart();
        repaint();
    }

    /** The prediction back on the big chart, the 2nd, 3rd and 4th best fits in the cards. */
    private void resetView()
    {
        int count = result == null ? 0 : Math.max(0, Math.min(RUNNERS_UP, result.ranking.length - 1));
        slots = new int[count];
        for (int i = 0; i < count; i++) slots[i] = i + 1;
        cardRects = new Rectangle[count];
        shownRank = previousRank = 0;
        switchedSlot = hoverCard = -1;
        switchNanos = 0;
        switchTimer.stop();
    }

    /** Which best fit is on the big chart: 0 is the prediction, 1 the 2nd best fit, and so on. */
    public int getShownRank() { return shownRank; }

    /**
     * Swaps the small chart in the given card with the big chart: its category moves onto the
     * big chart and the one shown there takes the card's place.
     */
    public void swapWithBigChart(int slot)
    {
        if (result == null || slot < 0 || slot >= slots.length) return;
        if (!isFinished()) skip();
        int incoming = slots[slot];
        slots[slot] = shownRank;
        previousRank = shownRank;
        shownRank = incoming;
        switchedSlot = slot;
        switchNanos = System.nanoTime();
        switchTimer.restart();
        if (holdTimer.isRunning() && holdPausedMs < 0) holdStartNanos = System.nanoTime();   // give time to look
        firePropertyChange("shownRank", previousRank, shownRank);
        repaint();
    }

    /** Puts the given best fit (0 = the prediction) on the big chart, if it is one of the cards. */
    public void showRank(int rank)
    {
        if (result == null || rank == shownRank) return;
        for (int i = 0; i < slots.length; i++)
            if (slots[i] == rank) { swapWithBigChart(i); return; }
    }

    /** 0 while a swapped-in category is morphing onto the big chart .. 1 when it is there. */
    private double switchProgress()
    {
        if (switchNanos == 0) return 1;
        return ease((System.nanoTime() - switchNanos) / 1e6 / SWITCH_MS);
    }

    /** The card under the point, if its chart is shown and can be clicked; -1 otherwise. */
    private int cardAt(Point p)
    {
        for (int i = 0; i < cardRects.length; i++)
            if (cardRects[i] != null && cardRects[i].contains(p)) return i;
        return -1;
    }

    /** "1st", "2nd", ... for a rank index (0 = the best fit). */
    static String place(int rankIndex)
    {
        int n = rankIndex + 1;
        return n + (n % 100 >= 11 && n % 100 <= 13 ? "th" : n % 10 == 1 ? "st" : n % 10 == 2 ? "nd" : n % 10 == 3 ? "rd" : "th");
    }

    /** Jumps to the verdict. */
    public void skip()
    {
        if (result == null || isFinished()) return;
        startNanos = System.nanoTime() - (long) TOTAL_MS * 1_000_000L;
        repaint();
    }

    public boolean isFinished() { return result != null && elapsed() >= TOTAL_MS; }

    private long elapsed()
    {
        return result == null ? 0 : Math.min(TOTAL_MS, (System.nanoTime() - startNanos) / 1_000_000L);
    }

    // =====================================================================================
    // The analysis, as a function of time
    // =====================================================================================

    /** Spokes analysed so far, with a fraction for the one being analysed (0 .. 60). */
    private double progress(long t)
    {
        return result.dataPoints.length * Math.max(0, Math.min(1, t / (double) ANALYSE_MS));
    }

    /** When spoke j is analysed. */
    private double analysedAt(int j)
    {
        return ANALYSE_MS * (j + 0.5) / result.dataPoints.length;
    }

    /**
     * Running probabilities after `progress` spokes: every category's partial distance (the
     * spoke being analysed counts in proportion), then p_k = exp(-delta_k/2) / sum. With
     * equal priors the prior term cancels.
     */
    private double[] runningProbabilities(double progress)
    {
        int K = result.categories.size(), n = result.dataPoints.length;
        double[] partial = new double[K];
        int whole = (int) Math.floor(progress);
        double frac = progress - whole;
        for (int k = 0; k < K; k++)
        {
            for (int j = 0; j < Math.min(whole, n); j++) partial[k] += result.contribution[k][j];
            if (whole < n) partial[k] += frac * result.contribution[k][whole];
        }
        return CategoryPredictor.probabilities(partial);
    }

    /**
     * Where spoke j's point is drawn at time t (0 centre .. 1 rim). Before it is analysed it
     * grows and shrinks around a fraction of its value; when analysed it springs out past
     * its value and settles there; after that it stays put.
     */
    private double pointPosition(int j, long t)
    {
        double v = result.position[j];
        double value = Double.isNaN(v) ? 0 : Math.max(0, Math.min(1, v));
        double u = t - analysedAt(j);
        if (u < 0)
        {
            double phase = j * 2.39996 + t / 210.0;          // every point breathes at its own phase
            double s = Math.sin(phase);
            return clamp(value * (0.55 + 0.4 * s) + 0.05 * (1 + s));
        }
        if (u < SETTLE_MS)
        {
            double spring = Math.exp(-u / 120.0) * Math.sin(u / 42.0);
            return clamp(value + 0.22 * spring * (0.35 + value));
        }
        return value;
    }

    /** Marker size of spoke j's point at time t: it swells as it is analysed. */
    private double pointSize(int j, long t)
    {
        double u = (t - analysedAt(j)) / 95.0;
        return RadarChartPanel.MARKER_SIZE + 7 * Math.exp(-u * u);
    }

    /** The data point being analysed (-1 before and after the analysis). */
    private int current(long t)
    {
        if (t <= 0 || t >= ANALYSE_MS) return -1;
        return Math.min(result.dataPoints.length - 1, (int) Math.floor(progress(t)));
    }

    private static double clamp(double v) { return Double.isNaN(v) ? 0 : Math.max(0, Math.min(1, v)); }

    private static double ease(double u)
    {
        u = Math.max(0, Math.min(1, u));
        return 1 - Math.pow(1 - u, 3);
    }

    // =====================================================================================
    // Painting
    // =====================================================================================

    @Override
    protected void paintComponent(Graphics g)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        try
        {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setColor(SURFACE);
            g2.fillRect(0, 0, getWidth(), getHeight());
            if (result == null)
            {
                g2.setColor(INK_SECONDARY);
                g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
                g2.drawString("Predicting…", 24, 40);
                return;
            }
            paintPrediction(g2, getWidth(), getHeight(), elapsed());
        }
        finally
        {
            g2.dispose();
        }
    }

    private void paintPrediction(Graphics2D g2, int w, int h, long t)
    {
        int margin = 16;
        Font small = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
        Font body = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        int n = result.dataPoints.length;
        double progress = progress(t);
        int cur = current(t);
        double verdict = ease((t - VERDICT_START) / (double) VERDICT_MS);    // 0 while analysing .. 1 when decided
        boolean finished = t >= TOTAL_MS;
        double[] running = verdict > 0 ? result.probability : runningProbabilities(progress);

        // --- top bar: back, title, analyse again, how it works
        // every button carries its key, in grey after its label
        String back = "←  Back to chart";
        backButton = new Rectangle(margin, 8, pillWidth(g2, back, "Esc"), 26);
        pill(g2, backButton, back, "Esc", hoverBack);
        g2.setFont(small.deriveFont(Font.BOLD));
        String explain = "How it works · references";
        int ew = g2.getFontMetrics().stringWidth(explain);
        g2.setFont(small);
        int keyHW = g2.getFontMetrics().stringWidth("H");
        explainLink = new Rectangle(w - margin - ew - keyHW - 10, 12, ew + keyHW + 10, 18);
        g2.setFont(small.deriveFont(Font.BOLD));
        g2.setColor(hoverExplain ? ACCENT.darker() : ACCENT);
        g2.drawString(explain, explainLink.x + 2, explainLink.y + 13);
        g2.drawLine(explainLink.x + 2, explainLink.y + 15, explainLink.x + 2 + ew, explainLink.y + 15);
        g2.setFont(small);
        g2.setColor(Shortcuts.KEY_INK);
        g2.drawString("H", explainLink.x + 2 + ew + 6, explainLink.y + 13);
        // the loop button: start the corpus loop, or stop it while it runs
        String loopLabel = loop != null ? "■  Stop the loop" : "∞  Loop the corpus";
        int lw = pillWidth(g2, loopLabel, "L");
        loopButton = new Rectangle(explainLink.x - 14 - lw, 8, lw, 26);
        pill(g2, loopButton, loopLabel, "L", hoverLoop || loop != null);
        int titleEnd = loopButton.x - 12;
        replayButton = null;
        if (finished && loop == null)
        {
            String again = "↻  Analyse again";
            int rw = pillWidth(g2, again, "R");
            replayButton = new Rectangle(loopButton.x - 10 - rw, 8, rw, 26);
            pill(g2, replayButton, again, "R", hoverReplay);
            titleEnd = replayButton.x - 12;
        }
        int tx = backButton.x + backButton.width + 14;
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        g2.setColor(INK_PRIMARY);
        g2.drawString(ellipsize(g2, (loop != null ? "Corpus loop · " : "Predict category · ") + programName
                + (author == null ? "" : "  by " + author), titleEnd - tx), tx, 27);
        g2.setFont(small);
        String sub;
        if (loop != null)
        {
            // the round's score so far, counting this program once its verdict is shown
            int done = loop.doneBefore + (verdict > 0 ? 1 : 0);
            int right = loop.rightBefore + (verdict > 0 && isRight() ? 1 : 0);
            long left = holdTimer.isRunning() ? Math.max(0, (HOLD_MS - holdElapsed() + 999) / 1000) : -1;
            sub = String.format("Program %d of %d · round %d, shuffled · right so far: %s"
                    + " · each judged without its own listing · Space or → next, L stops%s",
                    loop.position, loop.total, loop.round,
                    done == 0 ? "none yet" : String.format("%d of %d (%.0f%%)", right, done, 100.0 * right / done),
                    left < 0 ? "" : holdPausedMs >= 0 ? " · paused" : " · next in " + left + " s");
            // the score in bold, so it can be read from across the room
            String lead = String.format("Program %d of %d", loop.position, loop.total);
            g2.setFont(small.deriveFont(Font.BOLD));
            g2.setColor(INK_PRIMARY);
            g2.drawString(lead, margin, 50);
            int lx0 = margin + g2.getFontMetrics().stringWidth(lead);
            g2.setFont(small);
            g2.setColor(INK_SECONDARY);
            g2.drawString(ellipsize(g2, sub.substring(lead.length()), w - margin - lx0), lx0, 50);
        }
        else
        {
            g2.setColor(INK_SECONDARY);
            sub = String.format("Nearest shrunken centroids [1, 2] · %d spoke positions · %d training programs%s"
                    + " · Δ = %s, cross-validated: %.0f%% correct, %.0f%% in the top three%s",
                    n, result.trainingPrograms, result.heldOutListing != null ? " (own listing held out)" : "",
                    CategoryProfiler.fmt(result.delta), 100.0 * result.cvCorrect / result.cvPrograms,
                    100.0 * result.cvCorrectTop3 / result.cvPrograms,
                    normalised && norm != null ? " · normalised: dashed ring = mean, one ring = one spread (s_j + s_0)" : "");
            g2.drawString(ellipsize(g2, sub, w - 2 * margin), margin, 50);
        }
        int top = 60;

        // --- layout: big chart left, the verdict and the next best fits right, the probability
        // of each category along the bottom (in as many columns as fit, so it needs little height)
        int K = result.categories.size();
        int standCols = w >= 900 ? 3 : w >= 600 ? 2 : 1;
        int standRows = (int) Math.ceil(K / (double) standCols);
        int bottomH = 20 + standRows * 18;
        int upperH = h - top - bottomH - 12;
        int bigSide = Math.max(180, Math.min(upperH, (int) (w * 0.5)));
        Rectangle bigBox = new Rectangle(margin, top, bigSide, upperH);
        int rightX = bigBox.x + bigSide + 18;
        Rectangle right = new Rectangle(rightX, top, Math.max(200, w - rightX - margin), upperH);
        Rectangle bottom = new Rectangle(margin, top + upperH + 12, w - 2 * margin, bottomH);

        // --- the big chart
        int legendH = 38;
        bigR = Math.max(40, Math.min(bigBox.width, bigBox.height - legendH) / 2.0 - 22);
        bigCx = bigBox.x + bigBox.width / 2.0;
        bigCy = bigBox.y + 18 + bigR;
        radarGrid(g2, bigCx, bigCy, bigR, n, verdict > 0 ? -1 : cur, progress);
        if (normalised && norm != null && bigR >= 80)
        {
            g2.setFont(small);
            g2.setColor(INK_MUTED);
            for (double z : RadarChart.Normalisation.rings())
                g2.drawString(RadarChart.Normalisation.ringLabel(z), (float) (bigCx + 4),
                        (float) (bigCy - bigR * RadarChart.Normalisation.ringRadius(z) - 3));
        }

        // candidate fits behind the program: every category, as visible as it is likely; at the
        // verdict the predicted one takes over and the rest fade away. After a swap the shown
        // best fit takes the predicted one's place, morphing from the category shown before.
        int bestK = result.ranking[0];
        int shownK = result.ranking[shownRank];
        double sw = switchProgress();
        for (int pass = 0; pass < 2; pass++)
        {
            for (int k = 0; k < result.categories.size(); k++)
            {
                if ((k == shownK) != (pass == 1)) continue;         // the shown one on top
                double a = 0.08 + 0.8 * Math.pow(running[k], 0.8);
                if (t <= 0) a = 0;
                if (k == shownK) a = a + (1 - a) * verdict;
                else a *= (1 - verdict);
                if (a < 0.02) continue;
                float width = k == shownK ? (float) (1.4 + 1.2 * verdict) : 1.4f;
                if (k == shownK && sw < 1)
                {
                    int fromK = result.ranking[previousRank];
                    double[] morph = new double[n];
                    for (int j = 0; j < n; j++)
                        morph[j] = result.centroid[fromK][j] + (result.centroid[k][j] - result.centroid[fromK][j]) * sw;
                    shape(g2, bigCx, bigCy, bigR, morph, styleOf(result.categories.get(fromK)), a * (1 - sw), width, true);
                    shape(g2, bigCx, bigCy, bigR, morph, styleOf(result.categories.get(k)), a * sw, width, true);
                }
                else
                {
                    shape(g2, bigCx, bigCy, bigR, result.centroid[k], styleOf(result.categories.get(k)), a, width, true);
                }
            }
        }

        // the program: its points grow and shrink as they are analysed
        double[] shown = new double[n];
        for (int j = 0; j < n; j++)
            shown[j] = verdict > 0 ? result.position[j] : Double.isNaN(result.position[j]) ? Double.NaN : pointPosition(j, t);
        shape(g2, bigCx, bigCy, bigR, shown, PROGRAM_STYLE, 1.0, 2f, true);
        if (2 * Math.PI * bigR / n >= 9)
        {
            for (int j = 0; j < n; j++)
            {
                Point2D q = point(bigCx, bigCy, j, n, bigR * radial(j, shown[j]));
                double size = verdict > 0 ? RadarChartPanel.MARKER_SIZE : pointSize(j, t);
                RadarChartPanel.drawMarker(g2, PROGRAM_STYLE, q.getX(), q.getY(), size, Double.isNaN(result.position[j]));
            }
        }
        if (cur >= 0)
        {
            Point2D q = point(bigCx, bigCy, cur, n, bigR * radial(cur, shown[cur]));
            g2.setColor(ACCENT);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new Ellipse2D.Double(q.getX() - 11, q.getY() - 11, 22, 22));
        }
        spokeLabels(g2, bigCx, bigCy, bigR, n, small, verdict > 0 ? -1 : cur);

        // legend under the big chart: the program, then the possible fits (or the verdict)
        int ly = (int) Math.min(bigCy + bigR + 30, bigBox.y + bigBox.height - 18);
        g2.setFont(body);
        swatch(g2, PROGRAM_STYLE, bigBox.x, ly - 4, 1f);
        g2.setColor(INK_PRIMARY);
        g2.drawString(ellipsize(g2, programName, bigBox.width - 40), bigBox.x + 38, ly);
        int[] order = CategoryPredictor.ranking(negate(running));
        int lx = bigBox.x;
        int ly2 = ly + 18;
        if (verdict <= 0)
        {
            g2.setFont(small.deriveFont(Font.BOLD));
            g2.setColor(INK_MUTED);
            String label = t <= 0 ? "" : "Possible fits:";
            g2.drawString(label, lx, ly2);
            lx += g2.getFontMetrics().stringWidth(label) + 8;
            g2.setFont(small);
            for (int i = 0; i < Math.min(3, order.length) && t > 0; i++)
            {
                String cat = result.categories.get(order[i]);
                String text = cat + " " + PredictionPanel.pct(running[order[i]]);
                if (lx + 30 + g2.getFontMetrics().stringWidth(text) > bigBox.x + bigBox.width) break;
                swatch(g2, styleOf(cat), lx, ly2 - 4, 0.9f);
                g2.setColor(INK_SECONDARY);
                g2.drawString(text, lx + 30, ly2);
                lx += 30 + g2.getFontMetrics().stringWidth(text) + 12;
            }
        }
        else if (shownRank == 0)
        {
            String best = result.best();
            swatch(g2, styleOf(best), lx, ly2 - 4, (float) verdict);
            g2.setFont(body);
            g2.setColor(INK_PRIMARY);
            g2.drawString(ellipsize(g2, best + " — centroid of its " + result.categoryCounts[bestK]
                    + " programs, the closest fit", bigBox.width - 40), lx + 38, ly2);
        }
        else
        {
            String cat = result.rank(shownRank);
            swatch(g2, styleOf(cat), lx, ly2 - 4, (float) Math.max(0.3, sw));
            g2.setFont(body.deriveFont(Font.BOLD));
            g2.setColor(INK_PRIMARY);
            String head = place(shownRank) + " best fit · " + cat + " " + pct(result.probabilityOf(shownRank));
            int maxW = bigBox.width - 40;
            g2.drawString(ellipsize(g2, head, maxW), lx + 38, ly2);
            int hw = Math.min(maxW, g2.getFontMetrics().stringWidth(head));
            g2.setFont(body);
            g2.setColor(INK_SECONDARY);
            g2.drawString(ellipsize(g2, " — centroid of its " + result.categoryCounts[shownK] + " programs",
                    maxW - hw), lx + 38 + hw, ly2);
        }

        // --- right column: progress, then the verdict; the next best fits below it
        // the verdict card keeps the height its text needs; the runners-up share what is left
        int cardH = right.height >= 118 + 110 ? 118 : Math.max(100, right.height - 110);
        Rectangle card = new Rectangle(right.x, right.y, right.width, Math.min(cardH, right.height));
        verdictCard(g2, card, t, cur, progress, verdict, small);
        Rectangle fits = new Rectangle(right.x, card.y + card.height + 12, right.width,
                right.y + right.height - card.y - card.height - 12);
        runnersUp(g2, fits, t, small, sw);

        // --- along the bottom: the probability of each category (live while analysing)
        standings(g2, bottom, running, verdict > 0, Math.min(n, (int) Math.floor(progress)), small, standCols,
                verdict > 0 ? shownK : -1);
    }

    private static double[] negate(double[] p)
    {
        double[] out = new double[p.length];
        for (int i = 0; i < p.length; i++) out[i] = -p[i];
        return out;
    }

    private RadarChart.Style styleOf(String category)
    {
        RadarChart.Style s = RadarChart.categoryStyle(category);
        return s != null ? s : RadarChart.Style.YELLOW;
    }

    /** The category whose centroid is closest to the program on spoke j. */
    private String closestOn(int j)
    {
        double x = result.position[j];
        if (Double.isNaN(x)) return "n/a for this program";
        int best = 0;
        for (int k = 1; k < result.categories.size(); k++)
            if (Math.abs(result.centroid[k][j] - x) < Math.abs(result.centroid[best][j] - x)) best = k;
        return result.categories.get(best);
    }

    // ---- radar pieces ----------------------------------------------------------------

    private static double angle(int i, int n) { return -Math.PI / 2 + 2 * Math.PI * i / n; }

    private static Point2D point(double cx, double cy, int i, int n, double r)
    {
        double a = angle(i, n);
        return new Point2D.Double(cx + r * Math.cos(a), cy + r * Math.sin(a));
    }

    /** Rings and spokes; spokes already analysed are tinted, the one being analysed is darker. */
    private void radarGrid(Graphics2D g2, double cx, double cy, double r, int n, int current, double progress)
    {
        // percentile view: quarter rings; normalised view: one ring per spread, the mean dashed
        boolean byZ = normalised && norm != null;
        double[] rings = byZ ? RadarChart.Normalisation.rings() : new double[] {0.25, 0.5, 0.75};
        for (int ring = 0; ring <= rings.length; ring++)
        {
            boolean rim = ring == rings.length;
            boolean mean = byZ && !rim && rings[ring] == 0;
            double f = rim ? 1 : byZ ? RadarChart.Normalisation.ringRadius(rings[ring]) : rings[ring];
            g2.setColor(rim || mean ? BASELINE : GRIDLINE);
            g2.setStroke(mean ? new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[] {5f, 4f}, 0f)
                              : new BasicStroke(1f));
            Path2D p = new Path2D.Double();
            for (int i = 0; i < n; i++)
            {
                Point2D q = point(cx, cy, i, n, r * f);
                if (i == 0) p.moveTo(q.getX(), q.getY()); else p.lineTo(q.getX(), q.getY());
            }
            p.closePath();
            g2.draw(p);
        }
        for (int i = 0; i < n; i++)
        {
            Point2D q = point(cx, cy, i, n, r);
            boolean done = current >= 0 && i < progress;
            g2.setColor(i == current ? ACCENT : done ? ANALYSED : GRIDLINE);
            g2.setStroke(new BasicStroke(i == current ? 2f : 1f));
            g2.draw(new Line2D.Double(cx, cy, q.getX(), q.getY()));
        }
    }

    private void shape(Graphics2D g2, double cx, double cy, double r, double[] values, RadarChart.Style style,
                       double alpha, float width, boolean fill)
    {
        int n = values.length;
        Path2D p = new Path2D.Double();
        for (int i = 0; i < n; i++)
        {
            Point2D q = point(cx, cy, i, n, r * radial(i, values[i]));
            if (i == 0) p.moveTo(q.getX(), q.getY()); else p.lineTo(q.getX(), q.getY());
        }
        p.closePath();
        Color c = style.color;
        alpha = Math.max(0, Math.min(1, alpha));
        if (fill)
        {
            g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (32 * alpha)));
            g2.fill(p);
        }
        g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (255 * alpha)));
        g2.setStroke(RadarChartPanel.strokeFor(style, width));
        g2.draw(p);
    }

    private void spokeLabels(Graphics2D g2, double cx, double cy, double r, int n, Font small, int current)
    {
        g2.setFont(small);
        FontMetrics fm = g2.getFontMetrics();
        boolean every = 2 * Math.PI * r / n >= 13;
        for (int i = 0; i < n; i++)
        {
            if (!every && i % 5 != 0 && i != current) continue;
            Point2D q = point(cx, cy, i, n, r + 9);
            String s = String.valueOf(i + 1);
            double a = angle(i, n);
            g2.setFont(i == current ? small.deriveFont(Font.BOLD) : small);
            g2.setColor(i == current ? ACCENT : INK_MUTED);
            double x = q.getX() + Math.cos(a) * 4 - g2.getFontMetrics().stringWidth(s) / 2.0;
            double y = q.getY() + Math.sin(a) * 4 + fm.getAscent() / 2.0 - 1;
            g2.drawString(s, (float) x, (float) y);
        }
    }

    // ---- right column -------------------------------------------------------------------

    /** While analysing: progress and the data point being analysed. Then the verdict. */
    private void verdictCard(Graphics2D g2, Rectangle r, long t, int cur, double progress, double verdict, Font small)
    {
        g2.setColor(CARD);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g2.setColor(verdict > 0 ? alpha(ACCENT, (float) verdict) : GRIDLINE);
        g2.setStroke(new BasicStroke(verdict > 0 ? 2f : 1f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        int x = r.x + 14, w = r.width - 28;
        int n = result.dataPoints.length;
        if (verdict <= 0)
        {
            g2.setFont(small.deriveFont(Font.BOLD));
            g2.setColor(INK_MUTED);
            g2.drawString(t < ANALYSE_MS ? "ANALYSING THE PROGRAM'S DATA POINTS" : "WEIGHING THE FITS", x, r.y + 20);
            int barY = r.y + 30;
            g2.setColor(GRIDLINE);
            g2.fillRoundRect(x, barY, w, 7, 4, 4);
            g2.setColor(ACCENT);
            g2.fillRoundRect(x, barY, (int) Math.max(4, w * progress / n), 7, 4, 4);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g2.setColor(INK_PRIMARY);
            int shown = Math.min(n, (int) Math.ceil(progress));
            g2.drawString("Spoke " + Math.max(1, shown) + " of " + n, x, r.y + 60);
            if (cur >= 0)
            {
                AnalysisDataPoints.DataPoint dp = AnalysisDataPoints.ALL.get(result.dataPoints[cur]);
                g2.setFont(small);
                g2.setColor(INK_SECONDARY);
                g2.drawString(ellipsize(g2, dp.getName() + "  [" + dp.getGroup() + "]", w), x, r.y + 78);
                g2.drawString(ellipsize(g2, "Nearest category centroid on this spoke: " + closestOn(cur), w), x, r.y + 94);
            }
            return;
        }
        // the verdict
        float a = (float) verdict;
        g2.setFont(small.deriveFont(Font.BOLD));
        g2.setColor(alpha(INK_MUTED, a));
        g2.drawString("PREDICTED CATEGORY", x, r.y + 20);
        String best = result.best();
        int size = (int) Math.round(18 + 8 * a);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        g2.setColor(alpha(INK_PRIMARY, a));
        g2.drawString(ellipsize(g2, best, w - 90), x, r.y + 52);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        String p = pct(result.probabilityOf(0));
        g2.drawString(p, r.x + r.width - 14 - g2.getFontMetrics().stringWidth(p), r.y + 50);
        swatch(g2, styleOf(best), x, r.y + 66, a);
        g2.setFont(small);
        g2.setColor(alpha(INK_SECONDARY, a));
        String note = "Closest centroid after all " + n + " spokes"
                + (result.heldOutListing != null ? "; judged without its own listing" : "");
        g2.drawString(ellipsize(g2, note, w - 36), x + 36, r.y + 70);
        if (loop != null)
        {
            // right or wrong against the program's own folder: a mark beside the label, and the folder
            boolean ok = isRight();
            g2.setFont(small.deriveFont(Font.BOLD));
            String mark = ok ? "✓ RIGHT" : "✗ WRONG";
            g2.setColor(alpha(ok ? RIGHT : WRONG, a));
            int labelW = g2.getFontMetrics().stringWidth("PREDICTED CATEGORY");
            g2.drawString(mark, x + labelW + 12, r.y + 20);
            if (r.height >= 100)
            {
                int k = result.categories.indexOf(loop.trueCategory);
                int place = -1;
                for (int i = 0; i < result.ranking.length; i++) if (result.ranking[i] == k) place = i;
                String folder = ok ? "Its folder is " + loop.trueCategory + " too"
                        : "Its folder is " + loop.trueCategory
                          + (place < 0 ? "" : " (" + place(place) + " best fit, " + pct(result.probabilityOf(place)) + ")");
                g2.setFont(small.deriveFont(Font.BOLD));
                g2.setColor(alpha(ok ? RIGHT : WRONG, a));
                g2.drawString(ellipsize(g2, folder, w), x, r.y + 92);
            }
            if (holdTimer.isRunning())
            {
                // the countdown to the next program along the foot of the card
                // (in a short card it runs right along the bottom, under the folder line)
                double f = Math.min(1, holdElapsed() / (double) HOLD_MS);
                int barY = r.y + r.height - (r.height >= 112 ? 9 : 5), barH = r.height >= 112 ? 4 : 3;
                g2.setColor(GRIDLINE);
                g2.fillRoundRect(x, barY, w, barH, 3, 3);
                g2.setColor(ACCENT);
                g2.fillRoundRect(x, barY, (int) Math.max(3, w * f), barH, 3, 3);
            }
        }
        else if (result.ranking.length > 1 && r.height >= 100)
        {
            String next = "Next: " + result.rank(1) + " " + pct(result.probabilityOf(1))
                    + (result.ranking.length > 2 ? " · " + result.rank(2) + " " + pct(result.probabilityOf(2)) : "");
            g2.drawString(ellipsize(g2, next, w), x, r.y + 92);
        }
    }

    private static Color alpha(Color c, float a)
    {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (255 * Math.max(0, Math.min(1, a))));
    }

    /**
     * The probability of every category as bars, down then across in the given number of columns.
     * The category on the big chart (`shownK`, -1 for none) gets a tinted row.
     */
    private void standings(Graphics2D g2, Rectangle box, double[] p, boolean decided, int spokes, Font small, int cols,
                           int shownK)
    {
        if (box.height < 30) return;
        int K = result.categories.size();
        int leader = 0;
        for (int k = 1; k < K; k++) if (p[k] > p[leader]) leader = k;
        g2.setFont(small.deriveFont(Font.BOLD));
        g2.setColor(INK_MUTED);
        g2.drawString(decided ? "PROBABILITY OF EACH CATEGORY" : "LIVE STANDINGS · after " + spokes + " of "
                + result.dataPoints.length + " spokes", box.x, box.y + 10);
        int rows = (int) Math.ceil(K / (double) cols);
        int rowH = Math.max(11, Math.min(18, (box.height - 16) / rows));
        int gap = 28, colW = (box.width - (cols - 1) * gap) / cols;
        int labelW = 100, valueW = 46, barW = Math.max(30, colW - labelW - valueW - 6);
        for (int k = 0; k < K; k++)
        {
            int x = box.x + (k / rows) * (colW + gap);
            int y = box.y + 16 + (k % rows) * rowH;
            if (y + rowH > box.y + box.height + 2) break;
            String cat = result.categories.get(k);
            if (k == shownK)
            {
                g2.setColor(HIGHLIGHT_ROW);
                g2.fillRoundRect(x - 6, y + 1, colW + 12, rowH - 1, 8, 8);
            }
            boolean lead = k == leader && spokes > 0;
            g2.setFont(lead ? small.deriveFont(Font.BOLD) : small);
            g2.setColor(lead ? INK_PRIMARY : INK_SECONDARY);
            g2.drawString(ellipsize(g2, cat, labelW - 6), x, y + rowH - 4);
            int barX = x + labelW;
            g2.setColor(GRIDLINE);
            g2.fillRoundRect(barX, y + rowH / 2 - 3, barW, 6, 4, 4);
            g2.setColor(styleOf(cat).color);
            int bw = (int) Math.round(barW * p[k]);
            if (bw > 0) g2.fillRoundRect(barX, y + rowH / 2 - 3, Math.max(4, bw), 6, 4, 4);
            g2.setFont(small);
            g2.setColor(INK_SECONDARY);
            String v = pct(p[k]);
            g2.drawString(v, x + colW - g2.getFontMetrics().stringWidth(v), y + rowH - 4);
        }
    }

    // ---- the next best fits -------------------------------------------------------------

    /**
     * The smaller charts: the program against the best fits not on the big chart (at first the
     * 2nd, 3rd and 4th). Once shown, a card can be clicked to swap it with the big chart; the
     * card that just received the big chart's category grows into place over `sw`.
     */
    private void runnersUp(Graphics2D g2, Rectangle box, long t, Font small, double sw)
    {
        int count = slots.length;
        if (cardRects.length != count) cardRects = new Rectangle[count];
        if (count <= 0) return;
        int gap = 12, cardW = (box.width - (count - 1) * gap) / count;
        int cardH = Math.min(box.height, cardW + 40);      // roughly square plots, not tall empty cards
        for (int i = 0; i < count; i++)
        {
            int rank = slots[i];      // 1, 2, 3 at first; 0 (the prediction) after a swap
            Rectangle card = new Rectangle(box.x + i * (cardW + gap), box.y, cardW, cardH);
            double a = ease((t - RUNNER_UP_START - i * RUNNER_UP_GAP) / 400.0);
            cardRects[i] = a > 0 ? card : null;
            boolean hover = i == hoverCard && a > 0;
            boolean predicted = rank == 0;
            g2.setColor(hover ? HIGHLIGHT_ROW : CARD);
            g2.fillRoundRect(card.x, card.y, card.width, card.height, 10, 10);
            g2.setColor(hover ? ACCENT : predicted ? alpha(ACCENT, 0.55f) : GRIDLINE);
            g2.setStroke(new BasicStroke(hover || predicted ? 1.6f : 1f));
            g2.drawRoundRect(card.x, card.y, card.width, card.height, 10, 10);
            String place = place(rank);
            g2.setFont(small.deriveFont(Font.BOLD));
            if (a <= 0)
            {
                g2.setColor(INK_MUTED);
                g2.drawString(place + " best fit", card.x + 10, card.y + 16);
                g2.setFont(small);
                g2.setColor(BASELINE);
                String wait = "shown after the verdict";
                g2.drawString(wait, card.x + (card.width - g2.getFontMetrics().stringWidth(wait)) / 2, card.y + card.height / 2 + 4);
                continue;
            }
            double c = i == switchedSlot ? a * sw : a;       // the swapped-out category grows into its card
            String cat = result.rank(rank);
            g2.setColor(alpha(predicted ? ACCENT : INK_MUTED, (float) a));
            g2.drawString(place, card.x + 10, card.y + 16);
            int pw = g2.getFontMetrics().stringWidth(place);
            String p = pct(result.probabilityOf(rank));
            g2.setFont(small);
            int probW = g2.getFontMetrics().stringWidth(p);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            g2.setColor(alpha(INK_PRIMARY, (float) c));
            g2.drawString(ellipsize(g2, cat, card.width - pw - probW - 30), card.x + 15 + pw, card.y + 16);
            g2.setFont(small);
            g2.setColor(alpha(INK_SECONDARY, (float) c));
            g2.drawString(p, card.x + card.width - g2.getFontMetrics().stringWidth(p) - 10, card.y + 16);
            double r = Math.max(20, Math.min(card.width - 20, card.height - 34) / 2.0 - 6);
            double cx = card.x + card.width / 2.0, cy = card.y + 24 + (card.height - 24) / 2.0;
            double grow = 0.6 + 0.4 * c;      // the small chart grows into place
            int n = result.dataPoints.length;
            radarGrid(g2, cx, cy, r * grow, n, -1, n);
            shape(g2, cx, cy, r * grow, result.centroid[result.ranking[rank]], styleOf(cat), c, 1.8f, true);
            shape(g2, cx, cy, r * grow, result.position, PROGRAM_STYLE, 0.55 * c, 1.2f, false);
            if (predicted)
            {
                g2.setFont(small.deriveFont(Font.BOLD, 9f));
                String tag = "PREDICTED";
                int tw = g2.getFontMetrics().stringWidth(tag);
                g2.setColor(alpha(ACCENT, (float) c));
                g2.drawString(tag, card.x + card.width - tw - 10, card.y + card.height - 8);
            }
        }

        // how to switch, under the cards when there is room and they are all shown
        if (t >= TOTAL_MS && box.height >= cardH + 22)
        {
            g2.setFont(small);
            g2.setColor(INK_MUTED);
            String hint = shownRank == 0
                    ? "Click a chart to swap it onto the big chart (or press 2–" + (count + 1) + ")"
                    : "Showing the " + place(shownRank) + " best fit · click 1st (or press 1) to go back to the prediction";
            g2.drawString(ellipsize(g2, hint, box.width), box.x, box.y + cardH + 17);
        }
    }

    // ---- small helpers ------------------------------------------------------------------

    private void swatch(Graphics2D g2, RadarChart.Style st, int x, int y, float alpha)
    {
        g2.setColor(alpha(st.color, alpha));
        g2.setStroke(RadarChartPanel.strokeFor(st));
        g2.draw(new Line2D.Double(x, y, x + 26, y));
    }

    private static final Font PILL_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 12);
    private static final Font PILL_KEY_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 11);

    /** Width of a button with its label and, after it in grey, its key. */
    private static int pillWidth(Graphics2D g2, String label, String key)
    {
        int w = g2.getFontMetrics(PILL_FONT).stringWidth(label) + 24;
        return key == null ? w : w + 8 + g2.getFontMetrics(PILL_KEY_FONT).stringWidth(key);
    }

    private void pill(Graphics2D g2, Rectangle r, String label, String key, boolean hover)
    {
        g2.setColor(hover ? new Color(0xe9e7f6) : CARD);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g2.setColor(hover ? ACCENT : BASELINE);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g2.setFont(PILL_FONT);
        g2.setColor(INK_PRIMARY);
        g2.drawString(label, r.x + 12, r.y + 17);
        if (key != null)
        {
            int lw = g2.getFontMetrics().stringWidth(label);
            g2.setFont(PILL_KEY_FONT);
            g2.setColor(Shortcuts.KEY_INK);
            g2.drawString(key, r.x + 12 + lw + 8, r.y + 17);
        }
    }

    static String pct(double p)
    {
        return p >= 0.9995 ? ">99.9%" : p < 0.0005 ? "<0.1%" : String.format("%.1f%%", 100 * p);
    }

    private static String ellipsize(Graphics2D g2, String s, int maxWidth)
    {
        FontMetrics fm = g2.getFontMetrics();
        if (maxWidth <= 0) return "";
        if (fm.stringWidth(s) <= maxWidth) return s;
        int end = s.length();
        while (end > 0 && fm.stringWidth(s.substring(0, end) + "…") > maxWidth) end--;
        return s.substring(0, end) + "…";
    }

    // ---- hover: what one spoke contributed ------------------------------------------------

    @Override
    public String getToolTipText(MouseEvent e)
    {
        if (result == null) return null;
        if (loopButton != null && loopButton.contains(e.getPoint()))
            return loop != null ? "Stop the corpus loop and stay on this program (L)"
                                : "<html>Predict every labelled corpus program in turn, in a new shuffled order each round,"
                                  + " without end;<br>each one is judged without its own listing and marked right or wrong"
                                  + " against its folder (L)</html>";
        int card = cardAt(e.getPoint());
        if (card >= 0)
        {
            int rank = slots[card];
            String cat = escape(result.rank(rank));
            return rank == 0
                    ? "<html>Back to the prediction: <b>" + cat + "</b> on the big chart (key 1)</html>"
                    : "<html>Swap <b>" + cat + "</b> (" + place(rank) + " best fit, " + pct(result.probabilityOf(rank))
                      + ") onto the big chart (key " + (rank + 1) + ")</html>";
        }
        if (elapsed() < VERDICT_START) return null;
        double dx = e.getX() - bigCx, dy = e.getY() - bigCy;
        double dist = Math.hypot(dx, dy);
        if (dist > bigR + 20 || dist < 6) return null;
        int n = result.dataPoints.length;
        double a = Math.atan2(dy, dx) + Math.PI / 2;
        if (a < 0) a += 2 * Math.PI;
        int j = (int) Math.round(a / (2 * Math.PI / n)) % n;
        AnalysisDataPoints.DataPoint dp = AnalysisDataPoints.ALL.get(result.dataPoints[j]);
        StringBuilder sb = new StringBuilder("<html><b>").append(j + 1).append(". ").append(escape(dp.getName()))
                .append("</b> <span style='color:#52514e'>[").append(dp.getGroup()).append("]</span><br>");
        double x = result.position[j];
        sb.append(escape(programName)).append(": ").append(Double.isNaN(x) ? "n/a" : String.format("%.0f%% of scale", 100 * x)).append("<br>");
        for (int i = 0; i < Math.min(4, result.ranking.length); i++)
        {
            int k = result.ranking[i];
            sb.append(escape(result.categories.get(k))).append(" centroid ").append(String.format("%.0f%%", 100 * result.centroid[k][j]))
              .append(" · adds ").append(String.format("%.2f", result.contribution[k][j])).append(" to its distance<br>");
        }
        return sb.append("</html>").toString();
    }

    private static String escape(String s)
    {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // =====================================================================================
    // How it works
    // =====================================================================================

    /** The algorithm, this prediction's numbers and the references, as HTML for a dialog. */
    public static String explanationHtml(CategoryPredictor.Result r, String programName)
    {
        StringBuilder sb = new StringBuilder("<html><body style='font-family:sans-serif;font-size:11px;width:640px'>");
        sb.append("<h2 style='margin:0'>How the category prediction works</h2>");
        sb.append("<p>The prediction uses the <b>nearest shrunken centroid</b> classifier [1, 2] (see also [3], ch. 18) ")
          .append("on the same 60 numbers the radar chart draws: the program's position on each spoke. Classifying programs ")
          .append("from features of their code follows earlier work on software categorisation [8, 9, 10].</p><ol>");
        sb.append("<li><b>Spoke positions.</b> Each data point is winsorised at the corpus's 5th and 95th percentiles [7] and ")
          .append("rescaled to 0 (centre) .. 1 (rim). A data point that is n/a for the program is left out.</li>");
        sb.append("<li><b>Centroids.</b> For every category: its average position on each spoke. Each spoke's spread is the ")
          .append("pooled within-category standard deviation s<sub>j</sub>, plus s<sub>0</sub>, the median of the s<sub>j</sub>.</li>");
        sb.append("<li><b>Shrinkage.</b> Each category's difference from the overall average is turned into a t-statistic ")
          .append("and moved towards zero by Δ; spokes that no longer separate any category drop out [1].</li>");
        sb.append("<li><b>Choosing Δ.</b> Every Δ on a grid is tried with leave-one-listing-out cross-validation ")
          .append("[5, 6] (all files of a magazine listing are held out together); the most accurate wins.</li>");
        sb.append("<li><b>Distance.</b> The program's standardised squared distance to each category's shrunken centroid is ")
          .append("summed spoke by spoke. This is what the animation adds up as it analyses each point; the candidate ")
          .append("shapes behind the program are drawn as strongly as the running probabilities say. Categories ")
          .append("have equal prior probability.</li>");
        sb.append("<li><b>Probability.</b> p<sub>k</sub> = exp(−δ<sub>k</sub>/2) / Σ exp(−δ<sub>l</sub>/2); ")
          .append("the predicted category is the one closest to the program.</li></ol>");
        if (r != null)
        {
            sb.append("<p><b>This prediction (").append(escape(programName)).append(").</b> Trained on ").append(r.trainingPrograms)
              .append(" labelled corpus programs").append(r.heldOutListing != null ? ", with the program's own listing held out" : "")
              .append("; Δ = ").append(CategoryProfiler.fmt(r.delta)).append(", ").append(r.activeDataPoints)
              .append(" of ").append(r.dataPoints.length).append(" data points active. Best fits: ");
            for (int i = 0; i < Math.min(4, r.ranking.length); i++)
                sb.append(i == 0 ? "" : ", ").append(escape(r.rank(i))).append(" ").append(pct(r.probabilityOf(i)));
            sb.append(".</p>");
            sb.append("<p><b>How reliable it is.</b> With leave-one-listing-out cross-validation the predicted category is the ")
              .append("program's own folder for ").append(r.cvCorrect).append(" of ").append(r.cvPrograms).append(" corpus programs (")
              .append(Math.round(100.0 * r.cvCorrect / r.cvPrograms)).append("%), and among the three best fits for ")
              .append(r.cvCorrectTop3).append(" (").append(Math.round(100.0 * r.cvCorrectTop3 / r.cvPrograms))
              .append("%). For comparison, always answering the largest category would be right ")
              .append(Math.round(100.0 * r.largestCategory / r.cvPrograms)).append("% of the time, and guessing ")
              .append(Math.round(100.0 / r.categories.size())).append("%.</p>");
        }
        sb.append("<h3 style='margin-bottom:2px'>References</h3><ol style='margin-top:2px'>");
        for (CategoryPredictor.Reference ref : CategoryPredictor.REFERENCES)
        {
            sb.append("<li>").append(escape(ref.citation));
            if (ref.doi != null) sb.append(" https://doi.org/").append(ref.doi);
            sb.append(" <span style='color:#52514e'>— ").append(escape(ref.usedFor)).append("</span></li>");
        }
        return sb.append("</ol></body></html>").toString();
    }
}
