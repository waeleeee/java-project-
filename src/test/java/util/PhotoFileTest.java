package util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class PhotoFileTest {
    /** Red on the left half, blue on the right half. */
    private static byte[] picture(int width, int height, String format) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, width / 2, height);
        graphics.setColor(Color.BLUE);
        graphics.fillRect(width / 2, 0, width - width / 2, height);
        graphics.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    /** Adds the note a phone writes when it was held upright (orientation 6). */
    private static byte[] heldUpright(byte[] jpeg) {
        byte[] exif = {(byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0, 'M', 'M', 0, 42, 0, 0, 0, 8,
                0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0, 0, 0, 0, 0};
        byte[] result = new byte[jpeg.length + exif.length];
        System.arraycopy(jpeg, 0, result, 0, 2);
        System.arraycopy(exif, 0, result, 2, exif.length);
        System.arraycopy(jpeg, 2, result, 2 + exif.length, jpeg.length - 2);
        return result;
    }

    private static BufferedImage read(byte[] file) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(file));
    }

    @Test
    void largePhotosAreReducedAndSavedAsJpeg() throws IOException {
        PhotoFile photo = PhotoFile.of(picture(3000, 1500, "png"));
        assertEquals(1600, read(photo.image()).getWidth());
        assertEquals(800, read(photo.image()).getHeight());
        assertEquals(320, read(photo.thumbnail()).getWidth());
        assertEquals((byte) 0xFF, photo.image()[0]);
        assertEquals((byte) 0xD8, photo.image()[1]);
    }

    @Test
    void smallPhotosAreNeverEnlarged() throws IOException {
        assertEquals(400, read(PhotoFile.of(picture(400, 300, "jpg")).image()).getWidth());
    }

    @Test
    void phonePhotosAreTurnedUpright() throws IOException {
        byte[] upload = heldUpright(picture(600, 400, "jpg"));
        assertEquals(6, PhotoFile.orientation(upload));
        BufferedImage image = read(PhotoFile.of(upload).image());
        assertEquals(400, image.getWidth());
        assertEquals(600, image.getHeight());
        assertTrue(new Color(image.getRGB(200, 50)).getRed() > 200, "the left side becomes the top");
        assertTrue(new Color(image.getRGB(200, 550)).getBlue() > 200);
    }

    @Test
    void anythingElseIsRefusedWithAClearMessage() throws IOException {
        byte[] gif = picture(400, 300, "gif");
        byte[] cut = java.util.Arrays.copyOf(picture(400, 300, "jpg"), 30);
        for (byte[] file : new byte[][] {gif, cut, new byte[0], "<script>alert(1)</script>".getBytes(),
                picture(100, 100, "png"), new byte[PhotoFile.MAX_BYTES + 1]}) {
            assertTrue(assertThrows(IllegalArgumentException.class, () -> PhotoFile.of(file)).getMessage()
                    .startsWith("The photo"));
        }
    }
}
