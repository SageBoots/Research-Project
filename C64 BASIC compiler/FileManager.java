import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.io.*;

public class FileManager {

    /**
     * Helper method to determine the parent folder of the working directory.
     * Falls back to the current working directory if no parent exists (e.g., system root).
     */
    private static File getParentDirectory() {
        File currentDir = new File(System.getProperty("user.dir"));
        File parentDir = currentDir.getParentFile();
        return (parentDir != null) ? parentDir : currentDir;
    }

    public static File openFile(JFrame parent, JTextComponent editor) {

        // Pass the parent directory to JFileChooser constructor
        JFileChooser chooser = new JFileChooser(getParentDirectory());

        int option = chooser.showOpenDialog(parent);

        if (option == JFileChooser.APPROVE_OPTION) {

            File file = chooser.getSelectedFile();

            try (BufferedReader reader =
                    new BufferedReader(new FileReader(file))) {

                StringBuilder text = new StringBuilder();
                String line;

                while ((line = reader.readLine()) != null) {
                    text.append(line).append("\n");
                }

                editor.setText(text.toString());

            }
            catch (IOException e) {

                JOptionPane.showMessageDialog(
                        parent,
                        "Unable to open file.",
                        "Error",
                        JOptionPane.ERROR_MESSAGE);

                return null;
            }

            return file;
        }

        return null;
    }

    public static void saveFile(JFrame parent,
                                JTextComponent editor,
                                File file) {

        if (file == null) {

            // Pass the parent directory here as well
            JFileChooser chooser = new JFileChooser(getParentDirectory());

            int option = chooser.showSaveDialog(parent);

            if (option != JFileChooser.APPROVE_OPTION)
                return;

            file = chooser.getSelectedFile();
        }

        try (BufferedWriter writer =
                new BufferedWriter(new FileWriter(file))) {

            writer.write(editor.getText());

        }
        catch (IOException e) {

            JOptionPane.showMessageDialog(
                    parent,
                    "Unable to save file.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}