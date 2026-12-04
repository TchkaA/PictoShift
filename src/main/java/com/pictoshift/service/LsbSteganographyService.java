package com.pictoshift.service;

import com.pictoshift.exception.ImageConversionException;
import com.pictoshift.exception.InvalidImageException;
import com.pictoshift.exception.SteganographyException;
import com.pictoshift.model.ConvertedImage;
import com.pictoshift.model.ImageFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Стеганография LSB для PNG: текст пишется в младшие биты каналов R, G и B.
 *
 * <p>Каждый пиксель отдаёт три бита (альфа-канал не трогаем, чтобы не менять прозрачность).
 * Пиксели обходятся построчно слева направо. В начало потока пишется заголовок:
 * сигнатура {@code PS1} и длина текста в байтах (4 байта, big-endian), затем сам текст в UTF-8.
 * Сигнатура нужна, чтобы отличать «сообщения нет» от случайного шума в младших битах.
 *
 * <p>Подготовка исходного файла и имя результата берутся у {@link ImageConversionService}:
 * он уже умеет читать любой поддерживаемый формат и сохранять PNG.
 */
@Service
public class LsbSteganographyService implements SteganographyService {

    private static final Logger log = LoggerFactory.getLogger(LsbSteganographyService.class);

    /** Биты младших разрядов каналов R, G, B — по одному на канал. */
    private static final int[] CHANNEL_SHIFTS = {16, 8, 0};

    private static final byte[] MAGIC = "PS1".getBytes(StandardCharsets.US_ASCII);
    private static final int HEADER_BYTES = MAGIC.length + Integer.BYTES;

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private final ImageConversionService conversionService;

    public LsbSteganographyService(ImageConversionService conversionService) {
        this.conversionService = conversionService;
    }

    @Override
    public ConvertedImage embed(InputStream source, String originalFilename, String message) {
        if (message == null || message.isBlank()) {
            throw new SteganographyException("Сообщение не должно быть пустым.");
        }

        ConvertedImage png = conversionService.convert(source, originalFilename, ImageFormat.PNG.getImageIoName());
        BufferedImage image = toArgb(read(png.content()));
        byte[] text = message.getBytes(StandardCharsets.UTF_8);
        int freeBytes = capacityBytes(image) - HEADER_BYTES;

        if (text.length > freeBytes) {
            throw new SteganographyException(
                    "Сообщение не помещается в изображение: доступно %d байт, нужно %d. Возьмите картинку большего размера."
                            .formatted(Math.max(0, freeBytes), text.length));
        }

        writePayload(image, payload(text));
        byte[] content = writePng(image);

        log.info("В PNG {}×{} скрыто {} байт текста", image.getWidth(), image.getHeight(), text.length);
        return new ConvertedImage(content, ImageFormat.PNG, png.filename());
    }

    @Override
    public String extract(InputStream source) {
        BufferedImage image = readPng(source);
        int capacity = capacityBytes(image);

        if (capacity < HEADER_BYTES) {
            throw new SteganographyException("В изображении нет скрытого сообщения.");
        }

        byte[] header = readPayload(image, HEADER_BYTES);
        if (!Arrays.equals(header, 0, MAGIC.length, MAGIC, 0, MAGIC.length)) {
            throw new SteganographyException("В изображении нет скрытого сообщения.");
        }

        int length = ByteBuffer.wrap(header, MAGIC.length, Integer.BYTES).getInt();
        if (length < 0 || length > capacity - HEADER_BYTES) {
            throw new SteganographyException("В изображении нет скрытого сообщения.");
        }

        byte[] payload = readPayload(image, HEADER_BYTES + length);
        return new String(payload, HEADER_BYTES, length, StandardCharsets.UTF_8);
    }

    /**
     * Сколько байт помещается в изображение: три бита на пиксель.
     */
    private int capacityBytes(BufferedImage image) {
        long bits = (long) image.getWidth() * image.getHeight() * CHANNEL_SHIFTS.length;
        return (int) (bits / Byte.SIZE);
    }

    private byte[] payload(byte[] text) {
        byte[] payload = new byte[HEADER_BYTES + text.length];
        System.arraycopy(MAGIC, 0, payload, 0, MAGIC.length);
        ByteBuffer.wrap(payload, MAGIC.length, Integer.BYTES).putInt(text.length);
        System.arraycopy(text, 0, payload, HEADER_BYTES, text.length);
        return payload;
    }

    private void writePayload(BufferedImage image, byte[] payload) {
        int width = image.getWidth();
        int totalBits = payload.length * Byte.SIZE;

        for (int bit = 0; bit < totalBits; bit++) {
            int pixel = bit / CHANNEL_SHIFTS.length;
            int x = pixel % width;
            int y = pixel / width;
            int shift = CHANNEL_SHIFTS[bit % CHANNEL_SHIFTS.length];
            int value = (payload[bit / Byte.SIZE] >> (7 - bit % Byte.SIZE)) & 1;

            int rgb = image.getRGB(x, y);
            image.setRGB(x, y, (rgb & ~(1 << shift)) | (value << shift));
        }
    }

    private byte[] readPayload(BufferedImage image, int byteCount) {
        byte[] payload = new byte[byteCount];
        int width = image.getWidth();
        int totalBits = byteCount * Byte.SIZE;

        for (int bit = 0; bit < totalBits; bit++) {
            int pixel = bit / CHANNEL_SHIFTS.length;
            int x = pixel % width;
            int y = pixel / width;
            int shift = CHANNEL_SHIFTS[bit % CHANNEL_SHIFTS.length];

            int value = (image.getRGB(x, y) >> shift) & 1;
            payload[bit / Byte.SIZE] |= (byte) (value << (7 - bit % Byte.SIZE));
        }

        return payload;
    }

    /**
     * Индексированные и серые изображения при setRGB теряют младшие биты,
     * поэтому приводим картинку к полному ARGB.
     */
    private BufferedImage toArgb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_ARGB) {
            return image;
        }

        BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.drawImage(image, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return result;
    }

    private BufferedImage read(byte[] content) {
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

    private BufferedImage readPng(InputStream source) {
        byte[] content;
        try {
            content = source.readAllBytes();
        } catch (IOException exception) {
            throw new InvalidImageException("Не удалось прочитать изображение.", exception);
        }

        if (!isPng(content)) {
            throw new SteganographyException("Стеганография поддерживается только для PNG.");
        }

        return read(content);
    }

    private boolean isPng(byte[] content) {
        return content.length >= PNG_SIGNATURE.length
                && Arrays.equals(content, 0, PNG_SIGNATURE.length, PNG_SIGNATURE, 0, PNG_SIGNATURE.length);
    }

    private byte[] writePng(BufferedImage image) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, ImageFormat.PNG.getImageIoName(), output);
        } catch (IOException exception) {
            throw new ImageConversionException("Не удалось сохранить PNG со скрытым сообщением.", exception);
        }
        return output.toByteArray();
    }
}
