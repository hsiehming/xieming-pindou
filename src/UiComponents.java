import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** 一组不依赖第三方库的轻量 Swing 组件。 */
public final class UiComponents {

    private UiComponents() {
    }

    /** 圆角白底卡片。 */
    public static class CardPanel extends JPanel {
        private final int radius;
        private final Color fill;
        private final Color border;

        public CardPanel(LayoutManager layout) {
            this(layout, 16, Theme.CARD, Theme.BORDER);
        }

        public CardPanel(LayoutManager layout, int radius, Color fill, Color border) {
            super(layout);
            this.radius = radius;
            this.fill = fill;
            this.border = border;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            if (border != null) {
                g2.setColor(border);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** 简洁的圆角按钮。 */
    public static class FlatButton extends JButton {
        public enum Style { PRIMARY, SECONDARY, HEADER, QUIET }

        private final Style style;
        private final boolean compact;
        private boolean hover;

        public FlatButton(String text, Style style) {
            this(text, style, false);
        }

        public FlatButton(String text, Style style, boolean compact) {
            super(text);
            this.style = style;
            this.compact = compact;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(style == Style.PRIMARY ? Theme.uiBold(compact ? 12 : 13)
                    : Theme.ui(compact ? 12 : 13));
            setForeground(style == Style.PRIMARY ? Color.WHITE
                    : style == Style.HEADER ? new Color(0xF6E9E2) : Theme.TEXT);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int width = fm.stringWidth(getText()) + (compact ? 24 : 34);
            int height = compact ? 28 : 36;
            return new Dimension(Math.max(compact ? 28 : 54, width), height);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            int inset = style == Style.PRIMARY ? 2 : 0;
            int x = 0;
            int y = 0;
            int w = getWidth() - 1;
            int h = getHeight() - 1;
            boolean pressed = getModel().isPressed() && getModel().isArmed();
            if (pressed) {
                y += 1;
                h -= 1;
            }

            Color bg;
            Color border;
            Color fg;
            switch (style) {
                case PRIMARY:
                    bg = pressed ? Theme.ACCENT_DARK : hover ? new Color(0xD06C4E) : Theme.ACCENT;
                    border = null;
                    fg = Color.WHITE;
                    if (!pressed) {
                        g2.setColor(Theme.alpha(Theme.ACCENT_DARK, 45));
                        g2.fillRoundRect(x, y + 2, w + 1, h, 10, 10);
                    }
                    break;
                case SECONDARY:
                    bg = pressed ? new Color(0xF2EAE0) : hover ? Theme.CARD_SOFT : Theme.CARD;
                    border = hover ? Theme.BORDER_STRONG : Theme.BORDER;
                    fg = Theme.TEXT;
                    break;
                case HEADER:
                    bg = pressed ? Theme.alpha(Color.WHITE, 28) : hover
                            ? Theme.alpha(Color.WHITE, 20) : Theme.alpha(Color.WHITE, 10);
                    border = Theme.alpha(Color.WHITE, 34);
                    fg = Color.WHITE;
                    break;
                default:
                    bg = pressed ? Theme.ACCENT_SOFT : hover ? Theme.CARD_SOFT : new Color(0, 0, 0, 0);
                    border = null;
                    fg = hover ? Theme.ACCENT_DARK : Theme.MUTED;
                    break;
            }

            if (!isEnabled()) {
                if (style == Style.PRIMARY) {
                    bg = Theme.alpha(Theme.ACCENT, 85);
                    fg = Theme.alpha(Color.WHITE, 155);
                } else if (style == Style.HEADER) {
                    bg = Theme.alpha(Color.WHITE, 7);
                    border = Theme.alpha(Color.WHITE, 22);
                    fg = Theme.alpha(Color.WHITE, 105);
                } else {
                    bg = Theme.alpha(Theme.CARD_SOFT, 180);
                    border = Theme.alpha(Theme.BORDER, 150);
                    fg = Theme.alpha(Theme.MUTED, 100);
                }
            }
            g2.setColor(bg);
            g2.fillRoundRect(x, y, w, h, 10, 10);
            if (border != null) {
                g2.setColor(border);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(x, y, w, h, 10, 10);
            }
            if (hasFocus()) {
                g2.setColor(Theme.alpha(style == Style.PRIMARY ? Color.WHITE : Theme.ACCENT, 110));
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawRoundRect(x + 2, y + 2, w - 4, h - 4, 8, 8);
            }

            g2.setFont(getFont());
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            Rectangle textBounds = new Rectangle(w, h);
            int textX = x + (w - fm.stringWidth(getText())) / 2;
            int textY = y + (h - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(getText(), textX, textY);
            g2.dispose();
        }
    }

    /** 工具条上的切换标签。 */
    public static class ChipToggle extends JToggleButton {
        private boolean hover;

        public ChipToggle(String text) {
            super(text);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setFont(Theme.ui(12));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            return new Dimension(fm.stringWidth(getText()) + 22, 28);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            int w = getWidth() - 1;
            int h = getHeight() - 1;
            boolean selected = isSelected();
            Color bg;
            Color border;
            Color fg;
            if (selected) {
                bg = Theme.ACCENT_SOFT;
                border = Theme.alpha(Theme.ACCENT, 95);
                fg = Theme.ACCENT_DARK;
            } else {
                bg = hover ? Theme.CARD_SOFT : Theme.CARD;
                border = Theme.BORDER;
                fg = Theme.MUTED;
            }
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, w, h, 9, 9);
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0, 0, w, h, 9, 9);
            g2.setFont(getFont());
            g2.setColor(fg);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(), (w - fm.stringWidth(getText())) / 2,
                    (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** 细窄、无边框的滚动面板。 */
    public static JScrollPane scroll(java.awt.Component view, Color viewportBackground,
            boolean verticalOnly) {
        JScrollPane scroll = new JScrollPane(view,
                verticalOnly ? ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED
                        : ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                verticalOnly ? ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
                        : ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(viewportBackground);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getHorizontalScrollBar().setUnitIncrement(18);
        scroll.getVerticalScrollBar().setUI(new ThinScrollBarUI());
        scroll.getHorizontalScrollBar().setUI(new ThinScrollBarUI());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(true);
        return scroll;
    }

    private static class ThinScrollBarUI extends BasicScrollBarUI {
        private final int thickness;

        ThinScrollBarUI() {
            this(9);
        }

        private ThinScrollBarUI(int thickness) {
            this.thickness = thickness;
        }

        @Override
        protected void configureScrollBarColors() {
            thumbColor = Theme.BORDER_STRONG;
            trackColor = Theme.CARD;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private JButton zeroButton() {
            JButton button = new JButton();
            Dimension zero = new Dimension(0, 0);
            button.setPreferredSize(zero);
            button.setMinimumSize(zero);
            button.setMaximumSize(zero);
            button.setBorder(BorderFactory.createEmptyBorder());
            return button;
        }

        @Override
        protected Dimension getMinimumThumbSize() {
            return new Dimension(thickness, 26);
        }

        @Override
        public Dimension getPreferredSize(javax.swing.JComponent c) {
            return new Dimension(thickness, thickness);
        }

        @Override
        protected void paintTrack(Graphics g, javax.swing.JComponent c, Rectangle trackBounds) {
            g.setColor(trackColor);
            g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
        }

        @Override
        protected void paintThumb(Graphics g, javax.swing.JComponent c, Rectangle thumbBounds) {
            if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            g2.setColor(isDragging ? Theme.MUTED : thumbColor);
            int inset = 2;
            g2.fillRoundRect(thumbBounds.x + inset, thumbBounds.y + inset,
                    thumbBounds.width - inset * 2, thumbBounds.height - inset * 2, 8, 8);
            g2.dispose();
        }
    }
}