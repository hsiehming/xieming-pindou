import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MARD（马尔德）221 色官方参考色卡。
 *
 * 色号与 HEX 数据整理自公开色卡「拼豆图鉴」(pd.anqstar.com/colors)，
 * 仅用于配色参考；不同批次的实体豆可能存在轻微色差。
 */
public final class MardPalette {

    /** 一颗 MARD 豆的颜色定义。 */
    public static final class BeadColor {
        public final String code;
        public final String group;
        public final int r;
        public final int g;
        public final int b;
        public final String hex;
        public final Color awt;
        public final double labL;
        public final double labA;
        public final double labB;

        private BeadColor(String code, String group, int r, int g, int b) {
            this.code = code;
            this.group = group;
            this.r = r;
            this.g = g;
            this.b = b;
            this.hex = String.format("#%02X%02X%02X", r, g, b);
            this.awt = new Color(r, g, b);
            double[] lab = rgbToLab(r, g, b);
            this.labL = lab[0];
            this.labA = lab[1];
            this.labB = lab[2];
        }

        public double distanceTo(double l, double a, double bb) {
            double dl = labL - l;
            double da = labA - a;
            double db = labB - bb;
            return dl * dl + da * da + db * db;
        }

        @Override
        public String toString() {
            return code + " " + hex;
        }
    }

    public static final String[] GROUP_ORDER = {"A", "B", "C", "D", "E", "F", "G", "H", "M"};
    public static final String[] GROUP_NAMES = {
            "黄橙系", "绿色系", "蓝青系", "蓝紫系", "粉玫系",
            "红色系", "棕肤系", "黑白系", "大地系"
    };

    private static final Map<String, String> GROUP_NAME_BY_CODE = new LinkedHashMap<String, String>();
    private static final Map<String, BeadColor> BY_CODE = new LinkedHashMap<String, BeadColor>();
    private static final List<BeadColor> ALL;

    static {
        for (int i = 0; i < GROUP_ORDER.length; i++) {
            GROUP_NAME_BY_CODE.put(GROUP_ORDER[i], GROUP_NAMES[i]);
        }

        String[] raw = {
        "A1 FAF4C8", "A2 FFFFD5", "A3 FEFF8B", "A4 FBED56", "A5 F4D738", "A6 FEAC4C", "A7 FE8B4C", "A8 FFDA45",
        "A9 FF995B", "A10 F77C31", "A11 FFDD99", "A12 FE9F72", "A13 FFC365", "A14 FD543D", "A15 FFF365", "A16 FFFF9F",
        "A17 FFE36E", "A18 FEBE7D", "A19 FD7C72", "A20 FFD568", "A21 FFE395", "A22 F4F57D", "A23 E6C9B7", "A24 F7F8A2",
        "A25 FFD67D", "A26 FFC830", "B1 E6EE31", "B2 63F347", "B3 9EF780", "B4 5DE035", "B5 35E352", "B6 65E2A6",
        "B7 3DAF80", "B8 1C9C4F", "B9 27523A", "B10 95D3C2", "B11 5D722A", "B12 166F41", "B13 CAEB7B", "B14 ADE946",
        "B15 2E5132", "B16 C5ED9C", "B17 9BB13A", "B18 E6EE49", "B19 24B88C", "B20 C2F0CC", "B21 156A6B", "B22 0B3C43",
        "B23 303A21", "B24 EEFCA5", "B25 4E846D", "B26 8D7A35", "B27 CCE1AF", "B28 9EE5B9", "B29 C5E254", "B30 E2FCB1",
        "B31 B0E792", "B32 9CAB5A", "C1 E8FFE7", "C2 A9F9FC", "C3 A0E2FB", "C4 41CCFF", "C5 01ACEB", "C6 50AAF0",
        "C7 3677D2", "C8 0F54C0", "C9 324BCA", "C10 3EBCE2", "C11 28DDDE", "C12 1C334D", "C13 CDE8FF", "C14 D5FDFF",
        "C15 22C4C6", "C16 1557A8", "C17 04D1F6", "C18 1D3344", "C19 1887A2", "C20 176DAF", "C21 BEDDFF", "C22 67B4BE",
        "C23 C8E2FF", "C24 7CC4FF", "C25 A9E5E5", "C26 3CAED8", "C27 D3DFFA", "C28 BBCFED", "C29 34488E", "D1 AEB4F2",
        "D2 858EDD", "D3 2F54AF", "D4 182A84", "D5 B843C5", "D6 AC7BDE", "D7 8854B3", "D8 E2D3FF", "D9 D5B9F8",
        "D10 361851", "D11 B9BAE1", "D12 DE9AD4", "D13 B90095", "D14 8B279B", "D15 2F1F90", "D16 E3E1EE", "D17 C4D4F6",
        "D18 A45EC7", "D19 D8C3D7", "D20 9C32B2", "D21 9A009B", "D22 333A95", "D23 EBDAFC", "D24 7786E5", "D25 494FC7",
        "D26 DFC2F8", "E1 FDD3CC", "E2 FEC0DF", "E3 FFB7E7", "E4 E8649E", "E5 F551A2", "E6 F13D74", "E7 C63478",
        "E8 FFDBE9", "E9 E970CC", "E10 D33793", "E11 FCDDD2", "E12 F78FC3", "E13 B5006D", "E14 FFD1BA", "E15 F8C7C9",
        "E16 FFF3EB", "E17 FFE2EA", "E18 FFC7DB", "E19 FEBAD5", "E20 D8C7D1", "E21 BD9DA1", "E22 B785A1", "E23 937A8D",
        "E24 E1BCE8", "F1 FD957B", "F2 FC3D46", "F3 F74941", "F4 FC283C", "F5 E7002F", "F6 943630", "F7 971937",
        "F8 BC0028", "F9 E2677A", "F10 8A4526", "F11 5A2121", "F12 FD4E6A", "F13 F35744", "F14 FFA9AD", "F15 D30022",
        "F16 FEC2A6", "F17 E69C79", "F18 D37C46", "F19 C1444A", "F20 CD9391", "F21 F7B4C6", "F22 FDC0D0", "F23 F67E66",
        "F24 E698AA", "F25 E54B4F", "G1 FFE2CE", "G2 FFC4AA", "G3 F4C3A5", "G4 E1B383", "G5 EDB045", "G6 E99C17",
        "G7 9D5B3E", "G8 753832", "G9 E6B483", "G10 D98C39", "G11 E0C593", "G12 FFC890", "G13 B7714A", "G14 8D614C",
        "G15 FCF9E0", "G16 F2D9BA", "G17 78524B", "G18 FFE4CC", "G19 E07935", "G20 A94023", "G21 B88558", "H1 FDFBFF",
        "H2 FEFFFF", "H3 B6B1BA", "H4 89858C", "H5 48464E", "H6 2F2B2F", "H7 000000", "H8 E7D6DB", "H9 EDEDED",
        "H10 EEE9EA", "H11 CECDD5", "H12 FFF5ED", "H13 F5ECD2", "H14 CFD7D3", "H15 98A6A8", "H16 1D1414", "H17 F1EDED",
        "H18 FFFDF0", "H19 F6EFE2", "H20 949FA3", "H21 FFFBE1", "H22 CACAD4", "H23 9A9D94", "M1 BCC6B8", "M2 8AA386",
        "M3 697D80", "M4 E3D2BC", "M5 D0CCAA", "M6 B0A782", "M7 B4A497", "M8 B38281", "M9 A58767", "M10 C5B2BC",
        "M11 9F7594", "M12 644749", "M13 D19066", "M14 C77362", "M15 757D78"
        };

        List<BeadColor> colors = new ArrayList<BeadColor>(raw.length);
        for (String entry : raw) {
            String[] parts = entry.trim().split("\\s+");
            String code = parts[0];
            int rgb = Integer.parseInt(parts[1], 16);
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            String groupCode = code.replaceAll("[0-9]", "");
            String group = GROUP_NAME_BY_CODE.get(groupCode);
            if (group == null) {
                group = "其他";
            }
            BeadColor color = new BeadColor(code, group, r, g, b);
            colors.add(color);
            BY_CODE.put(code, color);
        }
        ALL = Collections.unmodifiableList(colors);
    }

    private MardPalette() {
    }

    public static List<BeadColor> all() {
        return ALL;
    }

    public static BeadColor byCode(String code) {
        return BY_CODE.get(code);
    }

    /** 在全部 221 色中寻找 Lab 距离最近的颜色。 */
    public static BeadColor nearest(int r, int g, int b) {
        double[] lab = rgbToLab(r, g, b);
        return nearest(lab[0], lab[1], lab[2]);
    }

    /** 在全部 221 色中寻找 Lab 距离最近的颜色。 */
    public static BeadColor nearest(double l, double a, double b) {
        BeadColor best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BeadColor color : ALL) {
            double distance = color.distanceTo(l, a, b);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = color;
            }
        }
        return best;
    }

    /** 在给定色板子集中寻找最近的颜色。 */
    public static BeadColor nearest(List<BeadColor> palette, int r, int g, int b) {
        double[] lab = rgbToLab(r, g, b);
        return nearest(palette, lab[0], lab[1], lab[2]);
    }

    /** 在给定色板子集中寻找最近的颜色。 */
    public static BeadColor nearest(List<BeadColor> palette, double l, double a, double b) {
        BeadColor best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BeadColor color : palette) {
            double distance = color.distanceTo(l, a, b);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = color;
            }
        }
        return best;
    }

    /** sRGB -> CIE Lab (D65)。 */
    public static double[] rgbToLab(int r, int g, int b) {
        double rr = srgbToLinear(r / 255.0);
        double gg = srgbToLinear(g / 255.0);
        double bb = srgbToLinear(b / 255.0);

        double x = rr * 0.4124564 + gg * 0.3575761 + bb * 0.1804375;
        double y = rr * 0.2126729 + gg * 0.7151522 + bb * 0.0721750;
        double z = rr * 0.0193339 + gg * 0.1191920 + bb * 0.9503041;

        double fx = labF(x / 0.95047);
        double fy = labF(y / 1.00000);
        double fz = labF(z / 1.08883);

        double l = 116.0 * fy - 16.0;
        double a = 500.0 * (fx - fy);
        double bb2 = 200.0 * (fy - fz);
        return new double[]{l, a, bb2};
    }

    private static double srgbToLinear(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double labF(double t) {
        return t > 0.008856 ? Math.cbrt(t) : (7.787 * t + 16.0 / 116.0);
    }
}
