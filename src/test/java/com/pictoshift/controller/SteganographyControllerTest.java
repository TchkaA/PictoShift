package com.pictoshift.controller;

import com.pictoshift.exception.ApiExceptionHandler;
import com.pictoshift.service.ImageIoConversionService;
import com.pictoshift.service.LsbSteganographyService;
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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SteganographyControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SteganographyController controller =
                new SteganographyController(new LsbSteganographyService(new ImageIoConversionService()));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void embedsTextAndReturnsPng() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", createPng());

        mockMvc.perform(multipart("/api/v1/images/steganography/embed")
                        .file(file)
                        .param("message", "секрет"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("photo.png")));
    }

    @Test
    void readsTextBackFromEmbeddedPng() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", createPng());

        MvcResult embedded = mockMvc.perform(multipart("/api/v1/images/steganography/embed")
                        .file(file)
                        .param("message", "hello, мир"))
                .andExpect(status().isOk())
                .andReturn();

        MockMultipartFile hidden = new MockMultipartFile(
                "file", "photo.png", "image/png", embedded.getResponse().getContentAsByteArray());

        MvcResult extracted = mockMvc.perform(multipart("/api/v1/images/steganography/extract").file(hidden))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andReturn();

        String body = extracted.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("hello, мир"), body);
    }

    @Test
    void returnsBadRequestWhenMessageIsMissing() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", createPng());

        mockMvc.perform(multipart("/api/v1/images/steganography/embed").file(file))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsBadRequestForEmptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);

        MvcResult result = mockMvc.perform(multipart("/api/v1/images/steganography/embed")
                        .file(file)
                        .param("message", "секрет"))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertTrue(result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .contains("Некорректное изображение"));
    }

    @Test
    void returnsBadRequestWhenImageHasNoMessage() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", createPng());

        MvcResult result = mockMvc.perform(multipart("/api/v1/images/steganography/extract").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andReturn();

        assertTrue(result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .contains("нет скрытого сообщения"));
    }

    @Test
    void returnsBadRequestForNonPngExtract() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", createJpeg());

        MvcResult result = mockMvc.perform(multipart("/api/v1/images/steganography/extract").file(file))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertTrue(result.getResponse().getContentAsString(StandardCharsets.UTF_8)
                .contains("только для PNG"));
    }

    private byte[] createPng() throws IOException {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.BLUE);
            graphics.fillRect(0, 0, 32, 32);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private byte[] createJpeg() throws IOException {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.BLUE);
            graphics.fillRect(0, 0, 32, 32);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", output);
        return output.toByteArray();
    }
}
