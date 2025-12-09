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
        final var validPaths = List.of("/index.html", "/spring.svg", "/spring.png", "/resources.html", "/styles.css", "/app.js", "/links.html", "/forms.html", "/classic.html", "/events.html", "/events.js", "/form.html");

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
