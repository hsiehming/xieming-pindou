import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.imageio.ImageIO;

/** 图纸 PNG、像素图 PNG 与用量 CSV 的导出。 */
public final class ChartExporter {

    private ChartExporter() {
    }

    /** 导出一张可打印的拼豆图纸（含网格、行列号、色号和用量图例）。 */
    public static void exportChart(BeadConverter.Pattern pattern, File file) throws IOException {
        BufferedImage image = renderChart(pattern);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        ImageIO.write(image, "png", file);
    }

    public static BufferedImage renderChart(BeadConverter.Pattern pattern) {
        int margin = 48;
        int leftGutter = 48;
        int topGutter = 38;
        int columns = Math.max(1, pattern.columns);
        int rows = Math.max(1, pattern.rows);

        int cellByWidth = (6400 - margin * 2 - leftGutter) / columns;
        int cellByHeight = (8500 - 280 - topGutter) / rows;
        int cell = Math.max(6, Math.min(28, Math.min(cellByWidth, cellByHeight)));

        int gridW = columns * cell;
        int gridH = rows * cell;
        int gridY = 142 + topGutter;
        int naturalWidth = margin + leftGutter + gridW + margin;
        int width = Math.max(900, naturalWidth);
        int gridX = Math.max(margin + leftGutter, (width - gridW) / 2);

        int legendCols = Math.max(2, Math.min(6, (width - margin * 2) / 200));
        int legendRows = (pattern.usage.size() + legendCols - 1) / legendCols;
        int legendTop = gridY + gridH + 56;
        int legendHeight = 48 + legendRows * 32;
        int height = legendTop + legendHeight + 40;

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        Theme.antialias(g);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g.setColor(new Color(0xFFFDFB));
        g.fillRect(0, 0, width, height);
        g.setColor(new Color(0xE8DED2));
        g.drawRect(10, 10, width - 21, height - 21);

        drawHeader(g, pattern, width, margin);
        drawRulers(g, pattern, gridX, gridY, gridW, gridH, leftGutter, topGutter, cell);
        drawCells(g, pattern, gridX, gridY, cell);
        drawGridLines(g, pattern, gridX, gridY, gridW, gridH, cell);
        drawLegend(g, pattern, margin, legendTop, width - margin * 2, legendCols, legendHeight);

        g.setColor(new Color(0x998C7E));
        g.setFont(Theme.ui(10));
        if (pattern.emptyCount > 0) {
            g.drawString("空白格表示不放豆，共 " + formatNumber(pattern.emptyCount) + " 格",
                    margin, height - 34);
        } else {
            g.drawString("全部格子均需要放豆", margin, height - 34);
        }
        String footer = "MARD 拼豆图案生成器 · 色号参考 MARD 221 色卡";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(footer, width - margin - fm.stringWidth(footer), height - 34);

        g.dispose();
        return image;
    }

    private static void drawHeader(Graphics2D g, BeadConverter.Pattern pattern, int width, int margin) {
        // 左上角的三颗小豆作为品牌点缀。
        int bx = margin;
        int by = 42;
        Color[] logo = {Theme.ACCENT, new Color(0xE7B35A), Theme.GREEN};
        for (int i = 0; i < 3; i++) {
            g.setColor(logo[i]);
            g.fillRoundRect(bx + i * 16, by + (i == 1 ? -5 : 0), 12, 12, 4, 4);
        }

        g.setColor(new Color(0x2D2824));
        g.setFont(Theme.uiBold(26));
        g.drawString("MARD 拼豆图纸", bx + 54, 58);

        g.setColor(new Color(0x8A7E71));
        g.setFont(Theme.ui(12));
        g.drawString("把图片排成一颗颗豆 · 按行列可数、按色号可取豆", bx + 55, 82);

        String[] pills = {
                pattern.columns + " × " + pattern.rows + " 格",
                pattern.colorCount() + " 色",
                formatNumber(pattern.beadCount) + " 颗"
        };
        g.setFont(Theme.uiBold(11));
        FontMetrics fm = g.getFontMetrics();
        int px = width - margin;
        for (int i = pills.length - 1; i >= 0; i--) {
            int tw = fm.stringWidth(pills[i]);
            int pw = tw + 24;
            px -= pw;
            g.setColor(i == 0 ? new Color(0xF7E8E1) : new Color(0xF4EFE8));
            g.fillRoundRect(px, 37, pw, 26, 13, 13);
            g.setColor(i == 0 ? new Color(0xA94E34) : new Color(0x6F6458));
            g.drawString(pills[i], px + 12, 54);
            px -= 8;
        }
    }

    private static void drawRulers(Graphics2D g, BeadConverter.Pattern pattern, int gridX, int gridY,
            int gridW, int gridH, int leftGutter, int topGutter, int cell) {
        g.setColor(new Color(0xF7F2EB));
        g.fillRect(gridX - leftGutter, gridY - topGutter, gridW + leftGutter, topGutter);
        g.fillRect(gridX - leftGutter, gridY, leftGutter, gridH);
        g.setColor(new Color(0xF1E9DE));
        g.fillRect(gridX - leftGutter, gridY - topGutter, leftGutter, topGutter);

        int colStep = pattern.columns <= 20 ? 1 : pattern.columns <= 60 ? 5 : 10;
        int rowStep = pattern.rows <= 20 ? 1 : pattern.rows <= 60 ? 5 : 10;
        if (cell < 11) {
            colStep = Math.max(colStep, 10);
            rowStep = Math.max(rowStep, 10);
        }

        g.setFont(Theme.mono(9));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(0x8A7E71));
        for (int x = 0; x < pattern.columns; x++) {
            int label = x + 1;
            if (label % colStep == 0 || x == 0) {
                String text = String.valueOf(label);
                int tx = gridX + x * cell + (cell - fm.stringWidth(text)) / 2;
                g.drawString(text, tx, gridY - 12);
            }
        }
        int last = pattern.columns;
        if (last % colStep != 0 && pattern.columns > 1) {
            String text = String.valueOf(last);
            int tx = gridX + (last - 1) * cell + (cell - fm.stringWidth(text)) / 2;
            g.drawString(text, tx, gridY - 12);
        }
        for (int y = 0; y < pattern.rows; y++) {
            int label = y + 1;
            if (label % rowStep == 0 || y == 0) {
                String text = String.valueOf(label);
                int ty = gridY + y * cell + (cell + fm.getAscent()) / 2 - 1;
                g.drawString(text, gridX - fm.stringWidth(text) - 10, ty);
            }
        }
        int lastRow = pattern.rows;
        if (lastRow % rowStep != 0 && pattern.rows > 1) {
            String text = String.valueOf(lastRow);
            int ty = gridY + (lastRow - 1) * cell + (cell + fm.getAscent()) / 2 - 1;
            g.drawString(text, gridX - fm.stringWidth(text) - 10, ty);
        }

        g.setFont(Theme.ui(9));
        g.setColor(new Color(0xA09384));
        g.drawString("列", gridX - leftGutter + 10, gridY - 12);
        g.drawString("行", gridX - 25, gridY - topGutter + 15);
    }

    private static void drawCells(Graphics2D g, BeadConverter.Pattern pattern, int gridX, int gridY, int cell) {
        for (int y = 0; y < pattern.rows; y++) {
            for (int x = 0; x < pattern.columns; x++) {
                MardPalette.BeadColor color = pattern.colorAt(x, y);
                if (color == null) {
                    g.setColor(Color.WHITE);
                } else {
                    g.setColor(color.awt);
                }
                g.fillRect(gridX + x * cell, gridY + y * cell, cell, cell);
            }
        }

        if (cell >= 14) {
            int codeFontSize = Math.min(13, Math.max(7, (int) Math.round(cell * 0.38)));
            for (int y = 0; y < pattern.rows; y++) {
                for (int x = 0; x < pattern.columns; x++) {
                    MardPalette.BeadColor color = pattern.colorAt(x, y);
                    if (color == null) {
                        continue;
                    }
                    Font font = Theme.monoBold(codeFontSize);
                    FontMetrics fm = g.getFontMetrics(font);
                    int textWidth = fm.stringWidth(color.code);
                    if (textWidth > cell - 3) {
                        int smaller = codeFontSize - 1;
                        while (smaller >= 6 && g.getFontMetrics(Theme.monoBold(smaller))
                                .stringWidth(color.code) > cell - 3) {
                            smaller--;
                        }
                        if (smaller < 6) {
                            continue;
                        }
                        font = Theme.monoBold(smaller);
                        fm = g.getFontMetrics(font);
                        textWidth = fm.stringWidth(color.code);
                    }
                    if (fm.getHeight() > cell + 1) {
                        continue;
                    }
                    g.setFont(font);
                    g.setColor(Theme.contrastingText(color.awt));
                    int tx = gridX + x * cell + (cell - textWidth) / 2;
                    int ty = gridY + y * cell + (cell - fm.getHeight()) / 2 + fm.getAscent();
                    g.drawString(color.code, tx, ty);
                }
            }
        }
    }

    private static void drawGridLines(Graphics2D g, BeadConverter.Pattern pattern, int gridX, int gridY,
            int gridW, int gridH, int cell) {
        int major = pattern.columns <= 30 && pattern.rows <= 30 ? 5 : 10;
        for (int x = 0; x <= pattern.columns; x++) {
            boolean strong = x % major == 0;
            g.setColor(strong ? new Color(0xC7B9A8) : new Color(0xE7DED3));
            g.setStroke(new BasicStroke(strong ? 1.2f : 0.7f));
            int px = gridX + x * cell;
            g.drawLine(px, gridY, px, gridY + gridH);
        }
        for (int y = 0; y <= pattern.rows; y++) {
            boolean strong = y % major == 0;
            g.setColor(strong ? new Color(0xC7B9A8) : new Color(0xE7DED3));
            g.setStroke(new BasicStroke(strong ? 1.2f : 0.7f));
            int py = gridY + y * cell;
            g.drawLine(gridX, py, gridX + gridW, py);
        }
        g.setColor(new Color(0x8F8275));
        g.setStroke(new BasicStroke(1.4f));
        g.drawRect(gridX, gridY, gridW, gridH);
    }

    private static void drawLegend(Graphics2D g, BeadConverter.Pattern pattern, int x, int y,
            int availableWidth, int legendCols, int legendHeight) {
        g.setColor(new Color(0xE7DED3));
        g.setStroke(new BasicStroke(1f));
        g.drawLine(x, y - 26, x + availableWidth, y - 26);

        g.setColor(new Color(0x2D2824));
        g.setFont(Theme.uiBold(14));
        g.drawString("配色清单", x, y);

        g.setColor(new Color(0x8A7E71));
        g.setFont(Theme.ui(11));
        g.drawString("共 " + pattern.colorCount() + " 色，按用量从多到少排列", x + 76, y);

        int itemWidth = availableWidth / legendCols;
        int rowHeight = 32;
        List<BeadConverter.Usage> usage = pattern.usage;
        for (int i = 0; i < usage.size(); i++) {
            int col = i % legendCols;
            int row = i / legendCols;
            int ix = x + col * itemWidth;
            int iy = y + 38 + row * rowHeight;

            BeadConverter.Usage item = usage.get(i);
            g.setColor(item.color.awt);
            g.fillRoundRect(ix, iy - 14, 18, 18, 5, 5);
            g.setColor(new Color(0xCFC2B4));
            g.drawRoundRect(ix, iy - 14, 18, 18, 5, 5);

            g.setColor(new Color(0x2D2824));
            g.setFont(Theme.monoBold(11));
            g.drawString(item.color.code, ix + 26, iy);

            g.setColor(new Color(0x95887A));
            g.setFont(Theme.mono(9));
            g.drawString(item.color.hex, ix + 62, iy);

            g.setColor(new Color(0x6F6458));
            g.setFont(Theme.ui(10));
            String count = formatNumber(item.count) + " 颗";
            FontMetrics fm = g.getFontMetrics();
            g.drawString(count, ix + itemWidth - fm.stringWidth(count) - 18, iy);
        }
    }

    /** 导出纯像素图（透明格保留透明通道）。 */
    public static void exportPixelArt(BeadConverter.Pattern pattern, File file) throws IOException {
        int longest = Math.max(pattern.columns, pattern.rows);
        int scale = Math.max(8, Math.min(22, 4200 / Math.max(1, longest)));
        BufferedImage image = new BufferedImage(pattern.columns * scale, pattern.rows * scale,
                BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < pattern.rows; y++) {
            for (int x = 0; x < pattern.columns; x++) {
                MardPalette.BeadColor color = pattern.colorAt(x, y);
                int argb = color == null ? 0x00000000 : (0xFF000000 | color.awt.getRGB());
                int px = x * scale;
                int py = y * scale;
                for (int yy = 0; yy < scale; yy++) {
                    for (int xx = 0; xx < scale; xx++) {
                        image.setRGB(px + xx, py + yy, argb);
                    }
                }
            }
        }
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        ImageIO.write(image, "png", file);
    }

    /** 导出 Excel 可直接打开的 UTF-8 CSV 用量表。 */
    public static void exportCsv(BeadConverter.Pattern pattern, File file) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        FileOutputStream fos = new FileOutputStream(file);
        BufferedOutputStream bos = new BufferedOutputStream(fos);
        try {
            bos.write(0xEF);
            bos.write(0xBB);
            bos.write(0xBF);
            Writer writer = new OutputStreamWriter(bos, StandardCharsets.UTF_8);
            writer.write("色号,HEX,R,G,B,色系,数量\r\n");
            for (BeadConverter.Usage usage : pattern.usage) {
                writer.write(usage.color.code + ",");
                writer.write(usage.color.hex + ",");
                writer.write(usage.color.r + ",");
                writer.write(usage.color.g + ",");
                writer.write(usage.color.b + ",");
                writer.write(usage.color.group + ",");
                writer.write(usage.count + "\r\n");
            }
            writer.write("合计,,");
            writer.write(",,,");
            writer.write(String.valueOf(pattern.beadCount) + "\r\n");
            writer.flush();
        } finally {
            bos.close();
        }
    }

    public static String usageAsText(BeadConverter.Pattern pattern) {
        StringBuilder sb = new StringBuilder();
        sb.append("MARD 拼豆用量清单\r\n");
        sb.append("尺寸：").append(pattern.columns).append(" × ").append(pattern.rows).append(" 格\r\n");
        sb.append("用色：").append(pattern.colorCount()).append(" 色\r\n");
        sb.append("总豆数：").append(pattern.beadCount).append(" 颗\r\n\r\n");
        sb.append("色号\tHEX\t数量\r\n");
        for (BeadConverter.Usage usage : pattern.usage) {
            sb.append(usage.color.code).append('\t')
                    .append(usage.color.hex).append('\t')
                    .append(usage.count).append("\r\n");
        }
        return sb.toString();
    }

    private static String formatNumber(int number) {
        return String.format("%,d", number);
    }
}