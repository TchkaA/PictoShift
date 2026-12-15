package com.pictoshift.model;

import com.pictoshift.exception.WatermarkException;

import java.awt.Color;

/**
 * Параметры водяного знака: текст, цвет, прозрачность и положение.
 */
public record Watermark(String text, Color color, float opacity, WatermarkPosition position) {

    /**
     * Разбирает и проверяет параметры из запроса. Прозрачность — от 0 до 1.
     */
    public static Watermark from(String text, String color, String opacity, String position) {
        if (text == null || text.isBlank()) {
            throw new WatermarkException("Текст водяного знака не должен быть пустым.");
        }

        String line = text.strip();
        if (line.lines().count() > 1) {
            throw new WatermarkException("Текст водяного знака должен быть в одну строку.");
        }

        return new Watermark(line, parseColor(color), parseOpacity(opacity), parsePosition(position));
    }

    private static Color parseColor(String value) {
        String hex = value == null ? "" : value.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }

        if (!hex.matches("[0-9a-fA-F]{6}")) {
            throw new WatermarkException("Цвет должен быть в формате #RRGGBB, например #ff0000.");
        }

        return new Color(Integer.parseInt(hex, 16));
    }

    private static float parseOpacity(String value) {
        float opacity;
        try {
            opacity = Float.parseFloat(value == null ? "" : value.trim().replace(',', '.'));
        } catch (NumberFormatException exception) {
            throw new WatermarkException("Прозрачность должна быть числом от 0 до 1.");
        }

        if (opacity < 0f || opacity > 1f) {
            throw new WatermarkException("Прозрачность должна быть от 0 до 1.");
        }

        return opacity;
    }

    private static WatermarkPosition parsePosition(String value) {
        return WatermarkPosition.from(value)
                .orElseThrow(() -> new WatermarkException(
                        "Неизвестное положение '%s'. Доступные: %s".formatted(value, WatermarkPosition.names())));
    }
}
