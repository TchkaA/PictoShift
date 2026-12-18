package com.pictoshift.service;

import com.pictoshift.model.ConvertedImage;
import com.pictoshift.model.ImageFormat;
import com.pictoshift.model.Watermark;
import com.pictoshift.model.WatermarkPosition;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

class Graphics2DWatermarkServiceTest {

    private static final int WIDTH = 200;
    private static final int HEIGHT = 160;

    private final ImageConversionService conversionService = new ImageIoConversionService();
    private final Graphics2DWatermarkService service = new Graphics2DWatermarkService(conversionService);

    @Test
    void appliesWatermarkAndKeepsSize() throws IOException {
        ConvertedImage result = service.apply(png(), "photo.png", watermark(WatermarkPosition.BOTTOM_RIGHT));

        assertEquals(ImageFormat.PNG, result.format());
        assertEquals("photo.png", result.filename());

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(result.content()));
        assertNotNull(image);
        assertEquals(WIDTH, image.getWidth());
        assertEquals(HEIGHT, image.getHeight());
    }

    @Test
    void renamesResultToPng() {
        ConvertedImage result = service.apply(jpeg(), "photo.jpg", watermark(WatermarkPosition.CENTER));

        assertEquals(ImageFormat.PNG, result.format());
        assertEquals("photo.png", result.filename());
    }

    @Test
    void changesPixelsWhereTextIsDrawn() throws IOException {
        BufferedImage before = plainPng();
        BufferedImage after = read(service.apply(png(), "photo.png", watermark(WatermarkPosition.BOTTOM_RIGHT)));

        assertTrue(changed(before, after, 120, 100, WIDTH, HEIGHT) > 0, "В правом нижнем углу нет изменений");
    }

    @Test
    void keepsImageIntactAtZeroOpacity() throws IOException {
        BufferedImage before = plainPng();
        Watermark transparent = new Watermark("WM", Color.WHITE, 0f, WatermarkPosition.BOTTOM_RIGHT);
        BufferedImage after = read(service.apply(png(), "photo.png", transparent));

        assertEquals(0, changed(before, after, 0, 0, WIDTH, HEIGHT));
    }

    @Test
    void drawsInTopLeftCorner() throws IOException {
        BufferedImage before = plainPng();
        BufferedImage after = read(service.apply(png(), "photo.png", watermark(WatermarkPosition.TOP_LEFT)));

        assertTrue(changed(before, after, 0, 0, 80, 60) > 0, "В левом верхнем углу нет изменений");
        assertEquals(0, changed(before, after, 120, 100, WIDTH, HEIGHT));
    }

    @Test
    void drawsInBottomRightCorner() throws IOException {
        BufferedImage before = plainPng();
        BufferedImage after = read(service.apply(png(), "photo.png", watermark(WatermarkPosition.BOTTOM_RIGHT)));

        assertTrue(changed(before, after, 120, 100, WIDTH, HEIGHT) > 0);
        assertEquals(0, changed(before, after, 0, 0, 80, 60));
    }

    @Test
    void drawsInCenterWithoutTouchingCorners() throws IOException {
        BufferedImage before = plainPng();
        BufferedImage after = read(service.apply(png(), "photo.png", watermark(WatermarkPosition.CENTER)));

        assertTrue(changed(before, after, 60, 50, 140, 110) > 0, "В центре нет изменений");
        assertEquals(0, changed(before, after, 0, 0, 30, 30));
        assertEquals(0, changed(before, after, 170, 0, WIDTH, 30));
        assertEquals(0, changed(before, after, 0, 130, 30, HEIGHT));
        assertEquals(0, changed(before, after, 170, 130, WIDTH, HEIGHT));
    }

    @Test
    void fitsLongTextIntoImage() throws IOException {
        Watermark longText = new Watermark("очень длинный водяной знак".repeat(4), Color.WHITE, 1f, WatermarkPosition.CENTER);
        BufferedImage after = read(service.apply(png(), "photo.png", longText));

        assertEquals(WIDTH, after.getWidth());
        assertEquals(HEIGHT, after.getHeight());
        assertTrue(changed(plainPng(), after, 0, 0, WIDTH, HEIGHT) > 0);
    }

    private Watermark watermark(WatermarkPosition position) {
        return new Watermark("WM", Color.WHITE, 1f, position);
    }

    private BufferedImage plainPng() throws IOException {
        ConvertedImage plain = conversionService.convert(png(), "photo.png", "png");
        return read(plain);
    }

    private BufferedImage read(ConvertedImage image) throws IOException {
        BufferedImage result = ImageIO.read(new ByteArrayInputStream(image.content()));
        assertNotNull(result);
        return result;
    }

    private int changed(BufferedImage before, BufferedImage after, int fromX, int fromY, int toX, int toY) {
        int count = 0;
        for (int y = fromY; y < toY; y++) {
            for (int x = fromX; x < toX; x++) {
                if (before.getRGB(x, y) != after.getRGB(x, y)) {
                    count++;
                }
            }
        }
        return count;
    }

    private ByteArrayInputStream png() {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(20, 60, 140));
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
        } finally {
            graphics.dispose();
        }
        return encode(image, "png");
    }

    private ByteArrayInputStream jpeg() {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(20, 60, 140));
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
        } finally {
            graphics.dispose();
        }
        return encode(image, "jpeg");
    }

    private ByteArrayInputStream encode(BufferedImage image, String format) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            assertTrue(ImageIO.write(image, format, output));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        return new ByteArrayInputStream(output.toByteArray());
    }
}
