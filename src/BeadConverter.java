import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 把普通图片转换为 MARD 拼豆图案。
 *
 * 处理流程：区域平均缩放 -> Lab 色彩聚类 -> 映射到 MARD 221 色 ->
 * （可选）Floyd-Steinberg 抖动。
 */
public final class BeadConverter {

    /** 转换参数。 */
    public static final class Options {
        public int columns = 58;
        public int maxColors = 32;
        public boolean dither = false;
        public boolean keepTransparent = true;
        public double alphaThreshold = 0.36;

        public Options copy() {
            Options copy = new Options();
            copy.columns = columns;
            copy.maxColors = maxColors;
            copy.dither = dither;
            copy.keepTransparent = keepTransparent;
            copy.alphaThreshold = alphaThreshold;
            return copy;
        }
    }

    /** 某一种颜色的用量。 */
    public static final class Usage {
        public final MardPalette.BeadColor color;
        public final int count;

        Usage(MardPalette.BeadColor color, int count) {
            this.color = color;
            this.count = count;
        }
    }

    /** 转换完成的图案。colorIndex 为 -1 表示该格不放豆。 */
    public static final class Pattern {
        public final int columns;
        public final int rows;
        public final int[][] colorIndex;
        public final List<MardPalette.BeadColor> palette;
        public final List<Usage> usage;
        public final int beadCount;
        public final int emptyCount;

        Pattern(int columns, int rows, int[][] colorIndex,
                List<MardPalette.BeadColor> palette, List<Usage> usage,
                int beadCount, int emptyCount) {
            this.columns = columns;
            this.rows = rows;
            this.colorIndex = colorIndex;
            this.palette = palette;
            this.usage = usage;
            this.beadCount = beadCount;
            this.emptyCount = emptyCount;
        }

        public MardPalette.BeadColor colorAt(int x, int y) {
            if (x < 0 || y < 0 || x >= columns || y >= rows) {
                return null;
            }
            int index = colorIndex[y][x];
            return index < 0 ? null : palette.get(index);
        }

        public boolean isEmptyCell(int x, int y) {
            return colorIndex[y][x] < 0;
        }

        public int colorCount() {
            return palette.size();
        }

        public int totalCells() {
            return columns * rows;
        }
    }

    private static final class Grid {
        final int columns;
        final int rows;
        final int[][] rgb;
        final boolean[][] empty;

        Grid(int columns, int rows) {
            this.columns = columns;
            this.rows = rows;
            this.rgb = new int[rows][columns];
            this.empty = new boolean[rows][columns];
        }
    }

    private static final class ColorPoint {
        final double l;
        final double a;
        final double b;
        final int r;
        final int g;
        final int blue;
        final int weight;

        ColorPoint(int rgb, int weight) {
            this.r = (rgb >> 16) & 0xFF;
            this.g = (rgb >> 8) & 0xFF;
            this.blue = rgb & 0xFF;
            this.weight = weight;
            double[] lab = MardPalette.rgbToLab(r, g, blue);
            this.l = lab[0];
            this.a = lab[1];
            this.b = lab[2];
        }
    }

    private BeadConverter() {
    }

    /** 读取图片（包含手机 JPEG 的方向校正）；遇到无法识别的文件返回 null。 */
    public static BufferedImage loadImage(File file) throws IOException {
        return ImageLoader.load(file);
    }

    /** 执行一次完整转换。 */
    public static Pattern convert(BufferedImage source, Options options) {
        if (source == null) {
            throw new IllegalArgumentException("source image is null");
        }
        Options opts = options.copy();
        int columns = Math.max(1, Math.min(400, opts.columns));
        int rows = (int) Math.round(source.getHeight() * (columns / (double) source.getWidth()));
        rows = Math.max(1, Math.min(1200, rows));

        Grid grid = resize(source, columns, rows, opts.keepTransparent, opts.alphaThreshold);
        return makePattern(grid, opts);
    }

    private static Pattern makePattern(Grid grid, Options options) {
        Map<Integer, Integer> histogram = new LinkedHashMap<Integer, Integer>();
        int beadCount = 0;
        int emptyCount = 0;
        for (int y = 0; y < grid.rows; y++) {
            for (int x = 0; x < grid.columns; x++) {
                if (grid.empty[y][x]) {
                    emptyCount++;
                    continue;
                }
                beadCount++;
                Integer rgb = Integer.valueOf(grid.rgb[y][x] & 0xFFFFFF);
                Integer count = histogram.get(rgb);
                histogram.put(rgb, Integer.valueOf(count == null ? 1 : count.intValue() + 1));
            }
        }

        if (beadCount == 0) {
            return new Pattern(grid.columns, grid.rows, new int[grid.rows][grid.columns],
                    Collections.<MardPalette.BeadColor>emptyList(),
                    Collections.<Usage>emptyList(), 0, grid.rows * grid.columns);
        }

        List<ColorPoint> points = new ArrayList<ColorPoint>(histogram.size());
        for (Map.Entry<Integer, Integer> entry : histogram.entrySet()) {
            points.add(new ColorPoint(entry.getKey().intValue(), entry.getValue().intValue()));
        }

        int maxColors = Math.max(1, Math.min(MardPalette.all().size(), options.maxColors));
        List<MardPalette.BeadColor> palette = choosePalette(points, maxColors);
        int[][] colorIndex = new int[grid.rows][grid.columns];

        if (options.dither) {
            ditherToPalette(grid, palette, colorIndex);
        } else {
            Map<Integer, Integer> nearestCache = new HashMap<Integer, Integer>();
            for (int y = 0; y < grid.rows; y++) {
                for (int x = 0; x < grid.columns; x++) {
                    if (grid.empty[y][x]) {
                        colorIndex[y][x] = -1;
                        continue;
                    }
                    int rgb = grid.rgb[y][x] & 0xFFFFFF;
                    Integer index = nearestCache.get(Integer.valueOf(rgb));
                    if (index == null) {
                        MardPalette.BeadColor nearest = MardPalette.nearest(palette,
                                (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
                        index = Integer.valueOf(palette.indexOf(nearest));
                        nearestCache.put(Integer.valueOf(rgb), index);
                    }
                    colorIndex[y][x] = index.intValue();
                }
            }
        }

        int[] counts = new int[palette.size()];
        for (int y = 0; y < grid.rows; y++) {
            for (int x = 0; x < grid.columns; x++) {
                int index = colorIndex[y][x];
                if (index >= 0) {
                    counts[index]++;
                }
            }
        }

        List<Integer> alive = new ArrayList<Integer>();
        List<Usage> usage = new ArrayList<Usage>();
        for (int i = 0; i < palette.size(); i++) {
            if (counts[i] > 0) {
                alive.add(Integer.valueOf(i));
                usage.add(new Usage(palette.get(i), counts[i]));
            }
        }
        Collections.sort(usage, new Comparator<Usage>() {
            @Override
            public int compare(Usage o1, Usage o2) {
                if (o1.count != o2.count) {
                    return o2.count - o1.count;
                }
                return o1.color.code.compareTo(o2.color.code);
            }
        });

        // 去掉最终没有使用的颜色，并重建索引。
        final int[] remap = new int[palette.size()];
        for (int i = 0; i < remap.length; i++) {
            remap[i] = -1;
        }
        List<MardPalette.BeadColor> usedPalette = new ArrayList<MardPalette.BeadColor>(alive.size());
        for (int i = 0; i < alive.size(); i++) {
            int oldIndex = alive.get(i).intValue();
            remap[oldIndex] = i;
            usedPalette.add(palette.get(oldIndex));
        }
        for (int y = 0; y < grid.rows; y++) {
            for (int x = 0; x < grid.columns; x++) {
                if (colorIndex[y][x] >= 0) {
                    colorIndex[y][x] = remap[colorIndex[y][x]];
                }
            }
        }

        return new Pattern(grid.columns, grid.rows, colorIndex, usedPalette,
                usage, beadCount, emptyCount);
    }

    /**
     * 贪心地从 MARD 221 色中挑选色板：每一步选择能最大程度降低整体
     * 加权 Lab 误差的颜色。这样得到的色板直接面向最终用量，
     * 比「聚类后各自吸附色号」更不容易把深蓝和深棕都并成灰色。
     */
    private static List<MardPalette.BeadColor> choosePalette(List<ColorPoint> points, int maxColors) {
        List<MardPalette.BeadColor> all = MardPalette.all();
        List<MardPalette.BeadColor> chosen = new ArrayList<MardPalette.BeadColor>();
        double[] bestDistance = new double[points.size()];
        for (int i = 0; i < bestDistance.length; i++) {
            bestDistance[i] = Double.MAX_VALUE;
        }

        int target = Math.min(maxColors, all.size());
        for (int step = 0; step < target; step++) {
            MardPalette.BeadColor bestColor = null;
            double bestScore = -1;

            for (MardPalette.BeadColor candidate : all) {
                if (chosen.contains(candidate)) {
                    continue;
                }
                if (step == 0) {
                    // 第一颗豆：让所有像素到它的加权误差之和最小。
                    double error = 0;
                    for (int i = 0; i < points.size(); i++) {
                        ColorPoint point = points.get(i);
                        error += candidate.distanceTo(point.l, point.a, point.b) * point.weight;
                    }
                    if (bestColor == null || error < bestScore) {
                        bestScore = error;
                        bestColor = candidate;
                    }
                } else {
                    // 后续每颗豆：选择能最大幅度减少当前总误差的颜色。
                    double gain = 0;
                    for (int i = 0; i < points.size(); i++) {
                        ColorPoint point = points.get(i);
                        double distance = candidate.distanceTo(point.l, point.a, point.b);
                        if (distance < bestDistance[i]) {
                            gain += (bestDistance[i] - distance) * point.weight;
                        }
                    }
                    if (gain > bestScore) {
                        bestScore = gain;
                        bestColor = candidate;
                    }
                }
            }

            if (bestColor == null) {
                break;
            }
            if (step > 0 && bestScore <= 1.0e-7) {
                break;
            }
            chosen.add(bestColor);
            for (int i = 0; i < points.size(); i++) {
                ColorPoint point = points.get(i);
                double distance = bestColor.distanceTo(point.l, point.a, point.b);
                if (distance < bestDistance[i]) {
                    bestDistance[i] = distance;
                }
            }
        }

        if (chosen.isEmpty()) {
            ColorPoint first = points.get(0);
            chosen.add(MardPalette.nearest(first.r, first.g, first.blue));
        }
        return chosen;
    }

    private static void ditherToPalette(Grid grid, List<MardPalette.BeadColor> palette, int[][] colorIndex) {
        float[][] r = new float[grid.rows][grid.columns];
        float[][] g = new float[grid.rows][grid.columns];
        float[][] b = new float[grid.rows][grid.columns];
        for (int y = 0; y < grid.rows; y++) {
            for (int x = 0; x < grid.columns; x++) {
                int rgb = grid.rgb[y][x];
                r[y][x] = (rgb >> 16) & 0xFF;
                g[y][x] = (rgb >> 8) & 0xFF;
                b[y][x] = rgb & 0xFF;
                if (grid.empty[y][x]) {
                    colorIndex[y][x] = -1;
                }
            }
        }

        for (int y = 0; y < grid.rows; y++) {
            int direction = (y & 1) == 0 ? 1 : -1;
            int start = direction > 0 ? 0 : grid.columns - 1;
            int end = direction > 0 ? grid.columns : -1;
            for (int x = start; x != end; x += direction) {
                if (grid.empty[y][x]) {
                    continue;
                }
                int rr = clamp(Math.round(r[y][x]));
                int gg = clamp(Math.round(g[y][x]));
                int bb = clamp(Math.round(b[y][x]));
                MardPalette.BeadColor nearest = MardPalette.nearest(palette, rr, gg, bb);
                colorIndex[y][x] = palette.indexOf(nearest);

                float er = r[y][x] - nearest.r;
                float eg = g[y][x] - nearest.g;
                float eb = b[y][x] - nearest.b;

                spread(r, g, b, grid, x + direction, y, er, eg, eb, 7f / 16f);
                spread(r, g, b, grid, x - direction, y + 1, er, eg, eb, 3f / 16f);
                spread(r, g, b, grid, x, y + 1, er, eg, eb, 5f / 16f);
                spread(r, g, b, grid, x + direction, y + 1, er, eg, eb, 1f / 16f);
            }
        }
    }

    private static void spread(float[][] r, float[][] g, float[][] b, Grid grid,
            int x, int y, float er, float eg, float eb, float factor) {
        if (x < 0 || y < 0 || x >= grid.columns || y >= grid.rows || grid.empty[y][x]) {
            return;
        }
        r[y][x] += er * factor;
        g[y][x] += eg * factor;
        b[y][x] += eb * factor;
    }

    private static int clamp(int value) {
        if (value < 0) {
            return 0;
        }
        return value > 255 ? 255 : value;
    }

    /** 可分离的区域平均缩放，保留透明覆盖率。 */
    private static Grid resize(BufferedImage source, int outW, int outH,
            boolean keepTransparent, double alphaThreshold) {
        BufferedImage image = limitSourceSize(source, 2600);
        int w = image.getWidth();
        int h = image.getHeight();
        int[] pixels = image.getRGB(0, 0, w, h, null, 0, w);

        Grid grid = new Grid(outW, outH);
        float[] horizontalA = new float[outW * h];
        float[] horizontalR = new float[outW * h];
        float[] horizontalG = new float[outW * h];
        float[] horizontalB = new float[outW * h];

        double scaleX = w / (double) outW;
        for (int y = 0; y < h; y++) {
            int rowOffset = y * w;
            for (int ox = 0; ox < outW; ox++) {
                double x0 = ox * scaleX;
                double x1 = Math.min(w, (ox + 1) * scaleX);
                double span = Math.max(1.0e-9, x1 - x0);
                int ix0 = (int) Math.floor(x0);
                int ix1 = Math.min(w - 1, (int) Math.ceil(x1) - 1);
                double sumA = 0, sumR = 0, sumG = 0, sumB = 0;
                for (int ix = ix0; ix <= ix1; ix++) {
                    double overlap = Math.min(x1, ix + 1.0) - Math.max(x0, ix);
                    if (overlap <= 0) {
                        continue;
                    }
                    int argb = pixels[rowOffset + ix];
                    double alpha = ((argb >>> 24) & 0xFF) / 255.0;
                    double rr = (argb >> 16) & 0xFF;
                    double gg = (argb >> 8) & 0xFF;
                    double bb = argb & 0xFF;
                    if (!keepTransparent) {
                        rr = rr * alpha + 255.0 * (1.0 - alpha);
                        gg = gg * alpha + 255.0 * (1.0 - alpha);
                        bb = bb * alpha + 255.0 * (1.0 - alpha);
                        alpha = 1.0;
                    }
                    sumA += alpha * overlap;
                    sumR += rr * alpha * overlap;
                    sumG += gg * alpha * overlap;
                    sumB += bb * alpha * overlap;
                }
                int index = y * outW + ox;
                horizontalA[index] = (float) (sumA / span);
                horizontalR[index] = (float) (sumR / span);
                horizontalG[index] = (float) (sumG / span);
                horizontalB[index] = (float) (sumB / span);
            }
        }

        double scaleY = h / (double) outH;
        for (int oy = 0; oy < outH; oy++) {
            double y0 = oy * scaleY;
            double y1 = Math.min(h, (oy + 1) * scaleY);
            double span = Math.max(1.0e-9, y1 - y0);
            int iy0 = (int) Math.floor(y0);
            int iy1 = Math.min(h - 1, (int) Math.ceil(y1) - 1);
            for (int ox = 0; ox < outW; ox++) {
                double sumA = 0, sumR = 0, sumG = 0, sumB = 0;
                for (int iy = iy0; iy <= iy1; iy++) {
                    double overlap = Math.min(y1, iy + 1.0) - Math.max(y0, iy);
                    if (overlap <= 0) {
                        continue;
                    }
                    int index = iy * outW + ox;
                    sumA += horizontalA[index] * overlap;
                    sumR += horizontalR[index] * overlap;
                    sumG += horizontalG[index] * overlap;
                    sumB += horizontalB[index] * overlap;
                }
                double alpha = sumA / span;
                if (keepTransparent && alpha < alphaThreshold) {
                    grid.empty[oy][ox] = true;
                    grid.rgb[oy][ox] = 0xFFFFFF;
                    continue;
                }
                if (alpha <= 1.0e-9) {
                    grid.empty[oy][ox] = true;
                    grid.rgb[oy][ox] = 0xFFFFFF;
                    continue;
                }
                int rr = clamp((int) Math.round((sumR / span) / alpha));
                int gg = clamp((int) Math.round((sumG / span) / alpha));
                int bb = clamp((int) Math.round((sumB / span) / alpha));
                grid.rgb[oy][ox] = (rr << 16) | (gg << 8) | bb;
            }
        }
        return grid;
    }

    private static BufferedImage limitSourceSize(BufferedImage source, int maxSide) {
        int w = source.getWidth();
        int h = source.getHeight();
        if (Math.max(w, h) <= maxSide) {
            return source;
        }
        double scale = maxSide / (double) Math.max(w, h);
        int nw = Math.max(1, (int) Math.round(w * scale));
        int nh = Math.max(1, (int) Math.round(h * scale));
        BufferedImage scaled = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, nw, nh, null);
        g.dispose();
        return scaled;
    }
}