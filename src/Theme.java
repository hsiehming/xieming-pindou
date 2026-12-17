import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** 全局视觉样式。 */
public final class Theme {
    public static final Color BG = new Color(0xF4F0EA);
    public static final Color HEADER = new Color(0x302B27);
    public static final Color HEADER_SOFT = new Color(0x49423C);
    public static final Color CARD = new Color(0xFFFFFF);
    public static final Color CARD_SOFT = new Color(0xFBF8F3);
    public static final Color BORDER = new Color(0xE7DED3);
    public static final Color BORDER_STRONG = new Color(0xD8CCBE);
    public static final Color TEXT = new Color(0x2D2824);
    public static final Color MUTED = new Color(0x8A7E71);
    public static final Color FAINT = new Color(0xB5A99C);
    public static final Color ACCENT = new Color(0xC96345);
    public static final Color ACCENT_DARK = new Color(0xA94E34);
    public static final Color ACCENT_SOFT = new Color(0xF7E8E1);
    public static final Color GREEN = new Color(0x63785F);

    public static final String FAMILY = chooseFamily(
            "Microsoft YaHei UI", "Microsoft YaHei", "微软雅黑",
            "Noto Sans CJK SC", "Source Han Sans SC", "SimHei", "Dialog");
    public static final String MONO_FAMILY = chooseMono(
            "Consolas", "Cascadia Mono", "JetBrains Mono", "Monospaced");

    private Theme() {
    }

    public static Font ui(int size) {
        return new Font(FAMILY, Font.PLAIN, size);
    }

    public static Font uiBold(int size) {
        return new Font(FAMILY, Font.BOLD, size);
    }

    public static Font mono(int size) {
        return new Font(MONO_FAMILY, Font.PLAIN, size);
    }

    public static Font monoBold(int size) {
        return new Font(MONO_FAMILY, Font.BOLD, size);
    }

    public static Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(),
                Math.max(0, Math.min(255, alpha)));
    }

    public static void antialias(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    /** 根据背景色选择黑色或白色文字。 */
    public static Color contrastingText(Color background) {
        double luminance = 0.2126 * linear(background.getRed())
                + 0.7152 * linear(background.getGreen())
                + 0.0722 * linear(background.getBlue());
        return luminance > 0.43 ? new Color(0x1D1916) : Color.WHITE;
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static String chooseFamily(String... candidates) {
        Set<String> available = new HashSet<String>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : candidates) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return Font.SANS_SERIF;
    }

    private static String chooseMono(String... candidates) {
        Set<String> available = new HashSet<String>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : candidates) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return Font.MONOSPACED;
    }
}