package dev.onyxcat;

import net.sourceforge.tess4j.Tesseract;
import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

public class PerlerOcrService {
    private final ThreadLocal<Tesseract> threadLocalTess;
    // 正则表达式：1-2个大写字母开头，后面跟着1-2个数字
    private static final Pattern COLOR_PATTERN = Pattern.compile("([A-Z]{1,2})([0-9]{1,2})");

    public PerlerOcrService(String tessDataPath) {
        this.threadLocalTess = ThreadLocal.withInitial(() -> {
            Tesseract tesseract = new Tesseract();
            tesseract.setDatapath(tessDataPath);
            tesseract.setLanguage("eng");
            tesseract.setPageSegMode(10); // 视为单个字符块
            // 严格白名单，减少乱码
            tesseract.setTessVariable("tessedit_char_whitelist", "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789");
            return tesseract;
        });
    }

    /**
     * 对 OCR 识别结果进行格式化校正
     */
    private String cleanColorCode(String raw) {
        if (raw == null || raw.isEmpty()) return " ";

        // 1. 预处理：转大写，过滤非字母数字字符
        String text = raw.toUpperCase().replaceAll("[^A-Z0-9]", "");

        // 2. 模糊字符校正：解决 OCR 常见的误认问题
        // 将看上去像 1 的字母改成 1，将 S 改成 5，将 O 改成 0
        text = text.replace("I", "1")
                .replace("L", "1")
                .replace("S", "5")
                .replace("O", "0");

        // 3. 正则提取标准色号
        Matcher matcher = COLOR_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group(0); // 返回如 "R15", "D19"
        }

        // 4. 兜底逻辑：如果包含字母和数字但顺序乱了，强行重组
        String letters = text.replaceAll("[^A-Z]", "");
        String digits = text.replaceAll("[^0-9]", "");
        if (!letters.isEmpty() && !digits.isEmpty()) {
            return letters.substring(0, 1) + digits.substring(0, Math.min(2, digits.length()));
        }

        return " "; // 无法识别为色号的视为背景或噪点
    }

    public String[][] processBoard(Mat src, int rows, int cols, Consumer<Integer> progressCallback) {
        // 动态计算 ROI 区域，跳过刻度尺（根据你的图纸比例调整）
        int roiX = (int) (src.cols() * 0.04);
        int roiY = (int) (src.rows() * 0.05);
        int roiW = (int) (src.cols() * 0.92);
        int roiH = (int) (src.rows() * 0.80);
        Mat board = new Mat(src, new Rect(roiX, roiY, roiW, roiH));

        String[][] result = new String[rows][cols];
        double cellW = (double) board.cols() / cols;
        double cellH = (double) board.rows() / rows;

        AtomicInteger counter = new AtomicInteger(0);

        // 并行处理提高速度
        IntStream.range(0, rows).parallel().forEach(i -> {
            Tesseract tess = threadLocalTess.get();
            for (int j = 0; j < cols; j++) {
                // 每个格子向内缩进 2 像素，避免识别到网格线
                Rect rect = new Rect((int)(j * cellW) + 2, (int)(i * cellH) + 2,
                        (int)cellW - 4, (int)cellH - 4);
                Mat cell = new Mat(board, rect);

                String rawText = recognizeCell(tess, cell);
                result[i][j] = cleanColorCode(rawText);

                // 进度回调
                int current = counter.incrementAndGet();
                if (progressCallback != null && current % 100 == 0) {
                    progressCallback.accept(current);
                }
            }
        });
        return result;
    }

    private String recognizeCell(Tesseract tess, Mat cell) {
        try {
            Mat processed = new Mat();
            Imgproc.cvtColor(cell, processed, Imgproc.COLOR_BGR2GRAY);

            // 自适应阈值，处理彩色背景下的文字
            Imgproc.threshold(processed, processed, 0, 255, Imgproc.THRESH_BINARY_INV | Imgproc.THRESH_OTSU);

            // 放大 4 倍，极大提高 Tesseract 对细小文字的解析力
            Mat enlarged = new Mat();
            Imgproc.resize(processed, enlarged, new Size(), 4.0, 4.0, Imgproc.INTER_CUBIC);

            // Mat 转 BufferedImage
            byte[] data = new byte[(int) (enlarged.total())];
            enlarged.get(0, 0, data);
            BufferedImage img = new BufferedImage(enlarged.cols(), enlarged.rows(), BufferedImage.TYPE_BYTE_GRAY);
            img.getRaster().setDataElements(0, 0, enlarged.cols(), enlarged.rows(), data);

            return tess.doOCR(img).trim();
        } catch (Exception e) {
            return "";
        }
    }
}