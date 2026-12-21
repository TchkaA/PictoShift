# PictoShift

Веб-приложение на Java/Spring Boot для конвертации изображений между основными форматами.
Взаимодействие идёт через REST API (документация — Swagger UI); в `src/frontend`
лежит отдельное React-приложение.

## Возможности

- Конвертация PNG, JPEG, GIF, BMP и TIFF.
- Стеганография для PNG: текст прячется в младшие биты пикселей (LSB) и читается обратно.
- Водяной знак: текст поверх картинки с выбором цвета, прозрачности и положения.
- Работает на стандартной библиотеке Java (`ImageIO`), без сторонних графических библиотек.
- Ограничение размера файла — 10 МБ.
- Ошибки возвращаются в формате RFC 7807 (`application/problem+json`).
- Swagger UI и OpenAPI JSON генерируются автоматически.

## Требования

- JDK 21 или новее.
- Переменная `JAVA_HOME` должна указывать на JDK (проверка: `java -version`).
- Maven устанавливать не нужно: в проекте есть Maven Wrapper.

## Запуск

```powershell
.\mvnw.cmd spring-boot:run
```

Приложение будет доступно на `http://localhost:8080`.

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

Сборка и запуск jar:

```powershell
.\mvnw.cmd clean package
java -jar target\pictoshift-api-0.0.1-SNAPSHOT.jar
```

Тесты:

```powershell
.\mvnw.cmd test
```

## API

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/v1/formats` | Список форматов, доступных для сохранения |
| `POST` | `/api/v1/images/convert` | Конвертация изображения |
| `POST` | `/api/v1/images/steganography/embed` | Спрятать текст в изображении (результат — PNG) |
| `POST` | `/api/v1/images/steganography/extract` | Прочитать текст, спрятанный в PNG |
| `POST` | `/api/v1/images/watermark` | Нанести текстовый водяной знак (результат — PNG) |

`POST /api/v1/images/convert` принимает `multipart/form-data`:

- `file` — исходное изображение (часть формы);
- `targetFormat` — целевой формат в query-параметре: `png`, `jpeg` (или `jpg`), `gif`, `bmp`, `tiff`.

Ответ — файл изображения с заголовками `Content-Type` и `Content-Disposition`.

Пример (PowerShell; используется именно `curl.exe`, а не алиас `curl`):

```powershell
curl.exe -F "file=@C:\images\photo.png" `
         "http://localhost:8080/api/v1/images/convert?targetFormat=jpeg" `
         --output photo.jpg
```

Пример списка форматов:

```powershell
curl.exe http://localhost:8080/api/v1/formats
```

```json
[
  { "name": "png", "extension": "png", "contentType": "image/png" },
  { "name": "jpeg", "extension": "jpg", "contentType": "image/jpeg" }
]
```

Пример ошибки:

```json
{
  "type": "about:blank",
  "title": "Неподдерживаемый формат",
  "status": 400,
  "detail": "Формат 'webp' не поддерживается. Доступные форматы: bmp, gif, jpeg, png, tiff"
}
```

### Стеганография

`POST /api/v1/images/steganography/embed` принимает `multipart/form-data`:

- `file` — исходное изображение любого поддерживаемого формата;
- `message` — текст, который нужно спрятать (поле формы).

Ответ — PNG со скрытым сообщением, с заголовками `Content-Type` и `Content-Disposition`.

`POST /api/v1/images/steganography/extract` принимает `multipart/form-data` с полем `file` — это должен быть PNG.
Ответ — JSON `{"message": "спрятанный текст"}`. Если сообщения в картинке нет, возвращается ошибка 400.

```powershell
curl.exe -F "file=@C:\images\photo.jpg" -F "message=секретный текст" `
         http://localhost:8080/api/v1/images/steganography/embed `
         --output hidden.png

curl.exe -F "file=@C:\images\hidden.png" `
         http://localhost:8080/api/v1/images/steganography/extract
```

### Водяной знак

`POST /api/v1/images/watermark` принимает `multipart/form-data`:

- `file` — исходное изображение любого поддерживаемого формата;
- `text` — текст знака в одну строку (обязательный);
- `color` — цвет в формате `#RRGGBB`, по умолчанию `#ffffff`;
- `opacity` — прозрачность от 0 (не видно) до 1 (непрозрачный), по умолчанию `0.5`;
- `position` — `top_left`, `top_right`, `center`, `bottom_left`, `bottom_right`,
  по умолчанию `bottom_right`.

Ответ — PNG с нанесённым текстом. Размер шрифта подбирается от ширины картинки,
длинный текст ужимается, чтобы не вылезти за края.

```powershell
curl.exe -F "file=@C:\images\photo.jpg" -F "text=© MaevDev" `
         -F "color=#ffffff" -F "opacity=0.4" -F "position=bottom_right" `
         http://localhost:8080/api/v1/images/watermark `
         --output marked.png
```

## Как устроена стеганография

Текст пишется в младшие биты каналов R, G и B — по одному биту на канал. Альфа-канал не трогается,
прозрачность сохраняется. Пиксели обходятся построчно слева направо, каждый канал меняется
максимум на 1, поэтому картинка визуально не отличается от исходной.

Поток байтов: сигнатура `PS1` (3 байта) + длина текста в байтах (4 байта, big-endian) + текст в UTF-8.
Сигнатура нужна, чтобы отличать «сообщения нет» от случайного шума в младших битах.

Ёмкость — `ширина × высота × 3 / 8 − 7` байт: три бита на пиксель минус заголовок.
Например, 512×512 вмещает около 96 КБ текста. Кириллица занимает 2 байта на символ, emoji — до 4.

Шифрования нет: текст спрятан, но не защищён — любой, у кого есть этот PNG, может прочитать его тем же API.

## Архитектура

Приложение разделено на слои. В отличие от ASP.NET, где слои часто выносят в отдельные проекты решения,
в небольшом Spring Boot-приложении достаточно одного Maven-модуля и пакетов: границы слоёв всё равно видны
по зависимостям, а сборка остаётся простой.

```
HTTP-запрос
    |
    v
controller/ImageController        — REST-контракт, приём файла, заголовки ответа
    |
    v
service/ImageConversionService    — интерфейс бизнес-логики (точка расширения)
    |
    v
service/ImageIoConversionService  — реализация на java.awt + ImageIO
    |
    v
model/ImageFormat                 — список форматов и их параметры
model/ConvertedImage              — результат конвертации

controller/SteganographyController — REST-контракт стеганографии
    |
    v
service/SteganographyService       — интерфейс скрытия и чтения текста
    |
    v
service/LsbSteganographyService    — LSB в пикселях; PNG готовит ImageConversionService

controller/WatermarkController     — REST-контракт водяного знака
    |
    v
service/WatermarkService           — интерфейс нанесения знака
    |
    v
service/Graphics2DWatermarkService — текст поверх картинки через Graphics2D
model/Watermark, WatermarkPosition — параметры знака и их разбор

service/PngImages                  — общее чтение и запись PNG для обоих сервисов

Исключения из любого слоя -> exception/ApiExceptionHandler -> RFC 7807
config/OpenApiConfig              — описание API для Swagger UI
```

Пакеты:

- `controller` — контроллеры и DTO ответов;
- `service` — интерфейсы и реализации конвертации, стеганографии и водяного знака;
- `model` — предметные модели;
- `exception` — исключения и единый обработчик ошибок;
- `config` — конфигурация OpenAPI.

Поток обработки запроса:

1. Контроллер проверяет, что файл не пустой, и открывает его поток.
2. `ImageIoConversionService` определяет целевой формат и проверяет наличие writer в `ImageIO`.
3. Изображение читается в `BufferedImage`; при конвертации в JPEG и BMP прозрачность заменяется белым фоном.
4. Результат записывается в память и возвращается клиенту с правильным именем файла.
5. Ошибки преобразуются обработчиком в `ProblemDetail` с понятным сообщением.

## Расширение

- **Новый формат вывода.** Добавить константу в `ImageFormat`, если `ImageIO` умеет в него писать.
  Формат сразу появится в `GET /api/v1/formats`; менять контроллер не нужно.
- **Другая реализация конвертации.** Реализовать `ImageConversionService` и пометить класс `@Service`
  (например, для библиотеки с поддержкой WebP/AVIF). Контроллер зависит от интерфейса, а не от реализации.
- **Дополнительная обработка** (ресайз, рамки) добавляется отдельным сервисом по образцу
  `WatermarkService`: свой контроллер, своя модель параметров, общий `PngImages` для ввода-вывода.

## Ограничения

- Поддерживается только то, что умеет `ImageIO`: WebP, HEIC и AVIF без дополнительных библиотек не откроются.
- Метаданные (EXIF) при конвертации не сохраняются.
- Анимированный GIF сохраняется как один кадр.
- Изображение целиком обрабатывается в памяти, поэтому большие файлы ограничены 10 МБ.
- Стеганография читает только PNG; на вход `embed` принимает любой поддерживаемый формат.
- Скрытый текст переживает пересохранение в PNG, но теряется при конвертации в JPEG, BMP или GIF,
  при ресайзе и при повторном сжатии в графическом редакторе.
- Шифрования нет: спрятанный текст читается без пароля.
- Водяной знак — одна строка текста без переносов, шрифт подбирается автоматически и не настраивается.
- Результат водяного знака всегда PNG, даже если исходник был JPEG.
- Водяной знак наносится поверх пикселей и не защищён от удаления: это пометка, а не защита от копирования.
