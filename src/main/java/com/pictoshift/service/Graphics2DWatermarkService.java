package com.pictoshift.service;

import com.pictoshift.model.ConvertedImage;
import com.pictoshift.model.ImageFormat;
import com.pictoshift.model.Watermark;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.awt.AlphaComposite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * Водяной знак средствами Graphics2D: текст рисуется поверх картинки с выбранным цветом,
 * прозрачностью и положением. Результат всегда PNG — он сохраняет пиксели без потерь.
 *
 * <p>Подготовку исходного файла и имя результата берёт на себя {@link ImageConversionService}.
 */
@Service
public class Graphics2DWatermarkService implements WatermarkService {

    private static final Logger log = LoggerFactory.getLogger(Graphics2DWatermarkService.class);

    private final ImageConversionService conversionService;

    public Graphics2DWatermarkService(ImageConversionService conversionService) {
        this.conversionService = conversionService;
    }

    @Override
    public ConvertedImage apply(InputStream source, String originalFilename, Watermark watermark) {
        ConvertedImage png = conversionService.convert(source, originalFilename, ImageFormat.PNG.getImageIoName());
        BufferedImage image = PngImages.read(png.content());

        draw(image, watermark);
        byte[] content = PngImages.write(image);

        log.info("Водяной знак нанесён на PNG {}×{}", image.getWidth(), image.getHeight());
        return new ConvertedImage(content, ImageFormat.PNG, png.filename());
    }

    private void draw(BufferedImage image, Watermark watermark) {
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, watermark.opacity()));
            graphics.setColor(watermark.color());

            int padding = Math.max(4, Math.min(image.getWidth(), image.getHeight()) / 25);
            graphics.setFont(fitFont(graphics, watermark.text(), image.getWidth(), padding));

            FontMetrics metrics = graphics.getFontMetrics();
            int textWidth = metrics.stringWidth(watermark.text());
            int ascent = metrics.getAscent();
            int descent = metrics.getDescent();

            int x = switch (watermark.position()) {
                case TOP_LEFT, BOTTOM_LEFT -> padding;
                case TOP_RIGHT, BOTTOM_RIGHT -> image.getWidth() - padding - textWidth;
                case CENTER -> (image.getWidth() - textWidth) / 2;
            };
            int y = switch (watermark.position()) {
                case TOP_LEFT, TOP_RIGHT -> padding + ascent;
                case BOTTOM_LEFT, BOTTOM_RIGHT -> image.getHeight() - padding - descent;
                case CENTER -> (image.getHeight() - ascent - descent) / 2 + ascent;
            };

            graphics.drawString(watermark.text(), Math.max(0, x), Math.max(ascent, y));
        } finally {
            graphics.dispose();
        }
    }

    /**
     * Размер шрифта берётся от ширины картинки; длинный текст ужимается, чтобы не вылез за края.
     */
    private Font fitFont(Graphics2D graphics, String text, int width, int padding) {
        int size = Math.max(12, width / 20);
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, size);

        int available = Math.max(1, width - 2 * padding);
        int textWidth = graphics.getFontMetrics(font).stringWidth(text);
        if (textWidth > available) {
            size = Math.max(8, (int) (size * ((double) available / textWidth)));
            font = new Font(Font.SANS_SERIF, Font.BOLD, size);
        }

        return font;
    }
}
