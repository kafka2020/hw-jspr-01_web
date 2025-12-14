package ru.netology;

import org.apache.hc.core5.http.NameValuePair;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

public class Main {
    private static final int PORT = 9999;
    private static final int POOL_SIZE = 64;

    public static void main(String[] args) {

        final var server = new Server(PORT, POOL_SIZE);

        // Пример обработки GET запроса с параметрами
        // Тест: /messages?inbox=1800&tag=family&tag=work&tag=private
        server.addHandler("GET", "/messages", (request, responseStream) -> {

            // Получаем одиночный параметр
            String inbox = request.getQueryParam("inbox");

            // Получаем список параметров (например, несколько tag)
            List<String> tags = request.getQueryParams("tag");

            StringBuilder responseText = new StringBuilder("Hello from GET /messages\n");

            if (inbox != null) {
                responseText.append("Last messages count: ").append(inbox).append("\n");
            }

            if (!tags.isEmpty()) {
                responseText.append("Tags: ").append(String.join(", ", tags));
            }

            // Отправляем ответ, используя вспомогательный метод
            sendResponse(responseStream, "200 OK", "text/plain", responseText.toString().getBytes());
        });

        // Тест метода getAllQueryParams()
        // Пример: /debug?a=1&b=2&a=3&user=admin
        server.addHandler("GET", "/debug", (request, responseStream) -> {
            StringBuilder body = new StringBuilder("Debug info:\n");

            var allParams = request.getAllQueryParams();

            if (allParams.isEmpty()) {
                body.append("No parameters found.");
            } else {
                body.append("Total parameters: ").append(allParams.size()).append("\n");
                for (var param : allParams) {
                    body.append(param.getName())
                            .append(" = ")
                            .append(param.getValue())
                            .append("\n");
                }
            }

            sendResponse(responseStream, "200 OK", "text/plain", body.toString().getBytes());
        });

        // Тест Multipart (загрузка файла)
        server.addHandler("POST", "/upload", (request, responseStream) -> {
            StringBuilder sb = new StringBuilder("Upload result:\n");

            // Получаем список всех частей (файлы + поля)
            List<org.apache.commons.fileupload.FileItem> parts = request.getParts();
            sb.append("Parts count: ").append(parts.size()).append("\n");

            for (var part : parts) {
                if (part.isFormField()) {
                    // --- Обработка текстового поля ---
                    String value;
                    try {
                        // Передаем кодировку строкой "UTF-8"
                        value = part.getString("UTF-8");
                    } catch (Exception e) {
                        // Если что-то пошло не так, берем дефолтную
                        value = part.getString();
                    }

                    sb.append("Field: ").append(part.getFieldName())
                            .append(" = ").append(value)
                            .append("\n");
                } else {
                    // --- Обработка файла ---
                    sb.append("File: ").append(part.getFieldName())
                            .append(", Name: ").append(part.getName())
                            .append(", Size: ").append(part.getSize())
                            .append("\n");

                    // Сохранение на диск
                    if (part.getSize() > 0) {
                        try {
                            String fileName = part.getName();
                            // Очистка пути от мусора (IE может присылать полный путь C:\...)
                            if (fileName != null) {
                                int lastSlash = fileName.lastIndexOf('/');
                                if (lastSlash == -1) lastSlash = fileName.lastIndexOf('\\');
                                if (lastSlash != -1) fileName = fileName.substring(lastSlash + 1);
                            }

                            // Папка uploads в корне проекта
                            java.io.File uploadDir = new java.io.File("uploads");
                            if (!uploadDir.exists()) {
                                uploadDir.mkdir();
                            }

                            // Записываем файл
                            part.write(new java.io.File(uploadDir, fileName));
                            sb.append(" -> Saved to uploads/").append(fileName).append("\n");

                        } catch (Exception e) {
                            sb.append(" -> Error saving file: ").append(e.getMessage()).append("\n");
                            e.printStackTrace();
                        }
                    }
                }
            }

            sendResponse(responseStream, "200 OK", "text/plain", sb.toString().getBytes());
        });

        // Тест POST с формой
        server.addHandler("POST", "/login", (request, responseStream) -> {
            // Читаем распаршенные параметры
            String user = request.getPostParam("user");
            String pass = request.getPostParam("pass");

            StringBuilder sb = new StringBuilder();
            sb.append("POST Received.\n");

            if (user != null) sb.append("User: ").append(user).append("\n");
            if (pass != null) sb.append("Pass: ").append(pass).append("\n");

            // Для отладки покажем количество
            sb.append("Total params: ").append(request.getAllPostParams().size());

            // Используем ваш вспомогательный метод!
            sendResponse(responseStream, "200 OK", "text/plain", sb.toString().getBytes());
        });

        // Пример обработки POST
        server.addHandler("POST", "/messages", (request, responseStream) -> {
            sendResponse(responseStream, "200 OK", "text/plain", "Hello from POST /messages".getBytes());
        });

        // Обработка статических файлов
        final var validPaths = List.of("/index.html", "/spring.svg", "/spring.png", "/resources.html", "/styles.css", "/app.js", "/links.html", "/forms.html", "/classic.html", "/events.html", "/events.js", "/form.html", "/upload.html");

        for (String path : validPaths) {
            server.addHandler("GET", path, (request, responseStream) -> {
                try {
                    final var filePath = Path.of(".", "public", request.getPath());
                    final var mimeType = Files.probeContentType(filePath);

                    // Особый случай для classic.html
                    if (request.getPath().equals("/classic.html")) {
                        final var template = Files.readString(filePath);
                        final var content = template.replace(
                                "{time}",
                                LocalDateTime.now().toString()
                        ).getBytes();

                        sendResponse(responseStream, "200 OK", mimeType, content);
                        return;
                    }

                    // Стандартная обработка статики
                    final var length = Files.size(filePath);
                    responseStream.write((
                            "HTTP/1.1 200 OK\r\n" +
                                    "Content-Type: " + mimeType + "\r\n" +
                                    "Content-Length: " + length + "\r\n" +
                                    "Connection: close\r\n" +
                                    "\r\n"
                    ).getBytes());
                    Files.copy(filePath, responseStream);
                    responseStream.flush();

                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
        }

        // Запуск сервера
        server.start();
    }

    // Вспомогательный метод для отправки ответов (убирает дублирование)
    private static void sendResponse(BufferedOutputStream out, String status, String contentType, byte[] content) {
        try {
            out.write((
                    "HTTP/1.1 " + status + "\r\n" +
                            "Content-Type: " + contentType + "\r\n" +
                            "Content-Length: " + content.length + "\r\n" +
                            "Connection: close\r\n" +
                            "\r\n"
            ).getBytes());
            out.write(content);
            out.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
