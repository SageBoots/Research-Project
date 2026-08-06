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
    private JTextArea analysisArea;
    private JLabel statusLabel;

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
        JMenuItem optionsItem = new JMenuItem("Analysis Settings...");

        analyzeMenu.add(analyzeItem);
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
        JButton settingsButton = new JButton("Options");
        JButton exportButton = new JButton("Export XML");
        JButton clearButton = new JButton("Clear");

        toolBar.add(openButton);
        toolBar.add(saveButton);
        toolBar.addSeparator();
        toolBar.add(analyzeButton);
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

        analysisArea = new JTextArea();
        analysisArea.setEditable(false);
        analysisArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        analysisArea.setLineWrap(true);
        analysisArea.setWrapStyleWord(true);
        analysisArea.setMargin(new Insets(10, 10, 10, 10));
        tabs.add("Analysis", new JScrollPane(analysisArea));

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
            currentFile = null;
            statusLabel.setText("Ready");
        });

        analyzeButton.addActionListener(e -> {
            statusLabel.setText("Analyzing...");
            analyzeButton.setEnabled(false);

            SwingWorker<AnalysisData, Void> worker = new SwingWorker<>() {
                @Override
                protected AnalysisData doInBackground() throws Exception {
                    AnalyzerRunner.saveEditorToFile(sourceEditor.getText());
                    AnalyzerRunner.runLexer();
                    String xml = AnalyzerRunner.readXML();
                    List<LexicalError> errors = AnalyzerRunner.getLexicalErrors();
                    String style = AnalyzerRunner.runStyleAnalysis(analysisConfig);
                    return new AnalysisData(xml, errors, style);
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

                        analysisArea.setText(data.style);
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

    private void showAnalysisOptionsDialog() {
        JDialog dialog = new JDialog(this, "Select Analysis Options", true);
        dialog.setLayout(new BorderLayout());

        JPanel panel = new JPanel(new GridLayout(0, 1, 5, 5));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JCheckBox chkIntervals = new JCheckBox("Line Number Intervals", analysisConfig.lineIntervals);
        JCheckBox chkCommands = new JCheckBox("Command Classification", analysisConfig.commandClassification);
        JCheckBox chkOperators = new JCheckBox("Mathematical Arithmetic Operators", analysisConfig.arithmeticOperators);
        JCheckBox chkConstants = new JCheckBox("Numeric Data Constants", analysisConfig.numericConstants);
        JCheckBox chkErrorsComments = new JCheckBox("Errors and Comments", analysisConfig.errorsAndComments);
        JCheckBox chkLayout = new JCheckBox("Layout and Spacing", analysisConfig.layoutAndSpacing);
        JCheckBox chkVariables = new JCheckBox("Variable Metrics", analysisConfig.variableMetrics);
        JCheckBox chkStrings = new JCheckBox("String Literal Metrics", analysisConfig.stringLiterals);
        JCheckBox chkPetscii = new JCheckBox("PETSCII Graphics Detection", analysisConfig.petsciiGraphics);
        JCheckBox chkDocs = new JCheckBox("Documentation / REM Counters", analysisConfig.documentation);

        panel.add(chkIntervals);
        panel.add(chkCommands);
        panel.add(chkOperators);
        panel.add(chkConstants);
        panel.add(chkErrorsComments);
        panel.add(chkLayout);
        panel.add(chkVariables);
        panel.add(chkStrings);
        panel.add(chkPetscii);
        panel.add(chkDocs);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton saveBtn = new JButton("Apply");
        JButton cancelBtn = new JButton("Cancel");

        saveBtn.addActionListener(e -> {
            analysisConfig.lineIntervals = chkIntervals.isSelected();
            analysisConfig.commandClassification = chkCommands.isSelected();
            analysisConfig.arithmeticOperators = chkOperators.isSelected();
            analysisConfig.numericConstants = chkConstants.isSelected();
            analysisConfig.errorsAndComments = chkErrorsComments.isSelected();
            analysisConfig.layoutAndSpacing = chkLayout.isSelected();
            analysisConfig.variableMetrics = chkVariables.isSelected();
            analysisConfig.stringLiterals = chkStrings.isSelected();
            analysisConfig.petsciiGraphics = chkPetscii.isSelected();
            analysisConfig.documentation = chkDocs.isSelected();
            dialog.dispose();
        });

        cancelBtn.addActionListener(e -> dialog.dispose());

        btnPanel.add(saveBtn);
        btnPanel.add(cancelBtn);

        dialog.add(panel, BorderLayout.CENTER);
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

        AnalysisData(String xml, List<LexicalError> errors, String style) {
            this.xml = xml;
            this.errors = errors;
            this.style = style;
        }
    }
}