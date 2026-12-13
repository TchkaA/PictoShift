package com.pictoshift.service;

import com.pictoshift.exception.ImageConversionException;
import com.pictoshift.exception.InvalidImageException;
import com.pictoshift.model.ImageFormat;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Чтение и запись PNG в памяти — общее для сервисов, которые дорабатывают картинку поверх конвертации.
 */
final class PngImages {

    private PngImages() {
    }

    static BufferedImage read(byte[] content) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
            if (image == null) {
                throw new InvalidImageException("Не удалось прочитать изображение. Проверьте, что файл не повреждён.");
            }
            return image;
        } catch (IOException exception) {
            throw new InvalidImageException("Не удалось прочитать изображение.", exception);
        }
    }

    static byte[] write(BufferedImage image) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, ImageFormat.PNG.getImageIoName(), output);
        } catch (IOException exception) {
            throw new ImageConversionException("Не удалось сохранить PNG.", exception);
        }
        return output.toByteArray();
    }
}
