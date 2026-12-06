package com.pictoshift.controller;

import com.pictoshift.controller.dto.HiddenMessageResponse;
import com.pictoshift.exception.InvalidImageException;
import com.pictoshift.model.ConvertedImage;
import com.pictoshift.service.SteganographyService;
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
 * REST API стеганографии: спрятать текст в PNG и прочитать его обратно.
 */
@RestController
@RequestMapping("/api/v1/images/steganography")
@Tag(name = "Стеганография", description = "Скрытие текста в PNG и чтение скрытого текста")
public class SteganographyController {

    private final SteganographyService steganographyService;

    public SteganographyController(SteganographyService steganographyService) {
        this.steganographyService = steganographyService;
    }

    @PostMapping(value = "/embed", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Спрятать текст в изображении",
            description = "Принимает изображение любого поддерживаемого формата и текст, "
                    + "возвращает PNG со скрытым сообщением как вложение. "
                    + "Текст пишется в младшие биты пикселей (LSB), поэтому картинка визуально не меняется."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Текст спрятан, вернулся PNG",
                    content = @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary"))
            ),
            @ApiResponse(responseCode = "400", description = "Пустой файл, пустое сообщение или текст не помещается"),
            @ApiResponse(responseCode = "413", description = "Файл больше 10 МБ")
    })
    public ResponseEntity<byte[]> embed(
            @Parameter(description = "Исходное изображение", required = true)
            @RequestPart("file") MultipartFile file,
            @Parameter(description = "Текст, который нужно спрятать", example = "привет", required = true)
            @RequestParam("message") String message
    ) throws IOException {
        if (file.isEmpty()) {
            throw new InvalidImageException("Файл не должен быть пустым.");
        }

        ConvertedImage result;
        try (InputStream source = file.getInputStream()) {
            result = steganographyService.embed(source, file.getOriginalFilename(), message);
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

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
            summary = "Прочитать скрытый текст",
            description = "Принимает PNG и возвращает спрятанный в нём текст. "
                    + "Если сообщения нет, возвращается ошибка 400."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Сообщение найдено"),
            @ApiResponse(responseCode = "400", description = "Файл не PNG, повреждён или сообщения в нём нет"),
            @ApiResponse(responseCode = "413", description = "Файл больше 10 МБ")
    })
    public HiddenMessageResponse extract(
            @Parameter(description = "PNG со скрытым сообщением", required = true)
            @RequestPart("file") MultipartFile file
    ) throws IOException {
        if (file.isEmpty()) {
            throw new InvalidImageException("Файл не должен быть пустым.");
        }

        try (InputStream source = file.getInputStream()) {
            return new HiddenMessageResponse(steganographyService.extract(source));
        }
    }
}
