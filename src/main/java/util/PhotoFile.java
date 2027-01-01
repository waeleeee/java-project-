package util;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Turns an uploaded file into two clean JPEG images. The uploaded bytes are never stored or served: the picture is
 * decoded and drawn again, which rejects files that are not images and drops hidden data such as the GPS position.
 */
public record PhotoFile(byte[] image, byte[] thumbnail) {
    public static final int MAX_BYTES = 10 * 1024 * 1024;
    static final int IMAGE_SIDE = 1600;
    static final int THUMBNAIL_SIDE = 320;
    private static final int MIN_SIDE = 200;
    private static final long MAX_PIXELS = 80_000_000L;
    private static final String NOT_A_PHOTO = "The photo must be a JPG or PNG picture";

    public static PhotoFile of(byte[] upload) {
        if (upload.length > MAX_BYTES) {
            throw new IllegalArgumentException("The photo is too large: 10 MB at most");
        }
        BufferedImage picture = upright(decode(upload), orientation(upload));
        return new PhotoFile(jpeg(shrink(picture, IMAGE_SIDE)), jpeg(shrink(picture, THUMBNAIL_SIDE)));
    }

    private static BufferedImage decode(byte[] upload) {
        try (MemoryCacheImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            ImageReader reader = readers.hasNext() ? readers.next() : null;
            if (reader == null) {
                throw new IllegalArgumentException(NOT_A_PHOTO);
            }
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw new IllegalArgumentException(NOT_A_PHOTO);
                }
                reader.setInput(in, true, true);
                // Read the size first: a small file can announce a picture that would fill the memory.
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (Math.min(width, height) < MIN_SIDE) {
                    throw new IllegalArgumentException("The photo is too small: at least 200 x 200 pixels");
                }
                if ((long) width * height > MAX_PIXELS) {
                    throw new IllegalArgumentException("The photo has too many pixels");
                }
                int step = Math.max(1, Math.max(width, height) / (2 * IMAGE_SIDE));
                ImageReadParam options = reader.getDefaultReadParam();
                options.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, options);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IndexOutOfBoundsException | NegativeArraySizeException e) {
            throw new IllegalArgumentException(NOT_A_PHOTO);
        }
    }

    /** Draws the picture at the wanted size, halving it step by step to keep details sharp. */
    private static BufferedImage shrink(BufferedImage source, int side) {
        double scale = Math.min(1, (double) side / Math.max(source.getWidth(), source.getHeight()));
        int width = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage current = source;
        while (current.getWidth() > 2 * width) {
            current = draw(current, current.getWidth() / 2, current.getHeight() / 2);
        }
        return draw(current, width, height);
    }

    private static BufferedImage draw(BufferedImage source, int width, int height) {
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source, 0, 0, width, height, Color.WHITE, null);
        graphics.dispose();
        return target;
    }

    /** Phones store the picture as the sensor saw it and only note how the phone was held (EXIF values 1 to 8). */
    private static BufferedImage upright(BufferedImage source, int orientation) {
        if (orientation < 2 || orientation > 8) {
            return source;
        }
        double w = source.getWidth();
        double h = source.getHeight();
        AffineTransform turn = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            default -> new AffineTransform(0, -1, 1, 0, 0, w);
        };
        boolean sideways = orientation >= 5;
        BufferedImage target = new BufferedImage((int) (sideways ? h : w), (int) (sideways ? w : h),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.drawImage(source, turn, null);
        graphics.dispose();
        return target;
    }

    /** Reads tag 0x0112 of the EXIF block of a JPEG file; 1 (upright) when it is absent or unreadable. */
    static int orientation(byte[] file) {
        if (file.length < 4 || u8(file, 0) != 0xFF || u8(file, 1) != 0xD8) {
            return 1;
        }
        try {
            int at = 2;
            while (u8(file, at) == 0xFF && u8(file, at + 1) != 0xDA) {
                int length = u8(file, at + 2) << 8 | u8(file, at + 3);
                if (u8(file, at + 1) == 0xE1 && u8(file, at + 4) == 'E' && u8(file, at + 5) == 'x') {
                    int tiff = at + 10;
                    boolean little = u8(file, tiff) == 'I';
                    int entries = tiff + number(file, tiff + 4, 4, little);
                    for (int i = 0; i < number(file, entries, 2, little); i++) {
                        int entry = entries + 2 + 12 * i;
                        if (number(file, entry, 2, little) == 0x0112) {
                            return number(file, entry + 8, 2, little);
                        }
                    }
                    return 1;
                }
                at += 2 + Math.max(2, length);
            }
        } catch (IndexOutOfBoundsException damaged) {
            return 1;
        }
        return 1;
    }

    private static int u8(byte[] file, int at) {
        return file[at] & 0xFF;
    }

    private static int number(byte[] file, int at, int bytes, boolean little) {
        int value = 0;
        for (int i = 0; i < bytes; i++) {
            value = value << 8 | u8(file, at + (little ? bytes - 1 - i : i));
        }
        return value;
    }

    private static byte[] jpeg(BufferedImage picture) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream out = new MemoryCacheImageOutputStream(bytes)) {
            ImageWriteParam options = writer.getDefaultWriteParam();
            options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            options.setCompressionQuality(0.85f);
            writer.setOutput(out);
            writer.write(null, new IIOImage(picture, null, null), options);
        } catch (IOException e) {
            throw new IllegalStateException("The photo could not be saved", e);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
