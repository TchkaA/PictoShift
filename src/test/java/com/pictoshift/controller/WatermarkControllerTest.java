package com.pictoshift.controller;

import com.pictoshift.exception.ApiExceptionHandler;
import com.pictoshift.service.Graphics2DWatermarkService;
import com.pictoshift.service.ImageIoConversionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WatermarkControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        WatermarkController controller =
                new WatermarkController(new Graphics2DWatermarkService(new ImageIoConversionService()));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void appliesWatermarkAndReturnsPng() throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/images/watermark")
                        .file(pngFile())
                        .param("text", "© MaevDev")
                        .param("color", "#ff0000")
                        .param("opacity", "0.4")
                        .param("position", "top_left"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("photo.png")))
                .andReturn();

        BufferedImage image = ImageIO.read(
                new ByteArrayInputStream(result.getResponse().getContentAsByteArray()));
        assertNotNull(image);
    }

    @Test
    void usesDefaultsWhenOnlyTextIsGiven() throws Exception {
        mockMvc.perform(multipart("/api/v1/images/watermark")
                        .file(pngFile())
                        .param("text", "© MaevDev"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"));
    }

    @Test
    void returnsBadRequestForBlankText() throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/v1/images/watermark")
                        .file(pngFile())
                        .param("text", "   "))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertTrue(result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .contains("Ошибка водяного знака"));
    }

    @Test
    void returnsBadRequestForBadParameters() throws Exception {
        mockMvc.perform(multipart("/api/v1/images/watermark")
                        .file(pngFile()).param("text", "знак").param("color", "красный"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(multipart("/api/v1/images/watermark")
                        .file(pngFile()).param("text", "знак").param("opacity", "2"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(multipart("/api/v1/images/watermark")
                        .file(pngFile()).param("text", "знак").param("position", "middle"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsBadRequestWhenTextIsMissing() throws Exception {
        mockMvc.perform(multipart("/api/v1/images/watermark").file(pngFile()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsBadRequestForEmptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);

        MvcResult result = mockMvc.perform(multipart("/api/v1/images/watermark")
                        .file(file)
                        .param("text", "знак"))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertTrue(result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .contains("Некорректное изображение"));
    }

    private MockMultipartFile pngFile() throws IOException {
        BufferedImage image = new BufferedImage(120, 90, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.BLUE);
            graphics.fillRect(0, 0, 120, 90);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return new MockMultipartFile("file", "photo.png", "image/png", output.toByteArray());
    }
}
