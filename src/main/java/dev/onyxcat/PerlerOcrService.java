package dev.onyxcat;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import java.awt.Color;
import java.util.Map;

public class PerlerOcrService {
    private final Map<String, Color> colorTable;

    public PerlerOcrService() {
        // 初始化你提供的 293 色号表
        this.colorTable = ColorTable.initColorTable();
        System.out.println("拼豆颜色识别引擎已就绪，当前色表大小: " + colorTable.size());
    }

    /**
     * 全局棋盘识别核心方法
     * @param src 传入的 OpenCV Mat 原图 (BGR格式)
     * @param rows 棋盘行数 (36)
     * @param cols 棋盘列数 (43)
     * @return 识别后的色号矩阵
     */
    public String[][] processBoardGlobal(Mat src, int rows, int cols) {
        String[][] grid = new String[rows][cols];

        if (src.empty()) {
            System.err.println("错误：输入图像为空！");
            return grid;
        }

        // 计算每个格子的平均宽高
        double cellW = (double) src.cols() / cols;
        double cellH = (double) src.rows() / rows;

        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                // 1. 确定格子的 ROI (感兴趣区域)
                // 建议：仅取格子中心 60% 的区域进行识别，避开棋盘网格线的颜色干扰
                int x = (int) (j * cellW + cellW * 0.2);
                int y = (int) (i * cellH + cellH * 0.2);
                int w = (int) (cellW * 0.6);
                int h = (int) (cellH * 0.6);

                // 防止边界溢出
                x = Math.max(0, Math.min(x, src.cols() - 1));
                y = Math.max(0, Math.min(y, src.rows() - 1));
                w = Math.min(w, src.cols() - x);
                h = Math.min(h, src.rows() - y);

                Rect roi = new Rect(x, y, w, h);
                Mat cell = new Mat(src, roi);

                // 2. 计算格子内的平均颜色 (OpenCV 默认 BGR)
                Scalar avg = Core.mean(cell);
                double b = avg.val[0];
                double g = avg.val[1];
                double r = avg.val[2];

                // 3. 匹配最接近的色号
                grid[i][j] = findClosestColor(r, g, b);

                // 释放 Mat 资源，防止内存溢出
                cell.release();
            }
        }
        return grid;
    }

    /**
     * 基于欧几里得距离寻找最接近的拼豆色号
     */
    private String findClosestColor(double r, double g, double b) {
        String closestId = "T1"; // 默认为白色
        double minDistance = Double.MAX_VALUE;

        for (Map.Entry<String, Color> entry : colorTable.entrySet()) {
            Color target = entry.getValue();

            // 计算三维空间距离：sqrt((r1-r2)^2 + (g1-g2)^2 + (b1-b2)^2)
            // 这里为了提速省略了开方运算，因为单调性是一样的
            double distance = Math.pow(r - target.getRed(), 2) +
                    Math.pow(g - target.getGreen(), 2) +
                    Math.pow(b - target.getBlue(), 2);

            if (distance < minDistance) {
                minDistance = distance;
                closestId = entry.getKey();
            }
        }
        return closestId;
    }
}