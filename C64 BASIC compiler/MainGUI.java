import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;

public class MainGUI extends JFrame
{
    private JTextPane sourceEditor;
    private JTable tokenTable;
    private JTextArea errorArea;
    private JTextArea xmlArea;
    private JTextPane analysisArea;
    private JTextArea profilerArea;
    private JLabel statusLabel;
    private JButton determineTypeButton;
    private JTabbedPane tabs;

    // Radar chart: the main display, above the tabs
    private JPanel radarTab;
    private JPanel sourceTab;
    private RadarChartPanel radarPanel;
    private JTable radarTable;
    // Predict category: the prediction screen takes the radar chart's place while it plays
    private PredictionPanel predictionPanel;
    private JPanel radarCards;
    private final CardLayout radarCardLayout = new CardLayout();
    private JButton predictButton;
    private JSplitPane mainSplit, radarSplit;
    private boolean predictionShowing;
    private int dividerBeforePrediction = -1, sideDividerBeforePrediction = -1;
    private String predictionProgramName = "";
    // the corpus loop: every labelled corpus program predicted in turn, in a new shuffled order each round
    private boolean looping;
    private List<CategoryProfiler.Program> loopOrder = new ArrayList<>();
    private int loopIndex = -1, loopRound, loopRight, loopDone, loopRun;
    private boolean loopPending;                  // the next program's prediction is being worked out
    private String loopLastRound;                 // "58 of 134 right (43%)" once a round is complete
    private final java.util.Random loopRandom = new java.util.Random();
    private JCheckBox radarProgramBox, radarCorpusBox, radarFolderBox, radarPredictedBox, radarSharedBox, radarNormalisedBox;
    private JLabel radarFolderLabel;
    private Path radarFolder;
    private JButton radarGenerateButton;

    private JLabel radarCategoriesLabel;
    private final List<String> radarCategories = new ArrayList<>();
    private final List<Path> radarFiles = new ArrayList<>();   // program files to compare
    private JLabel radarFilesLabel;
    private JLabel radarAuthorsLabel;
    private final List<String> radarAuthors = new ArrayList<>();      // authors to chart
    private JRadioButton radarOverlayButton, radarSideBySideButton;
    /** Every button and tick box that has a keyboard shortcut, by name (see installMenusAndKeys). */
    private final java.util.Map<String, AbstractButton> keyButtons = new java.util.LinkedHashMap<>();

    // Analysis tab: last report, so the category block can be added when it is ready
    private String lastReportText;
    private List<String> lastAuthors;
    private String categoryBlock;
    private int analysisGeneration;

    private File currentFile;
    private ErrorHighlighter errorHighlighter;

    // Active analysis preferences
    private final AnalysisConfig analysisConfig = new AnalysisConfig();

    public MainGUI() {
        initializeUI();
    }

    private void initializeUI() {
        setTitle("Commodore 64 BASIC Lexical Analyzer");
        // as large as the screen allows, up to 1440 x 920, and never smaller than the controls need
        Rectangle screen = usableScreen();
        setSize(Math.max(Math.min(820, screen.width), Math.min(1440, screen.width - 40)),
                Math.max(Math.min(600, screen.height), Math.min(920, screen.height - 40)));
        setMinimumSize(new Dimension(Math.min(820, screen.width), Math.min(600, screen.height)));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        //----------------------------------
        // Toolbar
        //----------------------------------
        JToolBar toolBar = new JToolBar();
        // with the keys written on them the buttons are wider, so the toolbar wraps rather than cutting them off
        toolBar.setLayout(new WrapLayout(FlowLayout.LEFT, 2, 2));

        JButton openButton = new JButton("Open");
        JButton saveButton = new JButton("Save");
        JButton analyzeButton = new JButton("Analyze");
        determineTypeButton = new JButton("Determine Program Type");
        JButton radarButton = new JButton("Radar Chart");
        JButton settingsButton = new JButton("Options");
        JButton exportButton = new JButton("Export XML");
        JButton clearButton = new JButton("Clear");

        toolBar.add(openButton);
        toolBar.add(saveButton);
        toolBar.addSeparator();
        toolBar.add(analyzeButton);
        if (Features.PROFILER) toolBar.add(determineTypeButton);
        toolBar.add(radarButton);
        toolBar.add(settingsButton);
        toolBar.add(exportButton);
        toolBar.addSeparator();
        toolBar.add(clearButton);

        add(toolBar, BorderLayout.NORTH);
        keyButtons.put("open", openButton);
        keyButtons.put("save", saveButton);
        keyButtons.put("analyze", analyzeButton);
        keyButtons.put("determineType", determineTypeButton);
        keyButtons.put("radar", radarButton);
        keyButtons.put("settings", settingsButton);
        keyButtons.put("export", exportButton);
        keyButtons.put("clear", clearButton);

        //----------------------------------
        // Source Editor
        //----------------------------------
        sourceEditor = new JTextPane();
        sourceEditor.setFont(new Font("Monospaced", Font.PLAIN, 14));
        sourceEditor.setEditable(true);

        JScrollPane sourcePane = new JScrollPane(sourceEditor);
        TextLineNumber lineNumbers = new TextLineNumber(sourceEditor);
        sourcePane.setRowHeaderView(lineNumbers);
        sourceTab = new JPanel(new BorderLayout());
        sourceTab.add(sourcePane, BorderLayout.CENTER);

        //----------------------------------
        // Tabs (below the radar chart): the source code first, then the analysis results
        //----------------------------------
        tabs = new JTabbedPane();
        tabs.add("Source Code", sourceTab);

        tokenTable = new JTable();
        tabs.add("Tokens", new JScrollPane(tokenTable));

        errorArea = new JTextArea();
        errorArea.setEditable(false);
        errorArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        errorArea.setLineWrap(true);
        errorArea.setWrapStyleWord(true);
        errorArea.setMargin(new Insets(10, 10, 10, 10));
        tabs.add("Errors", new JScrollPane(errorArea));

        xmlArea = new JTextArea();
        xmlArea.setEditable(false);
        xmlArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        xmlArea.setMargin(new Insets(10, 10, 10, 10));
        tabs.add("XML", new JScrollPane(xmlArea));

        analysisArea = new JTextPane();
        analysisArea.setEditable(false);
        analysisArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        analysisArea.setMargin(new Insets(10, 10, 10, 10));
        tabs.add("Analysis", new JScrollPane(analysisArea));

        profilerArea = new JTextArea();
        profilerArea.setEditable(false);
        profilerArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        profilerArea.setLineWrap(true);
        profilerArea.setWrapStyleWord(true);
        profilerArea.setMargin(new Insets(10, 10, 10, 10));
        profilerArea.setText("No profiling performed yet.");
        if (Features.PROFILER) tabs.add("Profiler Results", new JScrollPane(profilerArea));

        //----------------------------------
        // Main display: the radar chart, with the code and results in the tabs below it
        //----------------------------------
        radarTab = buildRadarTab();
        radarTab.setBorder(BorderFactory.createTitledBorder("Radar Chart"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, radarTab, tabs);
        splitPane.setResizeWeight(0.68);
        mainSplit = splitPane;
        add(splitPane, BorderLayout.CENTER);

        //----------------------------------
        // Status Bar
        //----------------------------------
        statusLabel = new JLabel("Ready");
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setBorder(BorderFactory.createEtchedBorder());
        statusPanel.add(statusLabel, BorderLayout.WEST);

        add(statusPanel, BorderLayout.SOUTH);

        //----------------------------------
        // Event Listeners
        //----------------------------------
        openButton.addActionListener(e -> {
            // every BASIC program in the project folder, with the folder it is in (ProgramPicker)
            List<Path> picked = ProgramPicker.choose(this, "Open a BASIC program", ProgramPicker.projectFolder(), false,
                    currentFile != null ? currentFile.toPath() : null);
            if (picked.isEmpty()) return;
            File chosen = picked.get(0).toFile();
            if (FileManager.openPath(this, sourceEditor, chosen)) {
                currentFile = chosen;
                tabs.setSelectedComponent(sourceTab);    // show the program that was opened
                statusLabel.setText("Opened: " + currentFile.getName());
            }
        });

        saveButton.addActionListener(e -> {
            FileManager.saveFile(this, sourceEditor, currentFile);
            statusLabel.setText("File Saved");
        });

        radarButton.addActionListener(e -> generateRadarChart());   // the chart is always on show
        settingsButton.addActionListener(e -> showAnalysisOptionsDialog());

        exportButton.addActionListener(e -> {
            if (xmlArea.getText().isEmpty()) {
                JOptionPane.showMessageDialog(this, "Nothing to export yet - run Analyze first.");
                return;
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("output.xml"));
            if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                try (BufferedWriter writer = new BufferedWriter(new FileWriter(chooser.getSelectedFile()))) {
                    writer.write(xmlArea.getText());
                    statusLabel.setText("XML exported: " + chooser.getSelectedFile().getName());
                } catch (IOException ex) {
                    JOptionPane.showMessageDialog(this, "Unable to export XML.");
                }
            }
        });

        clearButton.addActionListener(e -> {
            sourceEditor.setText("");
            errorArea.setText("");
            xmlArea.setText("");
            analysisGeneration++;           // drop any category scoring still running
            lastReportText = null;
            lastAuthors = null;
            categoryBlock = null;
            analysisArea.setText("");
            profilerArea.setText("No profiling performed yet.");
            radarPanel.setMessage("No radar chart yet. Pick the series above and press Generate.");
            radarTable.setModel(new DefaultTableModel());
            currentFile = null;
            statusLabel.setText("Ready");
        });

        determineTypeButton.addActionListener(e -> determineCurrentProgramType());

        analyzeButton.addActionListener(e -> {
            statusLabel.setText("Analyzing...");
            analyzeButton.setEnabled(false);

            // Capture editor state on the EDT before starting background analysis.
            final String sourceText = sourceEditor.getText();
            final String fileName = currentFile != null ? currentFile.getName() : "editor_program.bas";

            SwingWorker<AnalysisData, Void> worker = new SwingWorker<>() {
                @Override
                protected AnalysisData doInBackground() throws Exception {
                    AnalyzerRunner.saveEditorToFile(sourceText);
                    AnalyzerRunner.runLexer();
                    String xml = AnalyzerRunner.readXML();
                    List<LexicalError> errors = AnalyzerRunner.getLexicalErrors();
                    String style = AnalyzerRunner.runStyleAnalysis(analysisConfig);
                    // Explicit in-program credit only (REM/PRINT header "by NAME" etc.) --
                    // the banner only appears when the author is actually named in the source.
                    List<String> authors;
                    try {
                        authors = AuthorDetector.identifyAuthors(fileName, sourceText);
                    } catch (Exception ex) {
                        authors = java.util.Collections.emptyList();
                    }
                    return new AnalysisData(xml, errors, style, authors);
                }

                @Override
                protected void done() {
                    try {
                        AnalysisData data = get();
                        xmlArea.setText(data.xml);
                        TokenTableLoader.load(tokenTable);

                        if (data.errors.isEmpty()) {
                            errorArea.setText("No lexical errors found.");
                        } else {
                            StringBuilder sb = new StringBuilder();
                            for (LexicalError err : data.errors) {
                                sb.append("Line ").append(err.getLine())
                                  .append(", Col ").append(err.getColumn())
                                  .append(": ").append(err.getMessage())
                                  .append("\n");
                            }
                            errorArea.setText(sb.toString());
                        }

                        setAnalysisReport(data.style, data.authors);
                        scoreCategoriesForAnalysis(fileName, sourceText);
                        statusLabel.setText(data.errors.isEmpty()
                                ? "Analysis Complete"
                                : "Analysis Complete - " + data.errors.size() + " lexical error(s)");

                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(MainGUI.this,
                                ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage());
                        ex.printStackTrace();
                        statusLabel.setText("Analysis Failed");
                    } finally {
                        analyzeButton.setEnabled(true);
                    }
                }
            };
            worker.execute();
        });

        installMenusAndKeys();
        statusLabel.setText("Ready \u00b7 " + Shortcuts.text(Shortcuts.key(KeyEvent.VK_F1, 0)) + " or "
                + Shortcuts.text(Shortcuts.key(KeyEvent.VK_SLASH, Shortcuts.MENU)) + " lists the keyboard shortcuts");
        setVisible(true);
        // Start with the chart/tabs split the resize weight describes (68% radar chart).
        // Without this, the first layout sizes it from the components' preferred heights.
        SwingUtilities.invokeLater(() -> splitPane.setDividerLocation(0.68));
    }

    /**
     * Renders the style-analysis report in the Analysis tab, with a bold, coloured
     * "AUTHOR" banner prepended when an explicit credit was found in the program source --
     * that single fact is more consequential than any individual metric below it, so it
     * gets a visually distinct treatment rather than blending into the monospaced report.
     */
    private void setAnalysisReport(String reportText, List<String> authors) {
        lastReportText = reportText;
        lastAuthors = authors;
        categoryBlock = null;
        renderAnalysisReport();
    }

    private void renderAnalysisReport() {
        String reportText = lastReportText;
        List<String> authors = lastAuthors;
        javax.swing.text.StyledDocument doc = analysisArea.getStyledDocument();
        try {
            doc.remove(0, doc.getLength());

            javax.swing.text.Style bannerStyle = analysisArea.addStyle("authorBanner", null);
            javax.swing.text.StyleConstants.setFontFamily(bannerStyle, "Monospaced");
            javax.swing.text.StyleConstants.setFontSize(bannerStyle, 16);
            javax.swing.text.StyleConstants.setBold(bannerStyle, true);
            javax.swing.text.StyleConstants.setForeground(bannerStyle, new Color(0, 100, 0));

            javax.swing.text.Style bodyStyle = analysisArea.addStyle("body", null);
            javax.swing.text.StyleConstants.setFontFamily(bodyStyle, "Monospaced");
            javax.swing.text.StyleConstants.setFontSize(bodyStyle, 14);
            javax.swing.text.StyleConstants.setBold(bodyStyle, false);
            javax.swing.text.StyleConstants.setForeground(bodyStyle, Color.BLACK);

            if (authors != null && !authors.isEmpty()) {
                String label = authors.size() == 1 ? "AUTHOR" : "AUTHORS";
                String line = "\u2605 " + label + ": " + String.join(", ", authors) + " \u2605";
                int width = Math.max(line.length(), 44);
                String border = "=".repeat(width);

                doc.insertString(doc.getLength(), border + "\n", bannerStyle);
                doc.insertString(doc.getLength(), line + "\n", bannerStyle);
                doc.insertString(doc.getLength(), border + "\n\n", bannerStyle);
            }

            if (categoryBlock != null) {
                javax.swing.text.Style headingStyle = analysisArea.addStyle("categoryHeading", null);
                javax.swing.text.StyleConstants.setFontFamily(headingStyle, "Monospaced");
                javax.swing.text.StyleConstants.setFontSize(headingStyle, 14);
                javax.swing.text.StyleConstants.setBold(headingStyle, true);
                javax.swing.text.StyleConstants.setForeground(headingStyle, Color.BLACK);
                int nl = categoryBlock.indexOf('\n');
                doc.insertString(doc.getLength(), nl < 0 ? categoryBlock : categoryBlock.substring(0, nl + 1), headingStyle);
                if (nl >= 0) doc.insertString(doc.getLength(), categoryBlock.substring(nl + 1), bodyStyle);
                doc.insertString(doc.getLength(), "\n", bodyStyle);
            }

            doc.insertString(doc.getLength(), reportText == null ? "" : reportText, bodyStyle);
            analysisArea.setCaretPosition(0);
        } catch (javax.swing.text.BadLocationException ex) {
            analysisArea.setText(reportText);
        }
    }

    /**
     * Scores the analyzed program against every category profile in the background and adds
     * the ranking to the top of the Analysis tab when it is ready (the first run also
     * analyzes the corpus, later runs reuse it).
     */
    private void scoreCategoriesForAnalysis(String fileName, String sourceText) {
        final int generation = ++analysisGeneration;
        if (!Features.PROFILER) return;   // the profiler is parked for now (Features)
        if (sourceText == null || sourceText.trim().isEmpty()) return;
        categoryBlock = "CATEGORY PROFILES\n  Scoring this program against the corpus categories...\n";
        renderAnalysisReport();

        SwingWorker<CategoryProfiler.CategoryClassificationResult, Void> worker = new SwingWorker<>() {
            @Override
            protected CategoryProfiler.CategoryClassificationResult doInBackground() throws Exception {
                return CategoryProfiler.classifyProgram(fileName, sourceText);
            }

            @Override
            protected void done() {
                if (generation != analysisGeneration) return;   // a newer analysis replaced this report
                try {
                    CategoryProfiler.CategoryClassificationResult r = get();
                    categoryBlock = r.determined
                            ? "CATEGORY PROFILES \u2014 " + r.headline() + "\n"
                              + r.rankingTable()
                              + "  Fit: 0 = like the other categories, 1 = like the category's own programs; "
                              + String.format("%.2f", CategoryProfiler.MATCH_FIT) + " or more is a match.\n"
                              + "  Evidence per category: Determine Program Type (Profiler Results tab).\n"
                            : "CATEGORY PROFILES\n  " + r.headline() + "\n";
                } catch (Exception ex) {
                    categoryBlock = "CATEGORY PROFILES\n  The category profiles could not be applied: "
                            + (ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage()) + "\n";
                }
                renderAnalysisReport();
            }
        };
        worker.execute();
    }

    private void determineCurrentProgramType() {
        if (!Features.PROFILER) return;   // the profiler is parked for now (Features)
        final String sourceText = sourceEditor.getText();
        if (sourceText == null || sourceText.trim().isEmpty()) {
            profilerArea.setText("Program type could not be determined because there is no BASIC source to profile.");
            statusLabel.setText("Profiler: No source");
            return;
        }

        final String fileName = currentFile != null ? currentFile.getName() : "editor_program.bas";
        profilerArea.setText("Determining program type...\n\nComparing the program against every category profile of the BASIC Programs corpus.");
        statusLabel.setText("Determining program type...");
        determineTypeButton.setEnabled(false);

        // One ranking over every category; the predicted type is the best-fitting one.
        SwingWorker<CategoryProfiler.CategoryClassificationResult, Void> worker =
                new SwingWorker<>() {
                    @Override
                    protected CategoryProfiler.CategoryClassificationResult doInBackground() throws Exception {
                        return CategoryProfiler.classifyProgram(fileName, sourceText);
                    }

                    @Override
                    protected void done() {
                        try {
                            CategoryProfiler.CategoryClassificationResult result = get();
                            profilerArea.setText("PROGRAM TYPE\n" + result.getDisplayMessage());
                            profilerArea.setCaretPosition(0);
                            CategoryProfiler.CategoryScore best = result.best();
                            statusLabel.setText(result.determined && best != null
                                    ? String.format("Profiler: predicted type %s (fit %.2f%s)", best.category, best.fit,
                                                    best.matches() ? "" : ", no category matches")
                                    : "Profiler: Type not determined");
                        } catch (Exception ex) {
                            profilerArea.setText("Program type could not be determined from the available corpus.");
                            statusLabel.setText("Profiler: Failed");
                            ex.printStackTrace();
                        } finally {
                            determineTypeButton.setEnabled(true);
                        }
                    }
                };
        worker.execute();
    }

    private void showAnalysisOptionsDialog() {
        JDialog dialog = new JDialog(this, "Select Analysis Options", true);
        dialog.setLayout(new BorderLayout());

        JPanel panel = new JPanel(new GridLayout(0, 1, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JCheckBox chkIntervals = new JCheckBox("Line Number Intervals", analysisConfig.lineIntervals);
        JCheckBox chkCommands = new JCheckBox("Command Classification", analysisConfig.commandClassification);
        JCheckBox chkControlFlow = new JCheckBox("Loop/Branch/Jump Structural Metrics (parsed)", analysisConfig.controlFlowMetrics);
        JCheckBox chkOperators = new JCheckBox("Mathematical Arithmetic Operators", analysisConfig.arithmeticOperators);
        JCheckBox chkConstants = new JCheckBox("Numeric Data Constants", analysisConfig.numericConstants);
        JCheckBox chkErrorsComments = new JCheckBox("Errors and Comments", analysisConfig.errorsAndComments);
        JCheckBox chkLayout = new JCheckBox("Layout and Spacing", analysisConfig.layoutAndSpacing);
        JCheckBox chkVariables = new JCheckBox("Variable Metrics", analysisConfig.variableMetrics);
        JCheckBox chkStrings = new JCheckBox("String Literal Metrics", analysisConfig.stringLiterals);
        JCheckBox chkPetscii = new JCheckBox("PETSCII Graphics Detection", analysisConfig.petsciiGraphics);
        JCheckBox chkDocs = new JCheckBox("Documentation / REM Counters", analysisConfig.documentation);
        JCheckBox chkIoDevice = new JCheckBox("I/O Device Tracking", analysisConfig.ioDeviceTracking);
        JCheckBox chkCodeDensity = new JCheckBox("Code Density (':' usage)", analysisConfig.codeDensity);
        JCheckBox chkDataPayload = new JCheckBox("Data Payload Volume", analysisConfig.dataPayloadVolume);
        JCheckBox chkSubroutine = new JCheckBox("Subroutine Mapping", analysisConfig.subroutineMapping);
        JCheckBox chkMemory = new JCheckBox("Memory Manipulation", analysisConfig.memoryManipulation);

        JCheckBox chkInterrupt = new JCheckBox("Interrupt Vector Hijacking", analysisConfig.interruptHijacking);
        JCheckBox chkPointer = new JCheckBox("Zero-Page Pointer Relocation", analysisConfig.pointerRelocation);
        JCheckBox chkVic = new JCheckBox("VIC-II Display RAM Allocation", analysisConfig.vicDisplayMapping);
        JCheckBox chkHex = new JCheckBox("Hexadecimal String Parsing", analysisConfig.hexDataParsing);
        JCheckBox chkBcd = new JCheckBox("BCD Conversion Functions", analysisConfig.bcdConversion);
        JCheckBox chkWipe = new JCheckBox("Self-Destruct Host Memory Wipe", analysisConfig.selfDestructWipe);
        JCheckBox chkInversion = new JCheckBox("Perspective Inversion Tokenizer", analysisConfig.naturalLanguageInversion);
        JCheckBox chkSentinel = new JCheckBox("Sentinel Pre-Scan Dynamic Arrays", analysisConfig.sentinelArrayScanning);
        JCheckBox chkTeletype = new JCheckBox("Sound-Synchronized Teletype", analysisConfig.soundTeletypeText);
        JCheckBox chkOffsets = new JCheckBox("Matrix Perimeter Animation Offsets", analysisConfig.matrixPerimeterOffsets);
        JCheckBox chkRestoreRun = new JCheckBox("RESTORE:RUN Harness Chaining", analysisConfig.restoreRunChaining);
        JCheckBox chkSid = new JCheckBox("Hardware SID Envelope Synthesis", analysisConfig.sidSynthesis);
        JCheckBox chkCia = new JCheckBox("CIA Clock Synchronization", analysisConfig.ciaClockSync);
        JCheckBox chkChecksum = new JCheckBox("Checksum Data Stream Loading", analysisConfig.checksumDataLoading);
        JCheckBox chkLineBreak = new JCheckBox("Responsive Line Break Buffer", analysisConfig.lineBreakBuffer);
        JCheckBox chkUserport = new JCheckBox("Userport Hardware Interfacing", analysisConfig.userportInterfacing);

        panel.add(chkIntervals);
        panel.add(chkCommands);
        panel.add(chkControlFlow);
        panel.add(chkOperators);
        panel.add(chkConstants);
        panel.add(chkErrorsComments);
        panel.add(chkLayout);
        panel.add(chkVariables);
        panel.add(chkStrings);
        panel.add(chkPetscii);
        panel.add(chkDocs);
        panel.add(chkIoDevice);
        panel.add(chkCodeDensity);
        panel.add(chkDataPayload);
        panel.add(chkSubroutine);
        panel.add(chkMemory);
        panel.add(chkInterrupt);
        panel.add(chkPointer);
        panel.add(chkVic);
        panel.add(chkHex);
        panel.add(chkBcd);
        panel.add(chkWipe);
        panel.add(chkInversion);
        panel.add(chkSentinel);
        panel.add(chkTeletype);
        panel.add(chkOffsets);
        panel.add(chkRestoreRun);
        panel.add(chkSid);
        panel.add(chkCia);
        panel.add(chkChecksum);
        panel.add(chkLineBreak);
        panel.add(chkUserport);

        JScrollPane scrollPane = new JScrollPane(panel);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setPreferredSize(new Dimension(450, 520));

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton selectAllBtn = new JButton("Select all");
        JButton clearAllBtn = new JButton("Clear all");
        JButton saveBtn = new JButton("Apply");
        JButton cancelBtn = new JButton("Cancel");

        selectAllBtn.addActionListener(e -> setAllCheckBoxes(panel, true));
        clearAllBtn.addActionListener(e -> setAllCheckBoxes(panel, false));

        saveBtn.addActionListener(e -> {
            analysisConfig.lineIntervals = chkIntervals.isSelected();
            analysisConfig.commandClassification = chkCommands.isSelected();
            analysisConfig.controlFlowMetrics = chkControlFlow.isSelected();
            analysisConfig.arithmeticOperators = chkOperators.isSelected();
            analysisConfig.numericConstants = chkConstants.isSelected();
            analysisConfig.errorsAndComments = chkErrorsComments.isSelected();
            analysisConfig.layoutAndSpacing = chkLayout.isSelected();
            analysisConfig.variableMetrics = chkVariables.isSelected();
            analysisConfig.stringLiterals = chkStrings.isSelected();
            analysisConfig.petsciiGraphics = chkPetscii.isSelected();
            analysisConfig.documentation = chkDocs.isSelected();
            analysisConfig.ioDeviceTracking = chkIoDevice.isSelected();
            analysisConfig.codeDensity = chkCodeDensity.isSelected();
            analysisConfig.dataPayloadVolume = chkDataPayload.isSelected();
            analysisConfig.subroutineMapping = chkSubroutine.isSelected();
            analysisConfig.memoryManipulation = chkMemory.isSelected();

            analysisConfig.interruptHijacking = chkInterrupt.isSelected();
            analysisConfig.pointerRelocation = chkPointer.isSelected();
            analysisConfig.vicDisplayMapping = chkVic.isSelected();
            analysisConfig.hexDataParsing = chkHex.isSelected();
            analysisConfig.bcdConversion = chkBcd.isSelected();
            analysisConfig.selfDestructWipe = chkWipe.isSelected();
            analysisConfig.naturalLanguageInversion = chkInversion.isSelected();
            analysisConfig.sentinelArrayScanning = chkSentinel.isSelected();
            analysisConfig.soundTeletypeText = chkTeletype.isSelected();
            analysisConfig.matrixPerimeterOffsets = chkOffsets.isSelected();
            analysisConfig.restoreRunChaining = chkRestoreRun.isSelected();
            analysisConfig.sidSynthesis = chkSid.isSelected();
            analysisConfig.ciaClockSync = chkCia.isSelected();
            analysisConfig.checksumDataLoading = chkChecksum.isSelected();
            analysisConfig.lineBreakBuffer = chkLineBreak.isSelected();
            analysisConfig.userportInterfacing = chkUserport.isSelected();

            dialog.dispose();
            refreshRadarView(); // the radar chart's spokes follow the analysis settings
        });

        cancelBtn.addActionListener(e -> dialog.dispose());

        btnPanel.add(selectAllBtn);
        btnPanel.add(clearAllBtn);
        btnPanel.add(saveBtn);
        btnPanel.add(cancelBtn);
        dialog.add(scrollPane, BorderLayout.CENTER);
        dialog.add(southWithHint(btnPanel, LIST_KEYS), BorderLayout.SOUTH);
        List<JComponent> checks = new ArrayList<>();
        for (Component c : panel.getComponents()) if (c instanceof JCheckBox) checks.add((JComponent) c);
        listDialogKeys(dialog, saveBtn, cancelBtn, selectAllBtn, clearAllBtn, null, null, checks);
        dialog.pack();
        fitToScreen(dialog);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }


    // =====================================================================================
    // Keyboard: menus with shortcuts for every button, and keys for the dialogs
    // =====================================================================================

    /** Key hints at the foot of the tick-box dialogs. */
    // the keys that have no button of their own (the buttons show theirs beside their text)
    private static final String LIST_KEYS = "Tab moves  ·  ↑ ↓ go through the list  ·  Space ticks";
    private static final String FILTER_LIST_KEYS = "Type to filter  ·  ↓ into the list  ·  Space ticks  ·  "
            + Shortcuts.text(Shortcuts.key(KeyEvent.VK_F, Shortcuts.MENU)) + " back to the filter";

    private static JPanel southWithHint(JPanel buttons, String hint) {
        JPanel south = new JPanel(new BorderLayout());
        south.add(buttons, BorderLayout.NORTH);
        south.add(Shortcuts.hint(hint), BorderLayout.SOUTH);
        return south;
    }

    /**
     * Keys for a dialog with a list of tick boxes: Enter = OK, Esc = Cancel, the arrow keys
     * go through the list, Cmd/Ctrl+Shift+A ticks all, Cmd/Ctrl+Shift+L clears, Cmd/Ctrl+B
     * adds, Cmd/Ctrl+F returns to the filter (and Down leaves the filter for the list).
     */
    private static void listDialogKeys(JDialog d, JButton ok, JButton cancel, JButton all, JButton none, JButton add,
                                       JTextField filter, List<? extends JComponent> items) {
        JRootPane root = d.getRootPane();
        Shortcuts.dialog(d, ok, cancel);
        if (all != null) Shortcuts.button(root, all, Shortcuts.key(KeyEvent.VK_A, Shortcuts.MENU | Shortcuts.SHIFT));
        if (none != null) Shortcuts.button(root, none, Shortcuts.key(KeyEvent.VK_L, Shortcuts.MENU | Shortcuts.SHIFT));
        if (add != null) Shortcuts.button(root, add, Shortcuts.key(KeyEvent.VK_B, Shortcuts.MENU));
        Shortcuts.arrowList(items);
        if (filter != null) {
            Shortcuts.bind(root, Shortcuts.key(KeyEvent.VK_F, Shortcuts.MENU), "focus filter", () -> {
                filter.requestFocusInWindow();
                filter.selectAll();
            });
            filter.getInputMap().put(Shortcuts.key(KeyEvent.VK_DOWN, 0), "intoList");
            filter.getActionMap().put("intoList", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) {
                    for (JComponent c : items) if (c.isShowing()) { c.requestFocusInWindow(); return; }
                }
            });
        }
        d.addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) {
                if (filter != null) filter.requestFocusInWindow();
                else for (JComponent c : items) if (c.isShowing()) { c.requestFocusInWindow(); return; }
            }
        });
    }

    /** Clicks the named button or tick box, as its shortcut does (a beep when it cannot be used now). */
    private void press(String name) {
        AbstractButton b = keyButtons.get(name);
        if (b == null || !b.isVisible()) return;
        if (!b.isEnabled()) { Toolkit.getDefaultToolkit().beep(); return; }
        b.doClick();
    }

    /** A menu item with a shortcut that clicks the first named button; every named button shows the key in its tooltip. */
    private JMenuItem keyItem(JMenu menu, String label, KeyStroke ks, String... names) {
        JMenuItem item = new JMenuItem(label);
        item.setAccelerator(ks);
        item.addActionListener(e -> press(names[0]));
        for (String n : names) {
            AbstractButton b = keyButtons.get(n);
            if (b == null) continue;
            Shortcuts.tip(b, ks);
            Shortcuts.show(b, ks);          // the key written beside the control's text
        }
        menu.add(item);
        return item;
    }

    private static JMenuItem runItem(JMenu menu, String label, KeyStroke ks, Runnable action) {
        JMenuItem item = new JMenuItem(label);
        if (ks != null) item.setAccelerator(ks);
        item.addActionListener(e -> action.run());
        menu.add(item);
        return item;
    }

    /**
     * The menu bar: every button of the window is in a menu with its shortcut, so the whole
     * program can be worked from the keyboard (and the menus show the keys). Cmd on a Mac,
     * Ctrl elsewhere.
     */
    private void installMenusAndKeys() {
        final int m = Shortcuts.MENU, ms = Shortcuts.MENU | Shortcuts.SHIFT;
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File"), analyze = new JMenu("Analyze"), chart = new JMenu("Chart"),
              view = new JMenu("View"), help = new JMenu("Help");
        file.setMnemonic(KeyEvent.VK_F);
        analyze.setMnemonic(KeyEvent.VK_A);
        chart.setMnemonic(KeyEvent.VK_C);
        view.setMnemonic(KeyEvent.VK_V);
        help.setMnemonic(KeyEvent.VK_H);

        keyItem(file, "Open program…", Shortcuts.key(KeyEvent.VK_O, m), "open");
        keyItem(file, "Save", Shortcuts.key(KeyEvent.VK_S, m), "save");
        keyItem(file, "Export XML…", Shortcuts.key(KeyEvent.VK_E, m), "export");
        keyItem(file, "Clear editor", Shortcuts.key(KeyEvent.VK_BACK_SPACE, ms), "clear");
        file.addSeparator();
        runItem(file, "Exit", Shortcuts.key(KeyEvent.VK_Q, m), () -> System.exit(0));

        keyItem(analyze, "Run analyzer", Shortcuts.key(KeyEvent.VK_R, m), "analyze");
        if (Features.PROFILER) keyItem(analyze, "Determine program type", Shortcuts.key(KeyEvent.VK_Y, ms), "determineType");
        keyItem(analyze, "Generate radar chart", Shortcuts.key(KeyEvent.VK_G, m), "radar", "generate");
        keyItem(analyze, "Predict category", Shortcuts.key(KeyEvent.VK_P, m), "predict");
        runItem(analyze, "Loop predictions through the corpus (start/stop)", Shortcuts.key(KeyEvent.VK_L, m), this::toggleLoop);
        analyze.addSeparator();
        keyItem(analyze, "Analysis settings (data points)…", Shortcuts.key(KeyEvent.VK_COMMA, m), "settings", "dataPoints");

        keyItem(chart, "Series: current program (on/off)", Shortcuts.key(KeyEvent.VK_C, ms), "currentProgram");
        keyItem(chart, "Series: whole corpus (on/off)", Shortcuts.key(KeyEvent.VK_W, ms), "wholeCorpus");
        keyItem(chart, "Programs to compare…", Shortcuts.key(KeyEvent.VK_P, ms), "programs");
        keyItem(chart, "Categories…", Shortcuts.key(KeyEvent.VK_T, ms), "categories");
        keyItem(chart, "Authors…", Shortcuts.key(KeyEvent.VK_A, ms), "authors");
        keyItem(chart, "Choose a folder…", Shortcuts.key(KeyEvent.VK_F, ms), "chooseFolder");
        keyItem(chart, "Series: chosen folder (on/off)", Shortcuts.key(KeyEvent.VK_D, ms), "useFolder");
        if (Features.PROFILER) keyItem(chart, "Show predicted type (on/off)", Shortcuts.key(KeyEvent.VK_Y, m), "predicted");
        chart.addSeparator();
        keyItem(chart, "Highlight shared values (on/off)", Shortcuts.key(KeyEvent.VK_H, ms), "shared");
        keyItem(chart, "Layout: overlay", Shortcuts.key(KeyEvent.VK_O, ms), "overlay");
        keyItem(chart, "Layout: side by side", Shortcuts.key(KeyEvent.VK_B, ms), "sideBySide");
        keyItem(chart, "Normalised view (on/off)", Shortcuts.key(KeyEvent.VK_N, ms), "normalised");
        chart.addSeparator();
        keyItem(chart, "Zoom in", Shortcuts.key(KeyEvent.VK_EQUALS, m), "zoomIn");
        keyItem(chart, "Zoom out", Shortcuts.key(KeyEvent.VK_MINUS, m), "zoomOut");
        keyItem(chart, "Fit (whole chart)", Shortcuts.key(KeyEvent.VK_0, m), "zoomFit");
        chart.addSeparator();
        keyItem(chart, "Save chart as PNG + CSV…", Shortcuts.key(KeyEvent.VK_S, ms), "saveChart");

        // View: the tabs under the chart, the chart itself and its value table
        for (int i = 0; i < tabs.getTabCount() && i < 7; i++) {
            final int index = i;
            runItem(view, tabs.getTitleAt(i), Shortcuts.key(KeyEvent.VK_1 + i, m), () -> showTab(index));
        }
        view.addSeparator();
        runItem(view, "Value table", Shortcuts.key(KeyEvent.VK_8, m), () -> {
            radarTable.requestFocusInWindow();
            if (radarTable.getRowCount() > 0 && radarTable.getSelectedRow() < 0) radarTable.setRowSelectionInterval(0, 0);
        });
        runItem(view, "Chart (then ← →, Enter, Esc, + − 0)", Shortcuts.key(KeyEvent.VK_9, m), () -> {
            if (predictionShowing) predictionPanel.requestFocusInWindow(); else radarPanel.requestFocusInWindow();
        });

        runItem(help, "Keyboard shortcuts…", Shortcuts.key(KeyEvent.VK_F1, 0), this::showShortcuts);

        bar.add(file);
        bar.add(analyze);
        bar.add(chart);
        bar.add(view);
        bar.add(help);
        setJMenuBar(bar);

        // second keys for the same commands
        JRootPane root = getRootPane();
        Shortcuts.bind(root, Shortcuts.key(KeyEvent.VK_SLASH, m), "shortcuts", this::showShortcuts);
        Shortcuts.bind(root, Shortcuts.key(KeyEvent.VK_EQUALS, ms), "zoomIn+", () -> press("zoomIn"));
        Shortcuts.bind(root, Shortcuts.key(KeyEvent.VK_ADD, m), "zoomInPad", () -> press("zoomIn"));
        Shortcuts.bind(root, Shortcuts.key(KeyEvent.VK_SUBTRACT, m), "zoomOutPad", () -> press("zoomOut"));
        Shortcuts.bind(root, Shortcuts.key(KeyEvent.VK_NUMPAD0, m), "zoomFitPad", () -> press("zoomFit"));
    }

    /** Shows a tab under the chart and puts the keyboard focus in it. */
    private void showTab(int index) {
        tabs.setSelectedIndex(index);
        Component c = tabs.getComponentAt(index);
        Component target = c == sourceTab ? sourceEditor
                : c instanceof JScrollPane ? ((JScrollPane) c).getViewport().getView() : c;
        if (target != null) target.requestFocusInWindow();
    }

    /** Every shortcut: the menus' keys, then the keys of the chart, the prediction screen and the dialogs. */
    private void showShortcuts() {
        StringBuilder html = new StringBuilder("<html><body style='font-family:sans-serif;font-size:11px'>");
        html.append("<p>Shortcuts use <b>").append(System.getProperty("os.name", "").toLowerCase().contains("mac") ? "⌘ (Cmd)" : "Ctrl")
            .append("</b>. Tab and Shift+Tab move between controls, Space presses the focused button or ticks the box. "
                    + "In the code editor, Tab types a tab: Ctrl+Tab leaves it.</p>");
        JMenuBar bar = getJMenuBar();
        for (int i = 0; i < bar.getMenuCount(); i++) {
            JMenu menu = bar.getMenu(i);
            html.append("<h3 style='margin:8px 0 2px 0'>").append(menu.getText()).append("</h3><table cellspacing='0' cellpadding='2'>");
            for (Component c : menu.getMenuComponents()) {
                if (!(c instanceof JMenuItem)) continue;
                JMenuItem item = (JMenuItem) c;
                html.append(row(Shortcuts.text(item.getAccelerator()), item.getText()));
            }
            html.append("</table>");
        }
        String[][] more = {
            {"On the chart (" + Shortcuts.text(Shortcuts.key(KeyEvent.VK_9, Shortcuts.MENU)) + ")", null},
            {"Enter or →", "show the first graph on its own"}, {"← →", "the previous / next graph"},
            {"Esc", "back to all graphs"}, {"+  −  0", "zoom in, zoom out, fit"}, {"Shift + arrows", "pan"},
            {"Prediction screen", null},
            {"Space or Enter", "skip to the verdict (in the loop, then the next program)"},
            {"1 2 3 4", "put that best fit on the big chart"},
            {"R", "analyse again"}, {"H", "how it works and the references"},
            {"L", "loop through the corpus: start / stop"}, {"→ or N", "next program (in the loop)"},
            {"Esc", "back to the chart (stops the loop)"},
            {"Dialogs", null},
            {"Enter / Esc", "OK / Cancel"}, {"↑ ↓, Space", "go through a list of tick boxes, tick"},
            {Shortcuts.text(Shortcuts.key(KeyEvent.VK_A, Shortcuts.MENU | Shortcuts.SHIFT)) + "  /  "
                    + Shortcuts.text(Shortcuts.key(KeyEvent.VK_L, Shortcuts.MENU | Shortcuts.SHIFT)), "tick all / clear all"},
            {Shortcuts.text(Shortcuts.key(KeyEvent.VK_F, Shortcuts.MENU)), "back to the filter box (↓ goes into the list)"},
            {Shortcuts.text(Shortcuts.key(KeyEvent.VK_B, Shortcuts.MENU)), "add programs / browse other files"},
            {"Open program", null},
            {"type", "filter by program or folder name"}, {"↑ ↓, Enter", "choose, open"},
        };
        boolean open = false;
        for (String[] r : more) {
            if (r[1] == null) {
                if (open) html.append("</table>");
                html.append("<h3 style='margin:8px 0 2px 0'>").append(r[0]).append("</h3><table cellspacing='0' cellpadding='2'>");
                open = true;
            } else html.append(row(r[0], r[1]));
        }
        if (open) html.append("</table>");
        html.append("</body></html>");
        JEditorPane pane = new JEditorPane("text/html", html.toString());
        pane.setEditable(false);
        pane.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(pane);
        Rectangle screen = usableScreen();
        scroll.setPreferredSize(new Dimension(Math.min(560, screen.width - 120), Math.min(640, screen.height - 160)));
        JOptionPane.showMessageDialog(this, scroll, "Keyboard shortcuts", JOptionPane.PLAIN_MESSAGE);
    }

    private static String row(String keys, String what) {
        return "<tr><td width='175' style='padding-right:14px;white-space:nowrap'><b>" + escapeHtml(keys) + "</b></td><td>"
                + escapeHtml(what) + "</td></tr>";
    }

    /** Controls that belong together, kept on one line when a row wraps. */
    private static JPanel group(JComponent... parts) {
        JPanel g = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        for (JComponent c : parts) g.add(c);
        return g;
    }

    /** The part of the screen windows can use (without the menu bar, dock or task bar). */
    private static Rectangle usableScreen() {
        try {
            return GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        } catch (HeadlessException e) {
            return new Rectangle(0, 0, 1440, 900);
        }
    }

    /** Shrinks a packed dialog that would not fit on the screen (its lists scroll instead) and keeps it on screen. */
    private static void fitToScreen(Window w) {
        Rectangle screen = usableScreen();
        int width = Math.min(w.getWidth(), screen.width - 40), height = Math.min(w.getHeight(), screen.height - 40);
        if (width != w.getWidth() || height != w.getHeight()) w.setSize(width, height);
    }

    private static void setAllCheckBoxes(Container container, boolean selected) {
        for (Component c : container.getComponents()) {
            if (c instanceof JCheckBox) ((JCheckBox) c).setSelected(selected);
        }
    }

    //----------------------------------
    // Radar chart
    //----------------------------------

    /**
     * The Radar Chart tab: pick the series (the program in the editor and/or categories of
     * programs), generate, and save the chart as PNG + CSV. The spokes are the analysis data
     * points whose groups are ticked in Analysis Settings ("Data points...").
     */
    private JPanel buildRadarTab() {
        JPanel tab = new JPanel(new BorderLayout());

        // the rows wrap onto another line when the window is too narrow (WrapLayout), so no option is ever cut off
        JPanel seriesRow = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        seriesRow.add(new JLabel("Series:"));
        radarProgramBox = new JCheckBox("Current program", true);
        radarCorpusBox = new JCheckBox("Whole corpus");
        radarFolderBox = new JCheckBox("Folder:");
        radarFolderBox.setEnabled(false);
        radarFolderLabel = new JLabel("(none chosen)");
        JButton chooseFolderButton = new JButton("Choose…");
        seriesRow.add(radarProgramBox);
        seriesRow.add(radarCorpusBox);

        // more programs to compare: corpus files or any listing on disk
        JButton programsButton = new JButton("Programs\u2026");
        programsButton.setToolTipText("Add program files (from the corpus or anywhere) to compare");
        radarFilesLabel = new JLabel("Programs: none");
        seriesRow.add(Box.createHorizontalStrut(12));
        seriesRow.add(programsButton);
        seriesRow.add(radarFilesLabel);
        programsButton.addActionListener(e -> chooseRadarPrograms());

        // every single program's predicted type is shown; this also charts the predicted category's shape
        // (only while the profiler is switched on -- it is parked for now, see Features)
        radarPredictedBox = new JCheckBox("Show predicted type", Features.PROFILER);
        radarPredictedBox.setToolTipText("Also chart the average shape of each program's predicted category "
                + "(the category whose corpus profile it fits best)");
        if (Features.PROFILER) {
            seriesRow.add(Box.createHorizontalStrut(12));
            seriesRow.add(radarPredictedBox);
        }
        radarPredictedBox.addActionListener(e -> { if (radarPanel.getChart() != null) generateRadarChart(); });

        // spokes on which every charted program (3 or more) has the same value, in red
        radarSharedBox = new JCheckBox("Highlight shared values", false);
        radarSharedBox.setToolTipText("Mark in red the spokes where every program on the chart (3 or more) has exactly "
                + "the same value: those data points do not tell the programs apart");
        seriesRow.add(Box.createHorizontalStrut(12));
        seriesRow.add(radarSharedBox);
        radarSharedBox.addActionListener(e -> radarPanel.setHighlightShared(radarSharedBox.isSelected()));

        // overlay (direct comparison, up to RadarChart.OVERLAY_LIMIT series) or side by side (one panel per graph, holding only that graph)
        radarOverlayButton = new JRadioButton("Overlay", true);
        radarSideBySideButton = new JRadioButton("Side by side");
        radarOverlayButton.setToolTipText("All series on one chart (up to " + RadarChart.OVERLAY_LIMIT
                + "); point at a legend entry to bring its shape forward");
        radarSideBySideButton.setToolTipText("One panel per graph, each showing only that program, file, category, author, "
                + "folder or the whole corpus, on the same scales");
        ButtonGroup layoutGroup = new ButtonGroup();
        layoutGroup.add(radarOverlayButton);
        layoutGroup.add(radarSideBySideButton);
        seriesRow.add(Box.createHorizontalStrut(12));
        seriesRow.add(group(new JLabel("Layout:"), radarOverlayButton, radarSideBySideButton));
        radarOverlayButton.addActionListener(e -> relayoutRadarChart());
        radarSideBySideButton.addActionListener(e -> relayoutRadarChart());

        // normalised view: every spoke standardised the way the predictor measures distance
        radarNormalisedBox = new JCheckBox("Normalised view", false);
        radarNormalisedBox.setToolTipText("<html>Draw every spoke standardised the way the predictor measures distance:<br>"
                + "(position \u2212 corpus mean) / (s<sub>j</sub> + s<sub>0</sub>). The dashed ring is the corpus mean and each ring<br>"
                + "is one within-category spread, so the same gap costs the same on every spoke. The gap<br>"
                + "between a program and a category, counted in rings, is what the predictor squares and adds up.</html>");
        seriesRow.add(Box.createHorizontalStrut(12));
        seriesRow.add(radarNormalisedBox);
        radarNormalisedBox.addActionListener(e -> {
            radarPanel.setNormalised(radarNormalisedBox.isSelected());
            predictionPanel.setNormalised(radarNormalisedBox.isSelected());
            refreshRadarView();
        });

        JPanel categoryRow = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        JButton categoriesButton = new JButton("Categories\u2026");
        categoriesButton.setToolTipText("Chart corpus category folders; two or more are drawn as one small panel each");
        radarCategoriesLabel = new JLabel("Categories: none");
        // no category is ticked at first
        updateRadarCategoriesLabel();
        categoryRow.add(new JLabel("Categories:"));
        categoryRow.add(categoriesButton);
        categoryRow.add(radarCategoriesLabel);

        // authors: the corpus programs credited to an author, averaged like a category
        JButton authorsButton = new JButton("Authors\u2026");
        authorsButton.setToolTipText("Chart the corpus programs credited to an author (detected in the listings' REM/PRINT credits)");
        radarAuthorsLabel = new JLabel("Authors: none");
        categoryRow.add(Box.createHorizontalStrut(16));
        categoryRow.add(authorsButton);
        categoryRow.add(radarAuthorsLabel);
        authorsButton.addActionListener(e -> chooseRadarAuthors());
        categoryRow.add(Box.createHorizontalStrut(16));
        categoryRow.add(group(radarFolderBox, radarFolderLabel, chooseFolderButton));

        JPanel actionRow = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 4));
        JButton dataPointsButton = new JButton("Data points…");
        radarGenerateButton = new JButton("Generate");
        JButton saveChartButton = new JButton("Save PNG + CSV…");
        JButton zoomOutButton = new JButton("\u2212");
        JButton zoomInButton = new JButton("+");
        JButton zoomFitButton = new JButton("Fit");
        JLabel zoomLabel = new JLabel("100%");
        zoomLabel.setPreferredSize(new Dimension(44, zoomLabel.getPreferredSize().height));
        zoomLabel.setHorizontalAlignment(SwingConstants.CENTER);
        zoomOutButton.setToolTipText("Zoom out (or scroll down over the chart)");
        zoomInButton.setToolTipText("Zoom in (or scroll up over the chart)");
        zoomFitButton.setToolTipText("Show the whole chart (or double-click the chart)");
        actionRow.add(dataPointsButton);
        actionRow.add(radarGenerateButton);
        actionRow.add(saveChartButton);
        predictButton = new JButton("Predict category");
        predictButton.setToolTipText("<html>Predict which corpus category this program fits (nearest shrunken centroids on all 60 "
                + "data points), shown as it is worked out.<br>On the prediction screen, L (or Analyze &gt; Loop predictions, "
                + Shortcuts.text(Shortcuts.key(KeyEvent.VK_L, Shortcuts.MENU)) + ") loops through every labelled corpus program.</html>");
        actionRow.add(predictButton);
        actionRow.add(Box.createHorizontalStrut(12));
        actionRow.add(group(new JLabel("Zoom:"), zoomOutButton, zoomLabel, zoomInButton, zoomFitButton));
        JLabel hint = new JLabel("Scroll to zoom · drag to pan · hover for values · click a panel to view it alone · "
                + Shortcuts.text(Shortcuts.key(KeyEvent.VK_F1, 0)) + " for keys");
        hint.setForeground(new Color(0x5b6475));
        actionRow.add(Box.createHorizontalStrut(8));
        actionRow.add(hint);

        keyButtons.put("currentProgram", radarProgramBox);
        keyButtons.put("wholeCorpus", radarCorpusBox);
        keyButtons.put("programs", programsButton);
        keyButtons.put("predicted", radarPredictedBox);
        keyButtons.put("shared", radarSharedBox);
        keyButtons.put("overlay", radarOverlayButton);
        keyButtons.put("sideBySide", radarSideBySideButton);
        keyButtons.put("normalised", radarNormalisedBox);
        keyButtons.put("categories", categoriesButton);
        keyButtons.put("authors", authorsButton);
        keyButtons.put("useFolder", radarFolderBox);
        keyButtons.put("chooseFolder", chooseFolderButton);
        keyButtons.put("dataPoints", dataPointsButton);
        keyButtons.put("generate", radarGenerateButton);
        keyButtons.put("saveChart", saveChartButton);
        keyButtons.put("predict", predictButton);
        keyButtons.put("zoomOut", zoomOutButton);
        keyButtons.put("zoomIn", zoomInButton);
        keyButtons.put("zoomFit", zoomFitButton);

        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        for (JPanel row : new JPanel[] {seriesRow, categoryRow, actionRow}) {
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            controls.add(row);
        }
        // after a resize, work out again how many lines each row needs at the new width
        tab.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                SwingUtilities.invokeLater(() -> { seriesRow.revalidate(); categoryRow.revalidate(); actionRow.revalidate(); });
            }
        });

        radarPanel = new RadarChartPanel();
        radarPanel.addPropertyChangeListener("zoom",
                e -> zoomLabel.setText(String.format("%.0f%%", radarPanel.getZoom() * 100)));
        // one graph on its own: the value table and the status line follow what is shown
        radarPanel.addPropertyChangeListener("focusedSeries", e -> {
            refreshRadarView();
            RadarChart.Series shown = radarPanel.getFocusedSeries();
            if (shown != null) {
                statusLabel.setText("Showing " + shown.getName() + " on its own — Back to all graphs or Esc returns, "
                        + "← → show the others");
            } else if (radarPanel.getChart() != null) {
                statusLabel.setText("Showing all graphs");
            }
        });
        radarTable = new JTable();
        radarTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        radarTable.setFillsViewportHeight(true);

        // small multiples keep their panels readable by growing taller and scrolling
        JScrollPane radarScroll = new JScrollPane(radarPanel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        radarScroll.setBorder(BorderFactory.createEmptyBorder());
        radarScroll.getVerticalScrollBar().setUnitIncrement(24);
        // the chart and, while a prediction plays, the prediction screen in its place
        predictionPanel = new PredictionPanel();
        predictionPanel.setOnBack(this::closePrediction);
        predictionPanel.setOnExplain(this::showPredictionExplanation);
        predictionPanel.setOnFinished(this::predictionFinished);
        predictionPanel.setOnLoopToggle(this::toggleLoop);
        predictionPanel.setOnNext(this::nextLoopProgram);
        radarCards = new JPanel(radarCardLayout);
        radarCards.add(radarScroll, "chart");
        // in a small window the prediction screen scrolls instead of squeezing its charts together
        JScrollPane predictionScroll = new JScrollPane(predictionPanel);
        predictionScroll.setBorder(BorderFactory.createEmptyBorder());
        predictionScroll.getVerticalScrollBar().setUnitIncrement(16);
        predictionScroll.getHorizontalScrollBar().setUnitIncrement(16);
        radarCards.add(predictionScroll, "predict");
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, radarCards, new JScrollPane(radarTable));
        radarSplit = split;
        split.setResizeWeight(0.65);

        tab.add(controls, BorderLayout.NORTH);
        tab.add(split, BorderLayout.CENTER);

        chooseFolderButton.addActionListener(e -> chooseRadarFolder());
        categoriesButton.addActionListener(e -> chooseRadarCategories());
        dataPointsButton.addActionListener(e -> showAnalysisOptionsDialog());
        radarGenerateButton.addActionListener(e -> generateRadarChart());
        saveChartButton.addActionListener(e -> saveRadarChart());
        predictButton.addActionListener(e -> predictCategory());
        zoomInButton.addActionListener(e -> radarPanel.zoomIn());
        zoomOutButton.addActionListener(e -> radarPanel.zoomOut());
        zoomFitButton.addActionListener(e -> radarPanel.resetView());
        return tab;
    }

    private void chooseRadarFolder() {
        JFileChooser chooser = new JFileChooser(CategoryProfiler.defaultCorpusDirectory().toFile());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Choose a folder of BASIC programs to chart as a category");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            radarFolder = chooser.getSelectedFile().toPath();
            radarFolderLabel.setText(radarFolder.getFileName() == null ? radarFolder.toString()
                                                                      : radarFolder.getFileName().toString());
            radarFolderBox.setEnabled(true);
            radarFolderBox.setSelected(true);
        }
    }

    /** Lets the user tick the corpus category folders to chart (Games is one of them). */
    private void chooseRadarCategories() {
        List<String> available = new ArrayList<>(CategoryProfiler.categoryFolders(CategoryProfiler.defaultCorpusDirectory()));
        if (available.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No category folders were found in "
                    + CategoryProfiler.defaultCorpusDirectory() + ".");
            return;
        }

        JDialog dialog = new JDialog(this, "Chart categories", true);
        dialog.setLayout(new BorderLayout());
        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBorder(BorderFactory.createEmptyBorder(12, 15, 8, 15));
        JLabel intro = new JLabel("<html>Tick the categories to chart. In an overlay they share one chart (all nine fit,<br>"
                + "with the current program and the whole corpus), and each category always has the<br>"
                + "same colour and line. Side by side, each one gets a panel of its own.</html>");
        intro.setAlignmentX(Component.LEFT_ALIGNMENT);
        list.add(intro);
        list.add(Box.createVerticalStrut(8));
        List<JCheckBox> boxes = new ArrayList<>();
        for (String category : available) {
            JCheckBox box = new JCheckBox(category, radarCategories.contains(category));
            box.setAlignmentX(Component.LEFT_ALIGNMENT);
            boxes.add(box);
            list.add(box);
        }

        JButton all = new JButton("Select all");
        JButton none = new JButton("Clear all");
        JButton ok = new JButton("OK");
        JButton cancel = new JButton("Cancel");
        all.addActionListener(e -> boxes.forEach(b -> b.setSelected(true)));
        none.addActionListener(e -> boxes.forEach(b -> b.setSelected(false)));
        ok.addActionListener(e -> {
            radarCategories.clear();
            for (JCheckBox b : boxes) if (b.isSelected()) radarCategories.add(b.getText());
            updateRadarCategoriesLabel();
            dialog.dispose();
        });
        cancel.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(all);
        buttons.add(none);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(cancel);
        buttons.add(ok);
        dialog.add(list, BorderLayout.CENTER);
        dialog.add(southWithHint(buttons, LIST_KEYS), BorderLayout.SOUTH);
        listDialogKeys(dialog, ok, cancel, all, none, null, null, boxes);
        dialog.pack();
        fitToScreen(dialog);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void updateRadarCategoriesLabel() {
        if (radarCategories.isEmpty()) {
            radarCategoriesLabel.setText("Categories: none");
        } else if (radarCategories.size() <= 2) {
            radarCategoriesLabel.setText("Categories: " + String.join(", ", radarCategories));
        } else {
            radarCategoriesLabel.setText("Categories: " + radarCategories.get(0) + ", " + radarCategories.get(1)
                    + " +" + (radarCategories.size() - 2));
        }
        radarCategoriesLabel.setToolTipText(radarCategories.isEmpty() ? null : String.join(", ", radarCategories));
    }

    /**
     * Lets the user tick authors to chart. The list comes from the credits AuthorDetector finds
     * in the corpus programs; each ticked author becomes one series (one panel side by side)
     * averaging the programs credited to them.
     */
    private void chooseRadarAuthors() {
        final Path corpus = CategoryProfiler.defaultCorpusDirectory();
        statusLabel.setText("Reading the author credits in the corpus...");
        new SwingWorker<java.util.Map<String, List<String>>, Void>() {
            @Override
            protected java.util.Map<String, List<String>> doInBackground() throws Exception {
                return RadarChart.corpusAuthors(corpus);
            }

            @Override
            protected void done() {
                java.util.Map<String, List<String>> authors;
                try {
                    authors = get();
                } catch (Exception ex) {
                    statusLabel.setText("Ready");
                    JOptionPane.showMessageDialog(MainGUI.this, "Could not read the corpus: "
                            + (ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage()));
                    return;
                }
                statusLabel.setText("Ready");
                if (authors.isEmpty()) {
                    JOptionPane.showMessageDialog(MainGUI.this, "No author credits were found in the programs in " + corpus + ".");
                    return;
                }
                showRadarAuthorsDialog(authors);
            }
        }.execute();
    }

    private void showRadarAuthorsDialog(java.util.Map<String, List<String>> authors) {
        JDialog dialog = new JDialog(this, "Chart authors", true);
        dialog.setLayout(new BorderLayout());

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        List<JCheckBox> boxes = new ArrayList<>();
        java.util.Map<JCheckBox, String> names = new java.util.LinkedHashMap<>();
        java.util.Map<JCheckBox, String> searchText = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, List<String>> a : authors.entrySet()) {
            List<String> titles = new ArrayList<>();
            for (String path : a.getValue()) {
                Path rel = Paths.get(path);
                String title = rel.getFileName().toString().replaceAll("\\.(txt|xt|bas)$", "");
                titles.add(rel.getParent() == null ? title : rel.getParent() + "/" + title);
            }
            int n = a.getValue().size();
            JCheckBox box = new JCheckBox("<html><b>" + escapeHtml(a.getKey()) + "</b> \u2014 " + n + " program"
                    + (n == 1 ? "" : "s") + ": " + escapeHtml(String.join(", ", titles)) + "</html>",
                    radarAuthors.contains(a.getKey()));
            box.setAlignmentX(Component.LEFT_ALIGNMENT);
            boxes.add(box);
            names.put(box, a.getKey());
            searchText.put(box, (a.getKey() + " " + String.join(" ", titles)).toLowerCase());
            list.add(box);
        }

        JTextField filter = new JTextField(18);
        JLabel selected = new JLabel();
        Runnable refresh = () -> {
            String q = filter.getText().trim().toLowerCase();
            for (JCheckBox b : boxes) b.setVisible(q.isEmpty() || searchText.get(b).contains(q));
            selected.setText(boxes.stream().filter(JCheckBox::isSelected).count() + " selected");
            list.revalidate();
            list.repaint();
        };
        boxes.forEach(b -> b.addItemListener(e -> refresh.run()));
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
        });
        refresh.run();

        long multi = authors.values().stream().filter(v -> v.size() > 1).count();
        JPanel top = new JPanel(new BorderLayout(8, 6));
        top.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        top.add(new JLabel("<html>Tick the authors to chart. Each becomes one series: the average of the corpus<br>"
                + "programs credited to them (" + authors.size() + " authors found, " + multi + " with more than one program).<br>"
                + "Side by side gives every author their own panel.</html>"), BorderLayout.NORTH);
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        filterRow.add(new JLabel("Filter:"));
        filterRow.add(filter);
        filterRow.add(selected);
        top.add(filterRow, BorderLayout.SOUTH);

        JScrollPane scroll = new JScrollPane(list);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(700, 420));

        JButton clear = new JButton("Clear all");
        JButton ok = new JButton("OK");
        JButton cancel = new JButton("Cancel");
        clear.addActionListener(e -> boxes.forEach(b -> b.setSelected(false)));
        ok.addActionListener(e -> {
            radarAuthors.clear();
            for (JCheckBox b : boxes) if (b.isSelected()) radarAuthors.add(names.get(b));
            updateRadarAuthorsLabel();
            dialog.dispose();
        });
        cancel.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(clear);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(cancel);
        buttons.add(ok);
        dialog.add(top, BorderLayout.NORTH);
        dialog.add(scroll, BorderLayout.CENTER);
        dialog.add(southWithHint(buttons, FILTER_LIST_KEYS), BorderLayout.SOUTH);
        listDialogKeys(dialog, ok, cancel, null, clear, null, filter, boxes);
        dialog.pack();
        fitToScreen(dialog);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void updateRadarAuthorsLabel() {
        if (radarAuthors.isEmpty()) {
            radarAuthorsLabel.setText("Authors: none");
        } else if (radarAuthors.size() <= 2) {
            radarAuthorsLabel.setText("Authors: " + String.join(", ", radarAuthors));
        } else {
            radarAuthorsLabel.setText("Authors: " + radarAuthors.get(0) + ", " + radarAuthors.get(1)
                    + " +" + (radarAuthors.size() - 2));
        }
        radarAuthorsLabel.setToolTipText(radarAuthors.isEmpty() ? null : String.join(", ", radarAuthors));
    }

    private RadarChart.Layout selectedRadarLayout() {
        return radarSideBySideButton.isSelected() ? RadarChart.Layout.SIDE_BY_SIDE : RadarChart.Layout.OVERLAY;
    }

    /** Shows the current chart in the newly selected layout (no re-analysis). */
    private void relayoutRadarChart() {
        RadarChart chart = radarPanel.getChart();
        if (chart == null || chart.getLayout() == selectedRadarLayout()) return;
        try {
            radarPanel.setChart(chart.withLayout(selectedRadarLayout()), analysisConfig);
            refreshRadarView();
        } catch (IllegalStateException ex) {
            radarSideBySideButton.setSelected(true);
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Too many series to overlay", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    /**
     * Lets the user tick program files to compare: every corpus file, grouped by folder and
     * filterable by name, plus any other files added from disk.
     */
    private void chooseRadarPrograms() {
        Path corpus = CategoryProfiler.defaultCorpusDirectory().toAbsolutePath().normalize();
        java.util.Map<String, List<Path>> groups = new java.util.TreeMap<>((a, b) ->
                a.equals(b) ? 0 : a.equals("(top level)") ? -1 : b.equals("(top level)") ? 1 : a.compareToIgnoreCase(b));
        if (Files.isDirectory(corpus)) {
            try (Stream<Path> stream = Files.walk(corpus)) {
                for (Path p : stream.filter(Files::isRegularFile)
                                    .filter(f -> !f.getFileName().toString().startsWith("."))
                                    .sorted().collect(Collectors.toList())) {
                    Path parent = corpus.relativize(p).getParent();
                    groups.computeIfAbsent(parent == null ? "(top level)" : parent.toString(), k -> new ArrayList<>()).add(p);
                }
            } catch (IOException ignored) {
                // no corpus listing: only files added from disk
            }
        }
        List<Path> others = new ArrayList<>();
        for (Path p : radarFiles) if (!p.startsWith(corpus)) others.add(p);

        JDialog dialog = new JDialog(this, "Programs to compare", true);
        dialog.setLayout(new BorderLayout());

        JPanel list = new JPanel();
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        List<JCheckBox> boxes = new ArrayList<>();
        java.util.Map<JCheckBox, Path> paths = new java.util.LinkedHashMap<>();
        java.util.Map<JLabel, List<JCheckBox>> headers = new java.util.LinkedHashMap<>();
        JLabel otherHeader = new JLabel("Other programs (with the folder they are in)");

        Runnable rebuild = () -> {
            list.removeAll();
            headers.clear();
            for (java.util.Map.Entry<String, List<Path>> g : groups.entrySet()) {
                JLabel header = new JLabel(g.getKey());
                header.setFont(header.getFont().deriveFont(Font.BOLD));
                header.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
                list.add(header);
                List<JCheckBox> inGroup = new ArrayList<>();
                for (Path p : g.getValue()) {
                    JCheckBox box = boxes.stream().filter(b -> p.equals(paths.get(b))).findFirst().orElse(null);
                    if (box == null) {
                        box = new JCheckBox(p.getFileName().toString(), radarFiles.contains(p));
                        boxes.add(box);
                        paths.put(box, p);
                    }
                    list.add(box);
                    inGroup.add(box);
                }
                headers.put(header, inGroup);
            }
            if (!others.isEmpty()) {
                otherHeader.setFont(otherHeader.getFont().deriveFont(Font.BOLD));
                otherHeader.setBorder(BorderFactory.createEmptyBorder(6, 0, 2, 0));
                list.add(otherHeader);
                List<JCheckBox> inGroup = new ArrayList<>();
                for (Path p : others) {
                    JCheckBox box = boxes.stream().filter(b -> p.equals(paths.get(b))).findFirst().orElse(null);
                    if (box == null) {
                        box = new JCheckBox(ProgramPicker.nameOf(p) + "   —   "
                                + ProgramPicker.folderOf(p, ProgramPicker.projectFolder()), true);
                        box.setToolTipText(p.toString());
                        boxes.add(box);
                        paths.put(box, p);
                    }
                    list.add(box);
                    inGroup.add(box);
                }
                headers.put(otherHeader, inGroup);
            }
            list.revalidate();
            list.repaint();
        };
        rebuild.run();

        JTextField filter = new JTextField(18);
        JLabel selected = new JLabel();
        Runnable refresh = () -> {
            String q = filter.getText().trim().toLowerCase();
            for (java.util.Map.Entry<JLabel, List<JCheckBox>> h : headers.entrySet()) {
                boolean any = false;
                for (JCheckBox b : h.getValue()) {
                    boolean show = q.isEmpty() || b.getText().toLowerCase().contains(q)
                            || h.getKey().getText().toLowerCase().contains(q);
                    b.setVisible(show);
                    any |= show;
                }
                h.getKey().setVisible(any);
            }
            long n = boxes.stream().filter(JCheckBox::isSelected).count();
            selected.setText(n + " selected");
            list.revalidate();
            list.repaint();
        };
        java.awt.event.ItemListener count = e -> refresh.run();
        filter.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { refresh.run(); }
        });
        java.util.Set<JCheckBox> listened = new java.util.HashSet<>(boxes);
        boxes.forEach(b -> b.addItemListener(count));
        refresh.run();

        JPanel top = new JPanel(new BorderLayout(8, 6));
        top.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        top.add(new JLabel("<html>Tick the programs to compare. Up to " + RadarChart.OVERLAY_LIMIT + " series can be "
                + "overlaid on one chart;<br>side by side gives every program its own panel.</html>"), BorderLayout.NORTH);
        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        filterRow.add(new JLabel("Filter:"));
        filterRow.add(filter);
        filterRow.add(selected);
        top.add(filterRow, BorderLayout.SOUTH);

        JScrollPane scroll = new JScrollPane(list);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setPreferredSize(new Dimension(460, 420));

        JButton addFiles = new JButton("Add programs\u2026");
        addFiles.setToolTipText("Add programs from the other program folders (New BASIC Programs, \u2026) or anywhere on disk");
        JButton clear = new JButton("Clear all");
        JButton ok = new JButton("OK");
        JButton cancel = new JButton("Cancel");
        addFiles.addActionListener(e -> {
            List<Path> picked = ProgramPicker.choose(dialog, "Add programs to compare", ProgramPicker.projectFolder(), true, null);
            if (picked.isEmpty()) return;
            for (Path chosenPath : picked) {
                Path p = chosenPath.toAbsolutePath().normalize();
                JCheckBox existing = boxes.stream().filter(b -> p.equals(paths.get(b))).findFirst().orElse(null);
                if (existing != null) { existing.setSelected(true); continue; }
                if (!p.startsWith(corpus) && !others.contains(p)) others.add(p);
            }
            rebuild.run();                                   // new files arrive ticked
            for (JCheckBox b : boxes) if (listened.add(b)) b.addItemListener(count);
            Shortcuts.arrowList(boxes);
            refresh.run();
        });
        clear.addActionListener(e -> boxes.forEach(b -> b.setSelected(false)));
        ok.addActionListener(e -> {
            radarFiles.clear();
            for (JCheckBox b : boxes) if (b.isSelected()) radarFiles.add(paths.get(b));
            updateRadarFilesLabel();
            dialog.dispose();
        });
        cancel.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(addFiles);
        buttons.add(clear);
        buttons.add(Box.createHorizontalStrut(12));
        buttons.add(cancel);
        buttons.add(ok);
        dialog.add(top, BorderLayout.NORTH);
        dialog.add(scroll, BorderLayout.CENTER);
        dialog.add(southWithHint(buttons, FILTER_LIST_KEYS), BorderLayout.SOUTH);
        listDialogKeys(dialog, ok, cancel, null, clear, addFiles, filter, boxes);
        dialog.pack();
        fitToScreen(dialog);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void updateRadarFilesLabel() {
        List<String> names = radarFiles.stream().map(p -> p.getFileName().toString()).collect(Collectors.toList());
        if (names.isEmpty()) {
            radarFilesLabel.setText("Programs: none");
        } else if (names.size() <= 2) {
            radarFilesLabel.setText("Programs: " + String.join(", ", names));
        } else {
            radarFilesLabel.setText("Programs: " + names.get(0) + ", " + names.get(1) + " +" + (names.size() - 2));
        }
        radarFilesLabel.setToolTipText(names.isEmpty() ? null : String.join(", ", names));
    }

    // =====================================================================================
    // Predict category
    // =====================================================================================

    /**
     * Predicts the category of the program the radar chart shows -- the graph viewed on its
     * own, or the chart's program -- and plays the prediction in the chart's place.
     */
    private void predictCategory() {
        stopLoop();
        RadarChart chart = radarPanel.getChart();
        RadarChart.Series target = radarPanel.getFocusedSeries();
        if (target == null || !target.isSingleProgram()) target = chart == null ? null : chart.mainProgram();
        if (target == null) {
            JOptionPane.showMessageDialog(this, chart == null
                    ? "Generate a radar chart of a program first: tick Current program (or add one program file) and press Generate."
                    : "This chart compares several programs. Click the program's panel (or its legend entry) to view it on its own,\n"
                      + "then press Predict category.",
                    "Predict category", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        final RadarChart.Series program = target;
        final double[] raw = new double[AnalysisDataPoints.ALL.size()];
        for (int i = 0; i < raw.length; i++) raw[i] = program.rawValue(i);
        predictButton.setEnabled(false);
        statusLabel.setText("Predicting the category of " + program.getName() + "... (the first prediction also cross-validates the model)");

        SwingWorker<CategoryPredictor.Result, Void> worker = new SwingWorker<>() {
            @Override
            protected CategoryPredictor.Result doInBackground() throws Exception {
                return CategoryPredictor.predict(raw, program.getSource(), CategoryProfiler.defaultCorpusDirectory());
            }

            @Override
            protected void done() {
                try {
                    showPrediction(get(), program);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(MainGUI.this, "The category could not be predicted: " + cause.getMessage());
                    statusLabel.setText("Prediction failed");
                } finally {
                    predictButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void showPrediction(CategoryPredictor.Result r, RadarChart.Series program) {
        openPredictionScreen(r, program.getName(), program.getAuthor());
        statusLabel.setText("Predicting the category of " + program.getName()
                + " \u2014 click or press Space to skip, Esc to go back");
    }

    /** Swaps the chart for the prediction screen (making room for it) and starts playing the result. */
    private void openPredictionScreen(CategoryPredictor.Result r, String name, String author) {
        if (!predictionShowing) {
            // give the show room: the chart area grows while the prediction plays, and is restored afterwards
            dividerBeforePrediction = mainSplit.getDividerLocation();
            int full = mainSplit.getHeight();
            if (full > 0) mainSplit.setDividerLocation(Math.max(dividerBeforePrediction, (int) (full * 0.86)));
            sideDividerBeforePrediction = radarSplit.getDividerLocation();
            int wide = radarSplit.getWidth();
            if (wide > 0) radarSplit.setDividerLocation(Math.max(sideDividerBeforePrediction, (int) (wide * 0.78)));
        }
        predictionShowing = true;
        predictionProgramName = name;
        radarCardLayout.show(radarCards, "predict");
        predictionPanel.start(r, name, author);
        predictionPanel.requestFocusInWindow();
        radarTable.setModel(new DefaultTableModel(new Object[] {"#", "Category", "Probability", "Distance"}, 0));
    }

    /** Once the reels have stopped: the ranking in the value table and the answer in the status line. */
    private void predictionFinished() {
        CategoryPredictor.Result r = predictionPanel.getResult();
        if (r == null || !predictionShowing) return;
        DefaultTableModel model = new DefaultTableModel(new Object[] {"#", "Category", "Probability", "Distance \u03b4", "Programs"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        for (int i = 0; i < r.ranking.length; i++) {
            int k = r.ranking[i];
            model.addRow(new Object[] {i + 1, r.categories.get(k), PredictionPanel.pct(r.probability[k]),
                    String.format("%.2f", r.score[k]), r.categoryCounts[k]});
        }
        radarTable.setModel(model);
        radarTable.getColumnModel().getColumn(0).setPreferredWidth(32);
        radarTable.getColumnModel().getColumn(1).setPreferredWidth(140);
        PredictionPanel.LoopStatus loop = predictionPanel.getLoop();
        if (looping && loop != null) {
            boolean right = predictionPanel.isRight();
            int done = loop.doneBefore + 1, ok = loop.rightBefore + (right ? 1 : 0);
            statusLabel.setText(String.format("Corpus loop, round %d \u00b7 %d of %d: %s \u2192 %s %s (its folder: %s)"
                    + " \u00b7 %d of %d right (%.0f%%)%s \u00b7 Space next, L stops",
                    loop.round, loop.position, loop.total, predictionProgramName, r.best(), right ? "\u2713" : "\u2717",
                    loop.trueCategory, ok, done, 100.0 * ok / done,
                    loopLastRound == null ? "" : " \u00b7 last round: " + loopLastRound));
            return;
        }
        statusLabel.setText(String.format("Predicted category of %s: %s (%s) \u2014 R analyses again, Esc goes back to the chart",
                predictionProgramName, r.best(), PredictionPanel.pct(r.probabilityOf(0))));
    }

    // =====================================================================================
    // The corpus loop
    // =====================================================================================

    private void toggleLoop() {
        if (looping) stopLoop(); else startLoop();
    }

    /**
     * Plays the prediction of every labelled corpus program, one after the other, in a new
     * shuffled order each round, until stopped. Each program is judged without its own
     * listing (as in the cross-validation), so a whole round scores the same as the
     * leave-one-listing-out evaluation.
     */
    private void startLoop() {
        if (looping) return;
        looping = true;
        loopRun++;
        loopOrder = new ArrayList<>();
        loopIndex = -1;
        loopRound = 0;
        loopRight = loopDone = 0;
        loopLastRound = null;
        loopPending = false;
        statusLabel.setText("Corpus loop: preparing the corpus... (the first time, every program is analysed and the model cross-validated)");
        nextLoopProgram();
    }

    /** Stops the corpus loop (true if it was running); the program on show stays on the prediction screen. */
    private boolean stopLoop() {
        if (!looping) return false;
        looping = false;
        loopRun++;                       // a prediction still being worked out is dropped
        boolean counted = !loopPending && predictionPanel.isLooping() && predictionPanel.getResult() != null;
        loopPending = false;
        int done = loopDone + (counted ? 1 : 0), right = loopRight + (counted && predictionPanel.isRight() ? 1 : 0);
        predictionPanel.setLoop(null);
        statusLabel.setText(done == 0 ? "Corpus loop stopped"
                : String.format("Corpus loop stopped in round %d after %d of %d programs: %d right (%.0f%%)%s",
                        loopRound, done, loopOrder.size(), right, 100.0 * right / done,
                        loopLastRound == null ? "" : " \u00b7 last full round: " + loopLastRound));
        return true;
    }

    /** The corpus loop moves on: the next program of the round, or a new shuffled round. */
    private void nextLoopProgram() {
        if (!looping || loopPending) return;
        if (predictionPanel.isLooping() && predictionPanel.getResult() != null) {
            loopDone++;                  // the program just shown counts, even if skipped past early
            if (predictionPanel.isRight()) loopRight++;
        }
        loopIndex++;
        final boolean newRound = loopIndex >= loopOrder.size();
        final CategoryProfiler.Program upcoming = newRound ? null : loopOrder.get(loopIndex);
        final int run = loopRun;
        final Path corpus = CategoryProfiler.defaultCorpusDirectory().toAbsolutePath().normalize();
        SwingWorker<Object[], Void> worker = new SwingWorker<>() {
            @Override
            protected Object[] doInBackground() throws Exception {
                List<CategoryProfiler.Program> order = null;
                CategoryProfiler.Program p = upcoming;
                if (newRound) {
                    order = new ArrayList<>();
                    for (CategoryProfiler.Program q : CategoryProfiler.corpusFor(corpus)) if (q.isLabelled()) order.add(q);
                    if (order.isEmpty()) throw new IOException("There are no programs in category folders in " + corpus);
                    java.util.Collections.shuffle(order, loopRandom);
                    p = order.get(0);
                }
                Path file = corpus.resolve(p.path).normalize();
                CategoryPredictor.Result r = CategoryPredictor.predict(p.scalars, file, corpus);
                String text;
                try { text = new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8); }
                catch (IOException e) { text = ""; }
                return new Object[] {order, p, r, RadarChart.authorOf(String.valueOf(file.getFileName()), text)};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                if (run != loopRun || !looping) return;           // stopped (or restarted) meanwhile
                loopPending = false;
                try {
                    Object[] o = get();
                    if (o[0] != null) {
                        if (loopRound > 0 && loopDone > 0)
                            loopLastRound = String.format("%d of %d right (%.0f%%)", loopRight, loopDone, 100.0 * loopRight / loopDone);
                        loopOrder = (List<CategoryProfiler.Program>) o[0];
                        loopIndex = 0;
                        loopRound++;
                        loopRight = loopDone = 0;
                    }
                    CategoryProfiler.Program p = (CategoryProfiler.Program) o[1];
                    openPredictionScreen((CategoryPredictor.Result) o[2], p.title, (String) o[3]);
                    predictionPanel.setLoop(new PredictionPanel.LoopStatus(loopIndex + 1, loopOrder.size(), loopRound,
                            loopRight, loopDone, p.category));
                    statusLabel.setText(String.format("Corpus loop, round %d \u00b7 %d of %d: predicting %s \u00b7 %d of %d right so far"
                            + " \u00b7 Space skips, L stops, Esc goes back", loopRound, loopIndex + 1, loopOrder.size(), p.title,
                            loopRight, loopDone));
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    looping = false;
                    predictionPanel.setLoop(null);
                    JOptionPane.showMessageDialog(MainGUI.this, "The corpus loop stopped: " + cause.getMessage());
                    statusLabel.setText("Corpus loop stopped");
                }
            }
        };
        loopPending = true;
        worker.execute();
    }

    private void closePrediction() {
        boolean wasLooping = stopLoop();
        if (!predictionShowing) return;
        predictionShowing = false;
        radarCardLayout.show(radarCards, "chart");
        if (dividerBeforePrediction > 0) mainSplit.setDividerLocation(dividerBeforePrediction);
        if (sideDividerBeforePrediction > 0) radarSplit.setDividerLocation(sideDividerBeforePrediction);
        refreshRadarView();   // the value table shows the chart's values again
        if (!wasLooping) statusLabel.setText("Radar chart");   // otherwise keep the loop's score
        radarPanel.requestFocusInWindow();
    }

    private void showPredictionExplanation() {
        predictionPanel.pauseHold(true);   // the corpus loop waits while the explanation is open
        try {
            showPredictionExplanationDialog();
        } finally {
            predictionPanel.pauseHold(false);
        }
    }

    private void showPredictionExplanationDialog() {
        JEditorPane pane = new JEditorPane("text/html",
                PredictionPanel.explanationHtml(predictionPanel.getResult(), predictionProgramName));
        pane.setEditable(false);
        pane.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(pane);
        Rectangle screen = usableScreen();
        scroll.setPreferredSize(new Dimension(Math.min(760, screen.width - 120), Math.min(560, screen.height - 200)));
        JOptionPane.showMessageDialog(this, scroll, "How the category prediction works", JOptionPane.PLAIN_MESSAGE);
    }

    private void generateRadarChart() {
        closePrediction();
        RadarChart.Request request = new RadarChart.Request()
                .files(radarFiles)
                .layout(selectedRadarLayout())
                .categories(radarCategories)
                .authors(radarAuthors)
                .predictions(Features.PROFILER)
                .showPredicted(Features.PROFILER && radarPredictedBox.isSelected())
                .wholeCorpus(radarCorpusBox.isSelected())
                .folder(radarFolderBox.isSelected() ? radarFolder : null);

        if (radarProgramBox.isSelected()) {
            String source = sourceEditor.getText();
            if (source == null || source.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "There is no BASIC program in the editor. Open one, or untick \"Current program\" to chart categories only.");
                return;
            }
            request.program(currentFile != null ? currentFile.getName() : "Editor program", source);
            if (currentFile != null) request.programPath(currentFile.toPath());   // a corpus file is predicted without its own listing
        }
        if (request.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Tick at least one series (the current program, a program file, the whole corpus, a category, an author or a folder) to chart.");
            return;
        }
        if (selectedRadarLayout() == RadarChart.Layout.OVERLAY && request.seriesCount() > RadarChart.OVERLAY_LIMIT) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "An overlay shows at most " + RadarChart.OVERLAY_LIMIT + " series so their colours stay distinguishable;\n"
                    + "this chart has " + request.seriesCount() + ". Show them side by side instead (one panel per program, category and author)?",
                    "Too many series to overlay", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) return;
            radarSideBySideButton.setSelected(true);
            request.layout(RadarChart.Layout.SIDE_BY_SIDE);
        }

        radarGenerateButton.setEnabled(false);
        radarPanel.setMessage("Analyzing the selected programs… (the first chart also analyzes the whole corpus for the spoke scales)");
        statusLabel.setText("Generating radar chart...");

        SwingWorker<RadarChart, Void> worker = new SwingWorker<>() {
            @Override
            protected RadarChart doInBackground() throws Exception {
                return RadarChart.build(request, CategoryProfiler.defaultCorpusDirectory());
            }

            @Override
            protected void done() {
                try {
                    RadarChart chart = get();
                    if (chart.wasSwitchedToSideBySide()) radarSideBySideButton.setSelected(true);
                    radarPanel.setChart(chart, analysisConfig);
                    refreshRadarView();
                    int spokes = chart.axes(analysisConfig).size();
                    RadarChart.Series main = chart.mainProgram();
                    String predicted = main != null && main.getPrediction() != null
                            ? String.format(" \u00b7 %s: predicted type %s (fit %.2f)", main.getName(),
                                            main.getPrediction().type(), main.getPrediction().best().fit)
                            : "";
                    statusLabel.setText(spokes == 0
                            ? "Radar chart generated - tick analysis groups under Data points to choose its spokes" + predicted
                            : "Radar chart generated (" + spokes + " data points"
                              + (chart.isSmallMultiples() ? ", " + chart.facets().size() + " panels side by side" : "") + ")"
                              + (chart.wasSwitchedToSideBySide() ? " \u2014 side by side, as an overlay would need "
                                 + chart.overlayCount() + " series" : "") + predicted);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    radarPanel.setMessage("The radar chart could not be generated: " + cause.getMessage());
                    radarTable.setModel(new DefaultTableModel());
                    statusLabel.setText("Radar chart failed");
                    ex.printStackTrace();
                } finally {
                    radarGenerateButton.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    /** Re-draws the chart and its value table for the spokes currently ticked in Analysis Settings. */
    private void refreshRadarView() {
        if (radarPanel == null) return;
        if (radarPanel.getChart() == null) return;
        radarPanel.setChart(radarPanel.getChart(), analysisConfig);
        RadarChart chart = radarPanel.getShownChart();   // one graph on its own, or the whole chart

        List<String> columns = new ArrayList<>();
        columns.add("#");
        columns.add("Analysis group");
        columns.add("Data point");
        boolean normalised = radarPanel.isNormalisedShown();
        for (RadarChart.Series s : chart.getSeries()) {
            columns.add(s.getName());
            columns.add(s.getName() + (normalised ? " (spreads from mean)" : " (scale %)"));
        }
        DefaultTableModel model = new DefaultTableModel(columns.toArray(), 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        int spoke = 1;
        for (RadarChart.Axis axis : chart.axes(analysisConfig)) {
            List<Object> row = new ArrayList<>();
            row.add(spoke++);
            row.add(axis.getGroup());
            row.add(axis.getName());
            for (RadarChart.Series s : chart.getSeries()) {
                double raw = s.raw[axis.dataPoint];
                double scaled = s.scaled[axis.dataPoint];
                row.add(Double.isNaN(raw) ? "n/a" : CategoryProfiler.fmt(raw));
                if (normalised) {
                    double z = chart.getNormalisation().z(axis.dataPoint, scaled);
                    row.add(Double.isNaN(z) ? "" : String.format(java.util.Locale.ROOT, "%+.2f", z));
                } else {
                    row.add(Double.isNaN(scaled) ? "" : String.format("%.0f", scaled * 100));
                }
            }
            model.addRow(row.toArray());
        }
        radarTable.setModel(model);
        radarTable.getColumnModel().getColumn(0).setPreferredWidth(32);
        radarTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        radarTable.getColumnModel().getColumn(2).setPreferredWidth(260);
        for (int c = 3; c < columns.size(); c++) {
            radarTable.getColumnModel().getColumn(c).setPreferredWidth(c % 2 == 1 ? 110 : 90);
        }
    }

    /**
     * Saves the chart as a PNG and its values as a CSV with the same name (radar_charts/ by
     * default). While one graph is shown on its own, that graph is what is saved.
     */
    private void saveRadarChart() {
        RadarChart chart = radarPanel.getShownChart();
        if (chart == null) {
            JOptionPane.showMessageDialog(this, "Generate a radar chart first.");
            return;
        }

        File dir = new File("radar_charts");
        dir.mkdirs();
        StringBuilder name = new StringBuilder("radar");
        for (RadarChart.Series s : chart.getSeries()) {
            name.append('_').append(s.getName().replaceAll("\\.(txt|bas|xt)$", ""));
        }
        String base = name.toString().replaceAll("[^A-Za-z0-9]+", "_").replaceAll("_+$", "").toLowerCase();
        if (base.length() > 70) base = base.substring(0, 70);
        base += "_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());

        JFileChooser chooser = new JFileChooser(dir);
        chooser.setDialogTitle("Save radar chart (a CSV of its values is saved alongside)");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PNG image", "png"));
        chooser.setSelectedFile(new File(dir, base + ".png"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File png = chooser.getSelectedFile();
        if (!png.getName().toLowerCase().endsWith(".png")) png = new File(png.getParentFile(), png.getName() + ".png");
        File csv = new File(png.getParentFile(), png.getName().replaceAll("(?i)\\.png$", ".csv"));
        try {
            if (png.getParentFile() != null) Files.createDirectories(png.getParentFile().toPath());
            ImageIO.write(radarPanel.renderImage(), "png", png);
            chart.writeCsv(csv.toPath(), analysisConfig, radarPanel.isNormalisedShown());
            statusLabel.setText("Saved radar chart: " + png.getName() + " and " + csv.getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Unable to save the radar chart: " + ex.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(MainGUI::new);
    }

    private static class AnalysisData {
        final String xml;
        final List<LexicalError> errors;
        final String style;
        final List<String> authors;

        AnalysisData(String xml, List<LexicalError> errors, String style, List<String> authors) {
            this.xml = xml;
            this.errors = errors;
            this.style = style;
            this.authors = authors;
        }
    }
}