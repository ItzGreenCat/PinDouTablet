package dev.onyxcat;

import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.imgcodecs.Imgcodecs;
import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.util.Arrays;
import java.util.List;

public class PerlerApp extends JFrame {
    static { nu.pattern.OpenCV.loadShared(); }

    private JTextArea textArea;
    private JButton btnLoad;
    private JProgressBar progressBar;
    private PerlerOcrService ocrService;

    public PerlerApp() {
        String tessPath = System.getProperty("user.dir") + File.separator + "tessdata";
        ocrService = new PerlerOcrService(tessPath);
        setupUI();
    }

    private void setupUI() {
        setTitle("拼豆色号识别工具");
        setSize(1100, 800);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        btnLoad = new JButton("载入图纸并识别");
        progressBar = new JProgressBar(0, 100);
        progressBar.setPreferredSize(new Dimension(600, 25));
        progressBar.setStringPainted(true);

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
            // 分开询问长和宽
            JTextField widthField = new JTextField("50");
            JTextField heightField = new JTextField("50");
            Object[] message = {
                    "宽度 (列数):", widthField,
                    "高度 (行数):", heightField
            };

            int option = JOptionPane.showConfirmDialog(null, message, "设置图纸尺寸", JOptionPane.OK_CANCEL_OPTION);
            if (option == JOptionPane.OK_OPTION) {
                try {
                    int cols = Integer.parseInt(widthField.getText());
                    int rows = Integer.parseInt(heightField.getText());
                    runOcrTask(chooser.getSelectedFile(), rows, cols);
                } catch (NumberFormatException ex) {
                    JOptionPane.showMessageDialog(this, "请输入有效的数字");
                }
            }
        }
    }

    private void runOcrTask(File file, int rows, int cols) {
        btnLoad.setEnabled(false);
        progressBar.setValue(0);
        textArea.setText("正在分析 " + rows + "x" + cols + " 的图纸...");

        SwingWorker<String[][], Integer> worker = new SwingWorker<String[][], Integer>() {
            @Override
            protected String[][] doInBackground() throws Exception {
                Mat src = Imgcodecs.imread(file.getAbsolutePath());
                if (src.empty()) throw new Exception("图片文件损坏或无法读取");

                return ocrService.processBoard(src, rows, cols, (current) -> {
                    publish((current * 100) / (rows * cols));
                });
            }

            @Override
            protected void process(List<Integer> chunks) {
                progressBar.setValue(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                try {
                    displayResult(get());
                } catch (Exception e) {
                    textArea.setText("错误: " + e.getMessage());
                } finally {
                    btnLoad.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void displayResult(String[][] data) {
        StringBuilder sb = new StringBuilder();
        sb.append("// 识别完成: ").append(data.length).append(" 行 x ").append(data[0].length).append(" 列\n");
        sb.append("String[][] perlerMap = {\n");
        for (String[] row : data) {
            sb.append("  { ").append(String.join(", ",
                    Arrays.stream(row).map(s -> "\"" + s + "\"").toArray(String[]::new)
            )).append(" },\n");
        }
        sb.append("};");
        textArea.setText(sb.toString());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new PerlerApp().setVisible(true));
    }
}