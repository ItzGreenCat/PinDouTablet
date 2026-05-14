package dev.onyxcat;

import org.opencv.core.Mat;
import org.opencv.imgcodecs.Imgcodecs;
import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.Arrays;

public class PerlerApp extends JFrame {
    static { nu.pattern.OpenCV.loadShared(); }

    private JTextArea textArea;
    private JButton btnLoad;
    private JProgressBar progressBar;
    private PerlerOcrService ocrService;

    public PerlerApp() {
        ocrService = new PerlerOcrService();
        setupUI();
    }

    private void setupUI() {
        setTitle("拼豆色号识别工具");
        setSize(1100, 800);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        btnLoad = new JButton("载入图纸并识别");
        progressBar = new JProgressBar();
        progressBar.setPreferredSize(new Dimension(600, 25));

        topPanel.add(btnLoad);
        topPanel.add(progressBar);

        textArea = new JTextArea();
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(textArea), BorderLayout.CENTER);

        btnLoad.addActionListener(e -> selectFile());
    }

    private void selectFile() {
        JFileChooser chooser = new JFileChooser(System.getProperty("user.dir"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            JTextField wField = new JTextField("43");
            JTextField hField = new JTextField("36");
            Object[] msg = {"列数:", wField, "行数:", hField};
            if (JOptionPane.showConfirmDialog(null, msg, "设置尺寸", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                runOcrTask(chooser.getSelectedFile(), Integer.parseInt(hField.getText()), Integer.parseInt(wField.getText()));
            }
        }
    }

    private void runOcrTask(File file, int rows, int cols) {
        btnLoad.setEnabled(false);
        progressBar.setIndeterminate(true);
        textArea.setText("正在全图扫描识别...");

        SwingWorker<String[][], Void> worker = new SwingWorker<String[][], Void>() {
            @Override
            protected String[][] doInBackground() throws Exception {
                Mat src = Imgcodecs.imread(file.getAbsolutePath());
                if (src.empty()) throw new Exception("图片读取失败");
                return ocrService.processBoardGlobal(src, rows, cols);
            }

            @Override
            protected void done() {
                try {
                    String[][] result = get();
                    displayResult(result);
                    SwingUtilities.invokeLater(() -> new PerlerPreviewWindow(result));
                } catch (Exception e) {
                    textArea.setText("识别失败: " + e.getMessage());
                } finally {
                    btnLoad.setEnabled(true);
                    progressBar.setIndeterminate(false);
                    progressBar.setValue(100);
                }
            }
        };
        worker.execute();
    }

    private void displayResult(String[][] data) {
        StringBuilder sb = new StringBuilder("String[][] perlerMap = {\n");
        for (String[] row : data) {
            sb.append("  { ").append(String.join(", ", Arrays.stream(row).map(s -> "\"" + s + "\"").toArray(String[]::new))).append(" },\n");
        }
        sb.append("};");
        textArea.setText(sb.toString());
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new PerlerApp().setVisible(true));
    }
}