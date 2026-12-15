package com.pictoshift.service;

import com.pictoshift.model.ConvertedImage;
import com.pictoshift.model.Watermark;

import java.io.InputStream;

/**
 * Контракт нанесения водяного знака.
 */
public interface WatermarkService {

    /**
     * Рисует текст поверх изображения и возвращает PNG.
     */
    ConvertedImage apply(InputStream source, String originalFilename, Watermark watermark);
}
