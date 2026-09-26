import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.List;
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
    private JButton identifyAuthorButton;
    private JButton determineTypeButton;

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
        JMenuItem identifyAuthorItem = new JMenuItem("Identify Author");
        JMenuItem determineTypeItem = new JMenuItem("Determine Program Type");
        JMenuItem optionsItem = new JMenuItem("Analysis Settings...");

        analyzeMenu.add(analyzeItem);
        analyzeMenu.add(identifyAuthorItem);
        analyzeMenu.add(determineTypeItem);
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
        identifyAuthorButton = new JButton("Identify Author");
        determineTypeButton = new JButton("Determine Program Type");
        JButton settingsButton = new JButton("Options");
        JButton exportButton = new JButton("Export XML");
        JButton clearButton = new JButton("Clear");

        toolBar.add(openButton);
        toolBar.add(saveButton);
        toolBar.addSeparator();
        toolBar.add(analyzeButton);
        toolBar.add(identifyAuthorButton);
        toolBar.add(determineTypeButton);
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
        JTabbedPane tabs = new JTabbedPane();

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
        identifyAuthorItem.addActionListener(e -> identifyAuthorButton.doClick());
        determineTypeItem.addActionListener(e -> determineTypeButton.doClick());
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
            currentFile = null;
            statusLabel.setText("Ready");
        });

        identifyAuthorButton.addActionListener(e -> identifyCurrentAuthor());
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
                    // deliberately NOT the stylometric nearest-neighbour guess, since this
                    // banner should only appear when the author is actually present in the
                    // source, not inferred from writing style against other programs.
                    List<String> authors;
                    try {
                        authors = CorpusProfiler.identifyAuthors(fileName, sourceText);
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

    private void identifyCurrentAuthor() {
        final String sourceText = sourceEditor.getText();
        if (sourceText == null || sourceText.trim().isEmpty()) {
            profilerArea.setText("Author could not be determined because there is no BASIC source to profile.");
            statusLabel.setText("Profiler: No source");
            return;
        }

        final String fileName = currentFile != null ? currentFile.getName() : "editor_program.bas";
        profilerArea.setText("Profiling program...\n\nComparing the program against the labelled BASIC Programs corpus.");
        statusLabel.setText("Profiling author...");
        identifyAuthorButton.setEnabled(false);

        SwingWorker<CorpusProfiler.AttributionResult, Void> worker =
                new SwingWorker<>() {
                    @Override
                    protected CorpusProfiler.AttributionResult doInBackground() throws Exception {
                        return CorpusProfiler.identifyAuthorWithCorpus(fileName, sourceText);
                    }

                    @Override
                    protected void done() {
                        try {
                            CorpusProfiler.AttributionResult result = get();
                            profilerArea.setText(result.getDisplayMessage());
                            statusLabel.setText(result.determined
                                    ? "Profiler: Author identified"
                                    : "Profiler: Author not determined");
                        } catch (Exception ex) {
                            profilerArea.setText("Author could not be determined from the available corpus.");
                            statusLabel.setText("Profiler: Failed");
                            ex.printStackTrace();
                        } finally {
                            identifyAuthorButton.setEnabled(true);
                        }
                    }
                };
        worker.execute();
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
        JButton saveBtn = new JButton("Apply");
        JButton cancelBtn = new JButton("Cancel");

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
        });

        cancelBtn.addActionListener(e -> dialog.dispose());

        btnPanel.add(saveBtn);
        btnPanel.add(cancelBtn);
        dialog.add(scrollPane, BorderLayout.CENTER);
        dialog.add(btnPanel, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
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