package dev.onyxcat;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.util.*;
import java.util.List;

/**
 * 拼豆交互工作台
 * 左侧：色号筛选按钮（单选）
 * 右侧：最大化网格作业区（支持 104x52 完整网格绘制）
 */
public class PerlerPreviewWindow extends JFrame {
    private final String[][] perlerMap;
    private final Map<String, Color> colorTable;

    // 状态控制
    private String selectedColorFilter = null; // null 表示显示全部
    private double cellSize = 16.0;

    // 固定最大网格尺寸
    private final int MAX_COLS = 104;
    private final int MAX_ROWS = 52;

    public PerlerPreviewWindow(String[][] dynamicBoard) {
        this.perlerMap = dynamicBoard;
        this.colorTable = ColorTable.initColorTable();

        setTitle("拼豆交互工作台 - 按 ESC 退出");
        // 改为最大化模式而非全屏
        setExtendedState(JFrame.MAXIMIZED_BOTH);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        // 布局：左边放控制面板，中间/右边放画布
        setLayout(new BorderLayout());

        // 1. 初始化左侧按钮面板
        add(createSidebar(), BorderLayout.WEST);

        // 2. 初始化右侧画布
        PerlerPanel canvas = new PerlerPanel();
        add(canvas, BorderLayout.CENTER);

        // 快捷键支持
        setupHotkeys();

        setVisible(true);
    }

    private JScrollPane createSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(new Color(45, 45, 45));
        sidebar.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 提取图中用到的所有色号
        Set<String> usedColors = new TreeSet<>();
        for (String[] row : perlerMap) {
            for (String cell : row) {
                if (cell != null && !cell.trim().isEmpty() && !cell.equals("0")) {
                    usedColors.add(cell.trim().replaceAll("^\\d+", ""));
                }
            }
        }

        // 按钮组（虽然不是 JRadioButton，但我们逻辑上实现单选）
        ButtonGroup group = new ButtonGroup();

        // “显示全部”按钮
        JToggleButton allBtn = createColorButton("ALL", null, group);
        allBtn.setSelected(true);
        sidebar.add(allBtn);
        sidebar.add(Box.createVerticalStrut(10));

        // 动态生成颜色按钮
        for (String code : usedColors) {
            Color c = colorTable.getOrDefault(code, Color.GRAY);
            sidebar.add(createColorButton(code, c, group));
            sidebar.add(Box.createVerticalStrut(5));
        }

        JScrollPane scroll = new JScrollPane(sidebar);
        scroll.setPreferredSize(new Dimension(150, 0));
        scroll.setBorder(null);
        return scroll;
    }

    private JToggleButton createColorButton(String text, Color color, ButtonGroup group) {
        JToggleButton btn = new JToggleButton(text);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(130, 40));
        btn.setFocusable(false);

        if (color != null) {
            btn.setIcon(new ColorIcon(color));
        }

        btn.addActionListener(e -> {
            if (text.equals("ALL")) {
                selectedColorFilter = null;
            } else {
                selectedColorFilter = text;
            }
            repaint();
        });

        group.add(btn);
        return btn;
    }

    private void setupHotkeys() {
        addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) dispose();
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_EQUALS) cellSize += 0.1;
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_MINUS) cellSize -= 0.1;
                repaint();
            }
        });
    }

    private class PerlerPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g;
            setBackground(new Color(25, 25, 25));
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

            // 无论数据多少，始终在右侧绘制完整的 104x52 格子
            // 计算右对齐偏移量
            double gridWidth = MAX_COLS * cellSize;
            double gridHeight = MAX_ROWS * cellSize;
            double offsetX = getWidth() - gridWidth - 20; // 靠右，留 20 边距
            double offsetY = (getHeight() - gridHeight) / 2.0;

            for (int r = 0; r < MAX_ROWS; r++) {
                for (int c = 0; c < MAX_COLS; c++) {
                    double x = offsetX + c * cellSize;
                    double y = offsetY + r * cellSize;

                    // 1. 始终绘制空格子底框
                    g2d.setColor(new Color(60, 60, 60));
                    g2d.draw(new Rectangle2D.Double(x, y, cellSize, cellSize));

                    // 2. 如果当前坐标有数据，且符合筛选条件，则绘制填充
                    if (r < perlerMap.length && c < perlerMap[r].length) {
                        String rawValue = perlerMap[r][c];
                        if (isValid(rawValue)) {
                            String code = rawValue.trim().replaceAll("^\\d+", "");

                            // 筛选逻辑：如果不为 null，则只画匹配的色号
                            if (selectedColorFilter == null || selectedColorFilter.equals(code)) {
                                g2d.setColor(colorTable.getOrDefault(code, Color.DARK_GRAY));
                                g2d.fill(new Rectangle2D.Double(x + 1, y + 1, cellSize - 1, cellSize - 1));
                            } else {
                                // 不匹配的豆子可以画一个很淡的轮廓，或者干脆不画
                                g2d.setColor(new Color(255, 255, 255, 10));
                                g2d.fillOval((int)x + 4, (int)y + 4, (int)cellSize - 8, (int)cellSize - 8);
                            }
                        }
                    }
                }
            }

            // 画中轴线（52列处）
            g2d.setColor(new Color(255, 0, 0, 80));
            g2d.fill(new Rectangle2D.Double(offsetX + 52 * cellSize - 0.5, offsetY, 1, gridHeight));
        }

        private boolean isValid(String val) {
            return val != null && !val.trim().isEmpty() && !val.equals("0");
        }
    }

    // 按钮上的小颜色方块图标
    private static class ColorIcon implements Icon {
        private final Color color;
        public ColorIcon(Color color) { this.color = color; }
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(color);
            g.fillRect(x, y, 16, 16);
            g.setColor(Color.BLACK);
            g.drawRect(x, y, 16, 16);
        }
        @Override public int getIconWidth() { return 16; }
        @Override public int getIconHeight() { return 16; }
    }
}