package com.pictoshift.exception;

/**
 * Некорректные параметры водяного знака: текст, цвет, прозрачность или положение.
 */
public class WatermarkException extends RuntimeException {

    public WatermarkException(String message) {
        super(message);
    }
}
