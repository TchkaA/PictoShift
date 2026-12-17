package com.pictoshift.service;

import com.pictoshift.model.ConvertedImage;

import java.io.InputStream;

/**
 * Контракт стеганографии: спрятать текст в изображении и достать его обратно.
 */
public interface SteganographyService {

    /**
     * Прячет текст в изображении и возвращает PNG со скрытым сообщением.
     */
    ConvertedImage embed(InputStream source, String originalFilename, String message);

    /**
     * Достаёт текст из PNG. Бросает {@link com.pictoshift.exception.SteganographyException},
     * если сообщения в изображении нет.
     */
    String extract(InputStream source);
}
