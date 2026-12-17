package com.pictoshift.exception;

/**
 * Сообщение не помещается в изображение, его там нет или файл не PNG.
 */
public class SteganographyException extends RuntimeException {

    public SteganographyException(String message) {
        super(message);
    }
}
