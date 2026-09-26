import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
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

    // Radar chart tab
    private JPanel radarTab;
    private RadarChartPanel radarPanel;
    private JTable radarTable;
    private JCheckBox radarProgramBox, radarGamesBox, radarNonGamesBox, radarCorpusBox, radarFolderBox;
    private JLabel radarFolderLabel;
    private Path radarFolder;
    private JButton radarGenerateButton;

    private File currentFile;
    private ErrorHighlighter errorHighlighter;

    // Active analysis preferences
    private final AnalysisConfig analysisConfig = new AnalysisConfig();

    public MainGUI() {
        initializeUI();
    }

    private void initializeUI() {
        setTitle("Commodore 64 BASIC Lexical Analyzer");
        setSize(1200,800);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        //----------------------------------
        // Menu Bar
        //----------------------------------
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        JMenu analyzeMenu = new JMenu("Analyze");
        JMenu helpMenu = new JMenu("Help");

        JMenuItem openItem = new JMenuItem("Open");
        JMenuItem saveItem = new JMenuItem("Save");
        JMenuItem exitItem = new JMenuItem("Exit");

        fileMenu.add(openItem);
        fileMenu.add(saveItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        JMenuItem analyzeItem = new JMenuItem("Run Analyzer");
        JMenuItem determineTypeItem = new JMenuItem("Determine Program Type");
        JMenuItem radarItem = new JMenuItem("Generate Radar Chart");
        JMenuItem optionsItem = new JMenuItem("Analysis Settings...");

        analyzeMenu.add(analyzeItem);
        analyzeMenu.add(determineTypeItem);
        analyzeMenu.add(radarItem);
        analyzeMenu.addSeparator();
        analyzeMenu.add(optionsItem);

        menuBar.add(fileMenu);
        menuBar.add(analyzeMenu);
        menuBar.add(helpMenu);

        setJMenuBar(menuBar);

        //----------------------------------
        // Toolbar
        //----------------------------------
        JToolBar toolBar = new JToolBar();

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
        toolBar.add(determineTypeButton);
        toolBar.add(radarButton);
        toolBar.add(settingsButton);
        toolBar.add(exportButton);
        toolBar.addSeparator();
        toolBar.add(clearButton);

        add(toolBar, BorderLayout.NORTH);

        //----------------------------------
        // Source Editor
        //----------------------------------
        sourceEditor = new JTextPane();
        sourceEditor.setFont(new Font("Monospaced", Font.PLAIN, 14));
        sourceEditor.setEditable(true);

        JScrollPane sourcePane = new JScrollPane(sourceEditor);
        TextLineNumber lineNumbers = new TextLineNumber(sourceEditor);
        sourcePane.setRowHeaderView(lineNumbers);
        sourcePane.setBorder(BorderFactory.createTitledBorder("BASIC Source Code"));

        //----------------------------------
        // Tabs
        //----------------------------------
        tabs = new JTabbedPane();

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
        tabs.add("Profiler Results", new JScrollPane(profilerArea));

        radarTab = buildRadarTab();
        tabs.add("Radar Chart", radarTab);

        JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, sourcePane, tabs);
        splitPane.setResizeWeight(0.45);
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
            currentFile = FileManager.openFile(this, sourceEditor);
            if(currentFile != null)
                statusLabel.setText("Opened: " + currentFile.getName());
        });

        saveButton.addActionListener(e -> {
            FileManager.saveFile(this, sourceEditor, currentFile);
            statusLabel.setText("File Saved");
        });

        openItem.addActionListener(e -> openButton.doClick());
        saveItem.addActionListener(e -> saveButton.doClick());
        analyzeItem.addActionListener(e -> analyzeButton.doClick());
        determineTypeItem.addActionListener(e -> determineTypeButton.doClick());
        radarItem.addActionListener(e -> radarButton.doClick());
        radarButton.addActionListener(e -> {
            tabs.setSelectedComponent(radarTab);
            generateRadarChart();
        });
        optionsItem.addActionListener(e -> showAnalysisOptionsDialog());
        settingsButton.addActionListener(e -> showAnalysisOptionsDialog());
        exitItem.addActionListener(e -> System.exit(0));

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

        setVisible(true);
    }

    /**
     * Renders the style-analysis report in the Analysis tab, with a bold, coloured
     * "AUTHOR" banner prepended when an explicit credit was found in the program source --
     * that single fact is more consequential than any individual metric below it, so it
     * gets a visually distinct treatment rather than blending into the monospaced report.
     */
    private void setAnalysisReport(String reportText, List<String> authors) {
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

            doc.insertString(doc.getLength(), reportText == null ? "" : reportText, bodyStyle);
            analysisArea.setCaretPosition(0);
        } catch (javax.swing.text.BadLocationException ex) {
            analysisArea.setText(reportText);
        }
    }

    private void determineCurrentProgramType() {
        final String sourceText = sourceEditor.getText();
        if (sourceText == null || sourceText.trim().isEmpty()) {
            profilerArea.setText("Program type could not be determined because there is no BASIC source to profile.");
            statusLabel.setText("Profiler: No source");
            return;
        }

        final String fileName = currentFile != null ? currentFile.getName() : "editor_program.bas";
        profilerArea.setText("Determining program type...\n\nComparing the program against the labelled BASIC Programs corpus.");
        statusLabel.setText("Determining program type...");
        determineTypeButton.setEnabled(false);

        SwingWorker<GameProfiler.TypeClassificationResult, Void> worker =
                new SwingWorker<>() {
                    @Override
                    protected GameProfiler.TypeClassificationResult doInBackground() throws Exception {
                        return GameProfiler.classifyProgram(fileName, sourceText);
                    }

                    @Override
                    protected void done() {
                        try {
                            GameProfiler.TypeClassificationResult result = get();
                            profilerArea.setText(result.getDisplayMessage());
                            statusLabel.setText(result.determined
                                    ? "Profiler: Type determined (" + result.predictedType + ")"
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
        dialog.add(btnPanel, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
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

        JPanel seriesRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        seriesRow.add(new JLabel("Series:"));
        radarProgramBox = new JCheckBox("Current program", true);
        radarGamesBox = new JCheckBox("Games", true);
        radarNonGamesBox = new JCheckBox("Non-games");
        radarCorpusBox = new JCheckBox("Whole corpus");
        radarFolderBox = new JCheckBox("Folder:");
        radarFolderBox.setEnabled(false);
        radarFolderLabel = new JLabel("(none chosen)");
        JButton chooseFolderButton = new JButton("Choose…");
        seriesRow.add(radarProgramBox);
        seriesRow.add(radarGamesBox);
        seriesRow.add(radarNonGamesBox);
        seriesRow.add(radarCorpusBox);
        seriesRow.add(radarFolderBox);
        seriesRow.add(radarFolderLabel);
        seriesRow.add(chooseFolderButton);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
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
        actionRow.add(Box.createHorizontalStrut(12));
        actionRow.add(new JLabel("Zoom:"));
        actionRow.add(zoomOutButton);
        actionRow.add(zoomLabel);
        actionRow.add(zoomInButton);
        actionRow.add(zoomFitButton);
        actionRow.add(new JLabel("  Scroll to zoom, drag to pan, hover a spoke for values."));

        JPanel controls = new JPanel(new GridLayout(2, 1));
        controls.add(seriesRow);
        controls.add(actionRow);

        radarPanel = new RadarChartPanel();
        radarPanel.addPropertyChangeListener("zoom",
                e -> zoomLabel.setText(String.format("%.0f%%", radarPanel.getZoom() * 100)));
        radarTable = new JTable();
        radarTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        radarTable.setFillsViewportHeight(true);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, radarPanel, new JScrollPane(radarTable));
        split.setResizeWeight(0.65);

        tab.add(controls, BorderLayout.NORTH);
        tab.add(split, BorderLayout.CENTER);

        chooseFolderButton.addActionListener(e -> chooseRadarFolder());
        dataPointsButton.addActionListener(e -> showAnalysisOptionsDialog());
        radarGenerateButton.addActionListener(e -> generateRadarChart());
        saveChartButton.addActionListener(e -> saveRadarChart());
        zoomInButton.addActionListener(e -> radarPanel.zoomIn());
        zoomOutButton.addActionListener(e -> radarPanel.zoomOut());
        zoomFitButton.addActionListener(e -> radarPanel.resetView());
        return tab;
    }

    private void chooseRadarFolder() {
        JFileChooser chooser = new JFileChooser(GameProfiler.defaultCorpusDirectory().toFile());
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

    private void generateRadarChart() {
        RadarChart.Request request = new RadarChart.Request()
                .games(radarGamesBox.isSelected())
                .nonGames(radarNonGamesBox.isSelected())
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
        }
        if (request.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Tick at least one series (the current program or a category) to chart.");
            return;
        }

        radarGenerateButton.setEnabled(false);
        radarPanel.setMessage("Analyzing the selected programs… (the first chart also analyzes the whole corpus for the spoke scales)");
        statusLabel.setText("Generating radar chart...");

        SwingWorker<RadarChart, Void> worker = new SwingWorker<>() {
            @Override
            protected RadarChart doInBackground() throws Exception {
                return RadarChart.build(request, GameProfiler.defaultCorpusDirectory());
            }

            @Override
            protected void done() {
                try {
                    RadarChart chart = get();
                    radarPanel.setChart(chart, analysisConfig);
                    refreshRadarView();
                    int spokes = chart.axes(analysisConfig).size();
                    statusLabel.setText(spokes == 0
                            ? "Radar chart generated - tick analysis groups under Data points to choose its spokes"
                            : "Radar chart generated (" + spokes + " data points)");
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
        RadarChart chart = radarPanel.getChart();
        if (chart == null) return;
        radarPanel.setChart(chart, analysisConfig);

        List<String> columns = new ArrayList<>();
        columns.add("#");
        columns.add("Analysis group");
        columns.add("Data point");
        for (RadarChart.Series s : chart.getSeries()) {
            columns.add(s.getName());
            columns.add(s.getName() + " (scale %)");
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
                row.add(Double.isNaN(raw) ? "n/a" : GameProfiler.fmt(raw));
                row.add(Double.isNaN(scaled) ? "" : String.format("%.0f", scaled * 100));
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

    /** Saves the chart as a PNG and its values as a CSV with the same name (radar_charts/ by default). */
    private void saveRadarChart() {
        RadarChart chart = radarPanel.getChart();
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
            chart.writeCsv(csv.toPath(), analysisConfig);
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