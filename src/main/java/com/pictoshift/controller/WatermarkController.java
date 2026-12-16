package com.pictoshift.controller;

import com.pictoshift.exception.InvalidImageException;
import com.pictoshift.model.ConvertedImage;
import com.pictoshift.model.Watermark;
import com.pictoshift.service.WatermarkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * REST API водяного знака: текст поверх изображения с выбором цвета, прозрачности и положения.
 */
@RestController
@RequestMapping("/api/v1/images/watermark")
@Tag(name = "Водяной знак", description = "Нанесение текстового водяного знака на изображение")
public class WatermarkController {

    private final WatermarkService watermarkService;

    public WatermarkController(WatermarkService watermarkService) {
        this.watermarkService = watermarkService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Нанести водяной знак",
            description = "Принимает изображение любого поддерживаемого формата и параметры знака, "
                    + "возвращает PNG с текстом поверх картинки. Размер шрифта подбирается от ширины изображения."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Водяной знак нанесён",
                    content = @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary"))
            ),
            @ApiResponse(responseCode = "400", description = "Некорректный файл или параметры знака"),
            @ApiResponse(responseCode = "413", description = "Файл больше 10 МБ")
    })
    public ResponseEntity<byte[]> apply(
            @Parameter(description = "Исходное изображение", required = true)
            @RequestPart("file") MultipartFile file,
            @Parameter(description = "Текст водяного знака в одну строку", example = "© MaevDev", required = true)
            @RequestParam("text") String text,
            @Parameter(description = "Цвет текста в формате #RRGGBB", example = "#ffffff")
            @RequestParam(value = "color", defaultValue = "#ffffff") String color,
            @Parameter(description = "Прозрачность от 0 (не видно) до 1 (непрозрачный)", example = "0.5")
            @RequestParam(value = "opacity", defaultValue = "0.5") String opacity,
            @Parameter(description = "Положение: top_left, top_right, center, bottom_left, bottom_right",
                    example = "bottom_right")
            @RequestParam(value = "position", defaultValue = "bottom_right") String position
    ) throws IOException {
        if (file.isEmpty()) {
            throw new InvalidImageException("Файл не должен быть пустым.");
        }

        Watermark watermark = Watermark.from(text, color, opacity, position);

        ConvertedImage result;
        try (InputStream source = file.getInputStream()) {
            result = watermarkService.apply(source, file.getOriginalFilename(), watermark);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(result.format().getContentType()));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(result.filename(), StandardCharsets.UTF_8)
                .build());
        headers.setContentLength(result.content().length);
        headers.setCacheControl(CacheControl.noStore());

        return new ResponseEntity<>(result.content(), headers, HttpStatus.OK);
    }
}
