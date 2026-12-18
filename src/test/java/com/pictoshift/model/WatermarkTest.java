package com.pictoshift.model;

import com.pictoshift.exception.WatermarkException;
import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WatermarkTest {

    @Test
    void parsesColorWithAndWithoutHash() {
        assertEquals(new Color(0xFF0000), Watermark.from("текст", "#ff0000", "0.5", "center").color());
        assertEquals(new Color(0x00FF00), Watermark.from("текст", "00ff00", "0.5", "center").color());
    }

    @Test
    void acceptsCommaAsDecimalSeparator() {
        assertEquals(0.5f, Watermark.from("текст", "#ffffff", "0,5", "center").opacity());
    }

    @Test
    void acceptsPositionAliases() {
        assertEquals(WatermarkPosition.BOTTOM_RIGHT, Watermark.from("текст", "#ffffff", "0.5", "bottom_right").position());
        assertEquals(WatermarkPosition.BOTTOM_RIGHT, Watermark.from("текст", "#ffffff", "0.5", "bottom-right").position());
        assertEquals(WatermarkPosition.BOTTOM_RIGHT, Watermark.from("текст", "#ffffff", "0.5", "BOTTOM_RIGHT").position());
    }

    @Test
    void trimsText() {
        assertEquals("© MaevDev", Watermark.from("  © MaevDev  ", "#ffffff", "0.5", "center").text());
    }

    @Test
    void rejectsBlankText() {
        assertThrows(WatermarkException.class, () -> Watermark.from("   ", "#ffffff", "0.5", "center"));
    }

    @Test
    void rejectsMultilineText() {
        WatermarkException exception = assertThrows(
                WatermarkException.class,
                () -> Watermark.from("первая\nвторая", "#ffffff", "0.5", "center")
        );

        assertTrue(exception.getMessage().contains("в одну строку"));
    }

    @Test
    void rejectsBadColor() {
        for (String color : new String[]{"red", "#fff", "#gggggg", "", null}) {
            assertThrows(WatermarkException.class, () -> Watermark.from("текст", color, "0.5", "center"));
        }
    }

    @Test
    void rejectsBadOpacity() {
        for (String opacity : new String[]{"abc", "-0.1", "1.5", "", null}) {
            assertThrows(WatermarkException.class, () -> Watermark.from("текст", "#ffffff", opacity, "center"));
        }
    }

    @Test
    void rejectsUnknownPosition() {
        WatermarkException exception = assertThrows(
                WatermarkException.class,
                () -> Watermark.from("текст", "#ffffff", "0.5", "middle")
        );

        assertTrue(exception.getMessage().contains("bottom_right"));
    }
}
