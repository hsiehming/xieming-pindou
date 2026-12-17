import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.TransferHandler;

/** 源图片缩略图 / 拖放区域。 */
public class SourcePreviewPanel extends JPanel {
    private BufferedImage image;
    private final Consumer<File> onFile;
    private final Runnable onOpen;

    public SourcePreviewPanel(Runnable onOpen, Consumer<File> onFile) {
        this.onOpen = onOpen;
        this.onFile = onFile;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(250, 150));
        setMinimumSize(new Dimension(180, 120));
        setToolTipText("点击选择图片，或把图片拖到这里");
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                SourcePreviewPanel.this.onOpen.run();
            }
        });
        setTransferHandler(new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                try {
                    Transferable transferable = support.getTransferable();
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) transferable.getTransferData(DataFlavor.javaFileListFlavor);
                    if (files != null && !files.isEmpty()) {
                        SourcePreviewPanel.this.onFile.accept(files.get(0));
                        return true;
                    }
                } catch (Exception ignored) {
                    // 交给上层显示友好错误。
                }
                return false;
            }
        });
    }

    public void setImage(BufferedImage image) {
        this.image = image;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        int w = getWidth();
        int h = getHeight();
        RoundRectangle2D bounds = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1f, h - 1f, 14, 14);

        Shape oldClip = g2.getClip();
        g2.clip(bounds);
        if (image == null) {
            g2.setColor(Theme.CARD_SOFT);
            g2.fill(bounds);
            drawEmptyState(g2, w, h);
        } else {
            drawChecker(g2, w, h);
            drawImage(g2, w, h);
            drawLoadedHint(g2, w, h);
        }
        g2.setClip(oldClip);

        g2.setColor(Theme.BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.draw(bounds);

        if (image == null) {
            g2.setColor(Theme.alpha(Theme.ACCENT, 125));
            g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    1f, new float[]{6f, 5f}, 0f));
            g2.drawRoundRect(3, 3, w - 7, h - 7, 12, 12);
        }
        g2.dispose();
    }

    private void drawImage(Graphics2D g2, int w, int h) {
        int pad = 8;
        double scale = Math.min((w - pad * 2) / (double) image.getWidth(),
                (h - pad * 2) / (double) image.getHeight());
        int iw = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int ih = Math.max(1, (int) Math.round(image.getHeight() * scale));
        int x = (w - iw) / 2;
        int y = (h - ih) / 2;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(image, x, y, iw, ih, null);
    }

    private void drawEmptyState(Graphics2D g2, int w, int h) {
        int iconSize = 38;
        int iconX = (w - iconSize) / 2;
        int iconY = h / 2 - 40;

        // 3 x 3 小豆图案
        int unit = 9;
        int gap = 4;
        int grid = unit * 3 + gap * 2;
        int startX = (w - grid) / 2;
        int startY = iconY;
        Color[] colors = {
                Theme.alpha(Theme.ACCENT, 85), Theme.alpha(Theme.ACCENT, 150), Theme.alpha(Theme.ACCENT, 220),
                Theme.alpha(Theme.GREEN, 120), Theme.alpha(Theme.ACCENT, 190), Theme.alpha(Theme.GREEN, 80),
                Theme.alpha(Theme.ACCENT, 45), Theme.alpha(Theme.GREEN, 90), Theme.alpha(Theme.ACCENT, 110)
        };
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                g2.setColor(colors[row * 3 + col]);
                g2.fillRoundRect(startX + col * (unit + gap), startY + row * (unit + gap),
                        unit, unit, 4, 4);
            }
        }

        g2.setFont(Theme.uiBold(13));
        g2.setColor(Theme.TEXT);
        String title = "拖入图片，开始拼豆";
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(title, (w - fm.stringWidth(title)) / 2, startY + grid + 28);

        g2.setFont(Theme.ui(11));
        g2.setColor(Theme.MUTED);
        String sub = "点击也可以选择文件";
        fm = g2.getFontMetrics();
        g2.drawString(sub, (w - fm.stringWidth(sub)) / 2, startY + grid + 47);
    }

    private void drawLoadedHint(Graphics2D g2, int w, int h) {
        String hint = "点击更换";
        g2.setFont(Theme.uiBold(10));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(hint);
        int x = 10;
        int y = h - 27;
        g2.setColor(Theme.alpha(new Color(0x211D1A), 175));
        g2.fillRoundRect(x, y, tw + 18, 20, 8, 8);
        g2.setColor(Color.WHITE);
        g2.drawString(hint, x + 9, y + 14);
    }

    private void drawChecker(Graphics2D g2, int w, int h) {
        g2.setColor(new Color(0xFFFDFB));
        g2.fillRect(0, 0, w, h);
        g2.setColor(new Color(0xF1EBE3));
        int size = 12;
        for (int y = 0; y < h; y += size) {
            for (int x = 0; x < w; x += size) {
                if (((x / size) + (y / size)) % 2 == 0) {
                    g2.fillRect(x, y, size, size);
                }
            }
        }
    }
}