package com.pictoshift.model;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Где рисуется водяной знак.
 */
public enum WatermarkPosition {
    TOP_LEFT,
    TOP_RIGHT,
    CENTER,
    BOTTOM_LEFT,
    BOTTOM_RIGHT;

    /**
     * Ищет положение по имени: bottom_right, bottom-right, BOTTOM_RIGHT.
     */
    public static Optional<WatermarkPosition> from(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }

        String normalized = value.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        return Arrays.stream(values())
                .filter(position -> position.name().equals(normalized))
                .findFirst();
    }

    /**
     * Список имён для сообщения об ошибке.
     */
    public static String names() {
        return Arrays.stream(values())
                .map(position -> position.name().toLowerCase(Locale.ROOT))
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }
}
