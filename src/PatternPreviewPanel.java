import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;

/** 带行列标尺、网格和色号的拼豆像素预览。 */
public class PatternPreviewPanel extends JPanel implements Scrollable {
    private static final int OUTER = 14;
    private static final int MIN_CELL = 2;
    private static final int MAX_CELL = 42;

    private BeadConverter.Pattern pattern;
    private boolean showGrid = true;
    private boolean showCodes = false;
    private boolean fitMode = true;
    private int cellSize = 12;

    private int lastOriginX;
    private int lastOriginY;
    private int lastGutterLeft;
    private int lastGutterTop;

    public PatternPreviewPanel() {
        setOpaque(true);
        setBackground(new Color(0xFEFCF9));
        setToolTipText(" ");
        addMouseWheelListener(new MouseWheelListener() {
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                if (e.isControlDown()) {
                    int delta = e.getWheelRotation() < 0 ? 1 : -1;
                    zoom(delta);
                    e.consume();
                }
            }
        });
    }

    public void setPattern(BeadConverter.Pattern pattern) {
        this.pattern = pattern;
        this.fitMode = true;
        revalidate();
        repaint();
    }

    public BeadConverter.Pattern getPattern() {
        return pattern;
    }

    public void setShowGrid(boolean showGrid) {
        this.showGrid = showGrid;
        repaint();
    }

    public void setShowCodes(boolean showCodes) {
        this.showCodes = showCodes;
        repaint();
    }

    public boolean isShowGrid() {
        return showGrid;
    }

    public boolean isShowCodes() {
        return showCodes;
    }

    public boolean isFitMode() {
        return fitMode;
    }

    public int getCellSize() {
        return cellSize;
    }

    /** 按视口大小自动选择格子尺寸。 */
    public void fitTo(int viewportWidth, int viewportHeight) {
        if (pattern == null || viewportWidth <= 0 || viewportHeight <= 0) {
            return;
        }
        int cell = fitCell(viewportWidth, viewportHeight, 32, 24);
        if (fitMode && cell == cellSize) {
            return;
        }
        applyCellSize(cell, true);
    }

    private int fitCell(int viewportWidth, int viewportHeight, int gutterLeft, int gutterTop) {
        int availableW = Math.max(20, viewportWidth - OUTER * 2 - gutterLeft);
        int availableH = Math.max(20, viewportHeight - OUTER * 2 - gutterTop);
        int byWidth = availableW / Math.max(1, pattern.columns);
        int byHeight = availableH / Math.max(1, pattern.rows);
        int cell = Math.min(byWidth, byHeight);
        if (cell < 8) {
            // 小格子时标尺会自动隐藏，因此可以使用更小的边距。
            availableW = Math.max(20, viewportWidth - OUTER * 2 - 8);
            availableH = Math.max(20, viewportHeight - OUTER * 2 - 8);
            byWidth = availableW / Math.max(1, pattern.columns);
            byHeight = availableH / Math.max(1, pattern.rows);
            cell = Math.min(byWidth, byHeight);
        }
        return Math.max(MIN_CELL, Math.min(MAX_CELL, cell));
    }

    public void zoom(int delta) {
        int newSize = Math.max(MIN_CELL, Math.min(MAX_CELL, cellSize + delta));
        applyCellSize(newSize, false);
    }

    private void applyCellSize(int size, boolean fit) {
        int old = cellSize;
        cellSize = size;
        boolean oldFit = fitMode;
        fitMode = fit;
        revalidate();
        repaint();
        if (old != cellSize) {
            firePropertyChange("cellSize", old, cellSize);
        }
        if (oldFit != fitMode) {
            firePropertyChange("fitMode", oldFit, fitMode);
        }
    }

    private int gutterLeft() {
        return cellSize >= 8 ? 30 : 6;
    }

    private int gutterTop() {
        return cellSize >= 8 ? 23 : 6;
    }

    @Override
    public Dimension getPreferredSize() {
        if (pattern == null) {
            return new Dimension(520, 430);
        }
        int w = OUTER * 2 + gutterLeft() + pattern.columns * cellSize;
        int h = OUTER * 2 + gutterTop() + pattern.rows * cellSize;
        return new Dimension(Math.max(120, w), Math.max(120, h));
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(120, 120);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        g2.setColor(getBackground());
        g2.fillRect(0, 0, getWidth(), getHeight());

        if (pattern == null) {
            drawWelcome(g2);
            g2.dispose();
            return;
        }

        int gutterLeft = gutterLeft();
        int gutterTop = gutterTop();
        int gridW = pattern.columns * cellSize;
        int gridH = pattern.rows * cellSize;
        int contentW = gutterLeft + gridW;
        int contentH = gutterTop + gridH;
        int originX = Math.max(OUTER + gutterLeft, (getWidth() - contentW) / 2 + gutterLeft);
        int originY = Math.max(OUTER + gutterTop, (getHeight() - contentH) / 2 + gutterTop);

        lastOriginX = originX;
        lastOriginY = originY;
        lastGutterLeft = gutterLeft;
        lastGutterTop = gutterTop;

        boolean drawRuler = cellSize >= 8;
        if (drawRuler) {
            g2.setColor(Theme.CARD_SOFT);
            g2.fillRect(originX - gutterLeft, originY - gutterTop, gridW + gutterLeft, gutterTop);
            g2.fillRect(originX - gutterLeft, originY, gutterLeft, gridH);
        }

        // 单元格底色
        for (int y = 0; y < pattern.rows; y++) {
            int py = originY + y * cellSize;
            for (int x = 0; x < pattern.columns; x++) {
                int px = originX + x * cellSize;
                MardPalette.BeadColor color = pattern.colorAt(x, y);
                if (color == null) {
                    g2.setColor(new Color(0xFDFBF8));
                    g2.fillRect(px, py, cellSize, cellSize);
                    if (cellSize >= 7) {
                        g2.setColor(new Color(0xE8DFD5));
                        int dot = Math.max(1, cellSize / 7);
                        g2.fillOval(px + cellSize / 2 - dot / 2, py + cellSize / 2 - dot / 2, dot, dot);
                    }
                } else {
                    g2.setColor(color.awt);
                    g2.fillRect(px, py, cellSize, cellSize);
                }
            }
        }

        if (showGrid && cellSize >= 3) {
            int major = pattern.columns <= 24 && pattern.rows <= 24 ? 1
                    : pattern.columns <= 64 && pattern.rows <= 64 ? 5 : 10;
            g2.setStroke(new BasicStroke(1f));
            for (int x = 0; x <= pattern.columns; x++) {
                int px = originX + x * cellSize;
                boolean strong = x % major == 0;
                g2.setColor(strong ? Theme.alpha(Theme.BORDER_STRONG, 210)
                        : Theme.alpha(Theme.BORDER, 130));
                g2.drawLine(px, originY, px, originY + gridH);
            }
            for (int y = 0; y <= pattern.rows; y++) {
                int py = originY + y * cellSize;
                boolean strong = y % major == 0;
                g2.setColor(strong ? Theme.alpha(Theme.BORDER_STRONG, 210)
                        : Theme.alpha(Theme.BORDER, 130));
                g2.drawLine(originX, py, originX + gridW, py);
            }
        }

        if (showCodes && cellSize >= 16) {
            drawCodes(g2, originX, originY);
        }

        if (drawRuler) {
            drawRulers(g2, originX, originY, gridW, gridH, gutterLeft, gutterTop);
        }

        g2.setColor(Theme.BORDER_STRONG);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRect(originX, originY, gridW, gridH);
        g2.dispose();
    }

    private void drawCodes(Graphics2D g2, int originX, int originY) {
        int fontSize = Math.min(13, Math.max(7, (int) Math.round(cellSize * 0.42)));
        for (int y = 0; y < pattern.rows; y++) {
            for (int x = 0; x < pattern.columns; x++) {
                MardPalette.BeadColor color = pattern.colorAt(x, y);
                if (color == null) {
                    continue;
                }
                Font font = Theme.monoBold(fontSize);
                FontMetrics fm = getFontMetrics(font);
                String code = color.code;
                int width = fm.stringWidth(code);
                if (width > cellSize - 2) {
                    int smaller = fontSize - 1;
                    while (smaller >= 6 && getFontMetrics(Theme.monoBold(smaller)).stringWidth(code) > cellSize - 2) {
                        smaller--;
                    }
                    if (smaller < 6) {
                        continue;
                    }
                    font = Theme.monoBold(smaller);
                    fm = getFontMetrics(font);
                    width = fm.stringWidth(code);
                }
                if (fm.getHeight() > cellSize) {
                    continue;
                }
                int px = originX + x * cellSize;
                int py = originY + y * cellSize;
                g2.setFont(font);
                g2.setColor(Theme.contrastingText(color.awt));
                int tx = px + (cellSize - width) / 2;
                int ty = py + (cellSize - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(code, tx, ty);
            }
        }
    }

    private void drawRulers(Graphics2D g2, int originX, int originY, int gridW, int gridH,
            int gutterLeft, int gutterTop) {
        int colStep = pattern.columns <= 20 ? 1 : pattern.columns <= 80 ? 5 : 10;
        int rowStep = pattern.rows <= 20 ? 1 : pattern.rows <= 80 ? 5 : 10;
        Font font = Theme.mono(9);
        g2.setFont(font);
        g2.setColor(Theme.MUTED);
        FontMetrics fm = g2.getFontMetrics();

        g2.drawLine(originX - gutterLeft, originY, originX + gridW, originY);
        g2.drawLine(originX, originY - gutterTop, originX, originY + gridH);

        for (int x = 0; x < pattern.columns; x++) {
            int label = x + 1;
            if (label % colStep == 0 || x == 0) {
                String text = String.valueOf(label);
                int tw = fm.stringWidth(text);
                int cx = originX + x * cellSize + cellSize / 2;
                g2.drawString(text, cx - tw / 2, originY - 7);
            }
        }
        for (int y = 0; y < pattern.rows; y++) {
            int label = y + 1;
            if (label % rowStep == 0 || y == 0) {
                String text = String.valueOf(label);
                int tw = fm.stringWidth(text);
                int cy = originY + y * cellSize + cellSize / 2;
                g2.drawString(text, originX - tw - 6, cy + fm.getAscent() / 2 - 1);
            }
        }
    }

    private void drawWelcome(Graphics2D g2) {
        int w = getWidth();
        int h = getHeight();
        int cx = w / 2;
        int cy = h / 2 - 30;

        int unit = 20;
        int gap = 6;
        int grid = unit * 3 + gap * 2;
        int sx = cx - grid / 2;
        int sy = cy - grid / 2 - 10;
        Color[] colors = {
                Theme.alpha(Theme.ACCENT, 60), Theme.alpha(Theme.ACCENT, 110), Theme.alpha(Theme.ACCENT, 175),
                Theme.alpha(Theme.GREEN, 90), Theme.alpha(Theme.ACCENT, 145), Theme.alpha(Theme.GREEN, 45),
                Theme.alpha(Theme.ACCENT, 30), Theme.alpha(Theme.GREEN, 65), Theme.alpha(Theme.ACCENT, 85)
        };
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                g2.setColor(colors[row * 3 + col]);
                g2.fillRoundRect(sx + col * (unit + gap), sy + row * (unit + gap), unit, unit, 7, 7);
            }
        }

        g2.setFont(Theme.uiBold(16));
        g2.setColor(Theme.TEXT);
        String title = "把图片排成一颗颗豆";
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(title, cx - fm.stringWidth(title) / 2, sy + grid + 38);

        g2.setFont(Theme.ui(12));
        g2.setColor(Theme.MUTED);
        String sub = "打开一张图片，MARD 色号与用量会自动生成";
        fm = g2.getFontMetrics();
        g2.drawString(sub, cx - fm.stringWidth(sub) / 2, sy + grid + 60);

        g2.setFont(Theme.ui(11));
        g2.setColor(Theme.FAINT);
        String hint = "支持拖放 · 可缩放 · 可导出打印图纸";
        fm = g2.getFontMetrics();
        g2.drawString(hint, cx - fm.stringWidth(hint) / 2, sy + grid + 80);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        if (pattern == null || cellSize <= 0) {
            return null;
        }
        int x = (event.getX() - lastOriginX) / cellSize;
        int y = (event.getY() - lastOriginY) / cellSize;
        if (x < 0 || y < 0 || x >= pattern.columns || y >= pattern.rows) {
            return null;
        }
        MardPalette.BeadColor color = pattern.colorAt(x, y);
        if (color == null) {
            return "第 " + (y + 1) + " 行 · 第 " + (x + 1) + " 列 · 空白格（不放豆）";
        }
        return "第 " + (y + 1) + " 行 · 第 " + (x + 1) + " 列 · "
                + color.code + " " + color.hex + " · " + color.group;
    }

    // ---- Scrollable ----

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 22;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        if (orientation == SwingConstants.VERTICAL) {
            return Math.max(30, visibleRect.height - 30);
        }
        return Math.max(30, visibleRect.width - 30);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        Component parent = getParent();
        return parent == null || getPreferredSize().width <= parent.getWidth();
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        Component parent = getParent();
        return parent == null || getPreferredSize().height <= parent.getHeight();
    }
}