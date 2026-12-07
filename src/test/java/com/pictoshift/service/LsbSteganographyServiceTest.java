package com.pictoshift.service;

import com.pictoshift.exception.InvalidImageException;
import com.pictoshift.exception.SteganographyException;
import com.pictoshift.model.ConvertedImage;
import com.pictoshift.model.ImageFormat;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LsbSteganographyServiceTest {

    private final ImageConversionService conversionService = new ImageIoConversionService();
    private final LsbSteganographyService service = new LsbSteganographyService(conversionService);

    @Test
    void hidesAndReadsText() {
        String message = "Привет, PictoShift!";

        ConvertedImage hidden = service.embed(png(64, 48), "photo.png", message);

        assertEquals(ImageFormat.PNG, hidden.format());
        assertEquals("photo.png", hidden.filename());
        assertEquals(message, service.extract(new ByteArrayInputStream(hidden.content())));
    }

    @Test
    void readsUnicodeText() {
        String message = "Кириллица, 中文, 🐱 и перенос\nстроки";

        ConvertedImage hidden = service.embed(png(64, 48), "photo.png", message);

        assertEquals(message, service.extract(new ByteArrayInputStream(hidden.content())));
    }

    @Test
    void acceptsNonPngSource() {
        String message = "спрятано в jpeg";

        ConvertedImage hidden = service.embed(jpeg(64, 48), "photo.jpg", message);

        assertEquals(ImageFormat.PNG, hidden.format());
        assertEquals("photo.png", hidden.filename());
        assertEquals(message, service.extract(new ByteArrayInputStream(hidden.content())));
    }

    @Test
    void acceptsGrayscaleSource() {
        String message = "серая картинка";
        BufferedImage gray = new BufferedImage(64, 48, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = gray.createGraphics();
        try {
            graphics.setColor(new Color(120, 120, 120));
            graphics.fillRect(0, 0, 64, 48);
        } finally {
            graphics.dispose();
        }

        ConvertedImage hidden = service.embed(encode(gray, "png"), "gray.png", message);

        assertEquals(message, service.extract(new ByteArrayInputStream(hidden.content())));
    }

    @Test
    void keepsImageSizeAndPixelsAlmostIntact() throws IOException {
        byte[] source = pngBytes(64, 48);
        ConvertedImage plain = conversionService.convert(new ByteArrayInputStream(source), "photo.png", "png");
        ConvertedImage hidden = service.embed(new ByteArrayInputStream(source), "photo.png", "текст");

        BufferedImage before = ImageIO.read(new ByteArrayInputStream(plain.content()));
        BufferedImage after = ImageIO.read(new ByteArrayInputStream(hidden.content()));
        assertNotNull(before);
        assertNotNull(after);
        assertEquals(before.getWidth(), after.getWidth());
        assertEquals(before.getHeight(), after.getHeight());

        for (int y = 0; y < before.getHeight(); y++) {
            for (int x = 0; x < before.getWidth(); x++) {
                int left = before.getRGB(x, y);
                int right = after.getRGB(x, y);
                assertEquals(left >>> 24, right >>> 24, "Альфа-канал изменился в " + x + "," + y);

                for (int shift : new int[]{16, 8, 0}) {
                    int difference = Math.abs(((left >> shift) & 0xFF) - ((right >> shift) & 0xFF));
                    assertTrue(difference <= 1, "Канал изменился больше чем на 1 в " + x + "," + y);
                }
            }
        }
    }

    @Test
    void keepsTransparency() throws IOException {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(10, 20, 30, 128));
            graphics.fillRect(0, 0, 32, 32);
        } finally {
            graphics.dispose();
        }

        ConvertedImage hidden = service.embed(encode(image, "png"), "alpha.png", "прозрачность");

        BufferedImage result = ImageIO.read(new ByteArrayInputStream(hidden.content()));
        assertNotNull(result);
        assertTrue(result.getColorModel().hasAlpha());
        assertEquals(128, (result.getRGB(0, 0) >>> 24));
        assertEquals("прозрачность", service.extract(new ByteArrayInputStream(hidden.content())));
    }

    @Test
    void fillsAvailableCapacityExactly() {
        // 8×8 пикселей = 24 байта, из них 7 байт занимает заголовок
        String message = "a".repeat(17);

        ConvertedImage hidden = service.embed(png(8, 8), "small.png", message);

        assertEquals(message, service.extract(new ByteArrayInputStream(hidden.content())));
    }

    @Test
    void rejectsMessageThatDoesNotFit() {
        SteganographyException exception = assertThrows(
                SteganographyException.class,
                () -> service.embed(png(8, 8), "small.png", "a".repeat(18))
        );

        assertTrue(exception.getMessage().contains("не помещается"));
    }

    @Test
    void rejectsEmptyMessage() {
        assertThrows(
                SteganographyException.class,
                () -> service.embed(png(16, 16), "photo.png", "   ")
        );
    }

    @Test
    void reportsMissingMessage() {
        SteganographyException exception = assertThrows(
                SteganographyException.class,
                () -> service.extract(png(64, 48))
        );

        assertTrue(exception.getMessage().contains("нет скрытого сообщения"));
    }

    @Test
    void rejectsNonPngOnExtract() {
        SteganographyException exception = assertThrows(
                SteganographyException.class,
                () -> service.extract(jpeg(64, 48))
        );

        assertTrue(exception.getMessage().contains("только для PNG"));
    }

    @Test
    void rejectsBrokenPng() {
        byte[] broken = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01};

        assertThrows(
                InvalidImageException.class,
                () -> service.extract(new ByteArrayInputStream(broken))
        );
    }

    private ByteArrayInputStream png(int width, int height) {
        return new ByteArrayInputStream(pngBytes(width, height));
    }

    private byte[] pngBytes(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(0, 128, 255, 255));
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }
        return write(image, "png");
    }

    private ByteArrayInputStream jpeg(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(200, 100, 50));
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }
        return encode(image, "jpeg");
    }

    private ByteArrayInputStream encode(BufferedImage image, String format) {
        return new ByteArrayInputStream(write(image, format));
    }

    private byte[] write(BufferedImage image, String format) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            assertTrue(ImageIO.write(image, format, output));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        return output.toByteArray();
    }
}
