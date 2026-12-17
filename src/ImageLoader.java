import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import javax.imageio.ImageIO;

/**
 * 图片读取与 JPEG EXIF 方向校正。
 *
 * ImageIO 本身不会应用手机照片常见的 EXIF Orientation 标记，
 * 这里读取 APP1 中的 Orientation 后把图片翻转到正确方向。
 */
public final class ImageLoader {

    private ImageLoader() {
    }

    public static BufferedImage load(File file) throws IOException {
        ImageIO.setUseCache(false);
        BufferedImage image = ImageIO.read(file);
        if (image == null) {
            return null;
        }
        int orientation = readJpegOrientation(file);
        if (orientation > 1 && orientation <= 8) {
            return applyOrientation(image, orientation);
        }
        return image;
    }

    static BufferedImage applyOrientation(BufferedImage source, int orientation) {
        int w = source.getWidth();
        int h = source.getHeight();
        boolean swap = orientation >= 5 && orientation <= 8;
        int outW = swap ? h : w;
        int outH = swap ? w : h;

        AffineTransform transform;
        switch (orientation) {
            case 2: // 水平镜像
                transform = new AffineTransform(-1, 0, 0, 1, w, 0);
                break;
            case 3: // 旋转 180°
                transform = new AffineTransform(-1, 0, 0, -1, w, h);
                break;
            case 4: // 垂直镜像
                transform = new AffineTransform(1, 0, 0, -1, 0, h);
                break;
            case 5: // 沿主对角线转置
                transform = new AffineTransform(0, 1, 1, 0, 0, 0);
                break;
            case 6: // 顺时针旋转 90°
                transform = new AffineTransform(0, 1, -1, 0, h, 0);
                break;
            case 7: // 沿副对角线转置
                transform = new AffineTransform(0, -1, -1, 0, h, w);
                break;
            case 8: // 逆时针旋转 90°
                transform = new AffineTransform(0, -1, 1, 0, 0, w);
                break;
            default:
                return source;
        }

        BufferedImage result = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setTransform(transform);
        g.drawImage(source, 0, 0, null);
        g.dispose();
        return result;
    }

    /**
     * 从 JPEG APP1/EXIF 中读取 Orientation，失败时返回 1。
     */
    static int readJpegOrientation(File file) {
        try {
            FileInputStream in = new FileInputStream(file);
            try {
                if (in.read() != 0xFF || in.read() != 0xD8) {
                    return 1;
                }
            } finally {
                in.close();
            }
            byte[] data = Files.readAllBytes(file.toPath());
            return readJpegOrientation(data);
        } catch (Exception ignored) {
            return 1;
        }
    }

    static int readJpegOrientation(byte[] data) {
        if (data.length < 4 || (data[0] & 0xFF) != 0xFF || (data[1] & 0xFF) != 0xD8) {
            return 1;
        }
        int pos = 2;
        while (pos + 4 <= data.length) {
            // JPEG 允许在标记前填充多个 0xFF 字节。
            while (pos < data.length && (data[pos] & 0xFF) == 0xFF) {
                pos++;
            }
            if (pos >= data.length) {
                break;
            }
            int marker = data[pos] & 0xFF;
            pos++;
            if (marker == 0xD9 || marker == 0xDA) {
                break; // 图像结束或开始扫描，后面不会再有 APP1。
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
                continue; // 无长度字段的标记。
            }
            if (pos + 2 > data.length) {
                break;
            }
            int segmentLength = ((data[pos] & 0xFF) << 8) | (data[pos + 1] & 0xFF);
            if (segmentLength < 2 || pos + segmentLength > data.length) {
                break;
            }
            int payload = pos + 2;
            int payloadLength = segmentLength - 2;
            if (marker == 0xE1 && payloadLength >= 6
                    && data[payload] == 'E' && data[payload + 1] == 'x'
                    && data[payload + 2] == 'i' && data[payload + 3] == 'f'
                    && data[payload + 4] == 0 && data[payload + 5] == 0) {
                return parseTiffOrientation(data, payload + 6, payload + payloadLength);
            }
            pos += segmentLength;
        }
        return 1;
    }

    private static int parseTiffOrientation(byte[] data, int tiff, int end) {
        if (tiff + 8 > end || end > data.length) {
            return 1;
        }
        boolean little;
        if (data[tiff] == 'I' && data[tiff + 1] == 'I') {
            little = true;
        } else if (data[tiff] == 'M' && data[tiff + 1] == 'M') {
            little = false;
        } else {
            return 1;
        }
        if (readU16(data, tiff + 2, little) != 42) {
            return 1;
        }
        long ifdOffset = readU32(data, tiff + 4, little);
        long ifd = tiff + ifdOffset;
        if (ifdOffset < 8 || ifd + 2 > end) {
            return 1;
        }
        int count = readU16(data, (int) ifd, little);
        for (int i = 0; i < count; i++) {
            long entry = ifd + 2L + i * 12L;
            if (entry + 12 > end) {
                return 1;
            }
            int tag = readU16(data, (int) entry, little);
            if (tag == 0x0112) {
                int type = readU16(data, (int) entry + 2, little);
                long valueCount = readU32(data, (int) entry + 4, little);
                if (type != 3 || valueCount < 1) {
                    return 1;
                }
                int value = readU16(data, (int) entry + 8, little);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }

    private static int readU16(byte[] data, int offset, boolean little) {
        if (offset < 0 || offset + 2 > data.length) {
            return 0;
        }
        int b0 = data[offset] & 0xFF;
        int b1 = data[offset + 1] & 0xFF;
        return little ? (b0 | (b1 << 8)) : ((b0 << 8) | b1);
    }

    private static long readU32(byte[] data, int offset, boolean little) {
        if (offset < 0 || offset + 4 > data.length) {
            return 0;
        }
        int b0 = data[offset] & 0xFF;
        int b1 = data[offset + 1] & 0xFF;
        int b2 = data[offset + 2] & 0xFF;
        int b3 = data[offset + 3] & 0xFF;
        if (little) {
            return (b0 | (b1 << 8) | (b2 << 16) | ((long) b3 << 24)) & 0xFFFFFFFFL;
        }
        return (((long) b0 << 24) | (b1 << 16) | (b2 << 8) | b3) & 0xFFFFFFFFL;
    }
}