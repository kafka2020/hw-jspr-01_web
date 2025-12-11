package ru.netology;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URISyntaxException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Server {
    private final int port;
    private final ExecutorService threadPool;
    // Ключ - метод (GET, POST), Значение - Map (Ключ - путь, Значение - Handler)
    private final Map<String, Map<String, Handler>> handlers;

    // Лимит 5 МБ на размер тела запроса
    private static final int MAX_FORM_SIZE = 5 * 1024 * 1024;

    public Server(int port, int poolSize) {
        this.port = port;
        this.threadPool = Executors.newFixedThreadPool(poolSize);
        this.handlers = new ConcurrentHashMap<>();
    }

    public void addHandler(String method, String path, Handler handler) {
        if (!handlers.containsKey(method)) {
            handlers.put(method, new ConcurrentHashMap<>());
        }
        handlers.get(method).put(path, handler);
    }

    public void start() {
        try (final var serverSocket = new ServerSocket(port)) {
            System.out.println("Сервер запущен на порту: " + port);
            while (true) {
                final var socket = serverSocket.accept();
                System.out.println("Принято новое соединение от: " + socket.getInetAddress());
                threadPool.submit(() -> handleConnection(socket));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void handleConnection(Socket socket) {
        try (
                socket;
                final var in = new BufferedInputStream(socket.getInputStream()); // 1. Читаем байты!
                final var out = new BufferedOutputStream(socket.getOutputStream())
        ) {
            final var limit = 4096;
            in.mark(limit);
            final var buffer = new byte[limit];
            final var read = in.read(buffer);

            // Ищем Request Line ---
            final var requestLineDelimiter = new byte[]{'\r', '\n'};
            final var requestLineEnd = indexOf(buffer, requestLineDelimiter, 0, read);
            if (requestLineEnd == -1) {
                sendBadRequest(out);
                return;
            }

            final var requestLine = new String(Arrays.copyOf(buffer, requestLineEnd)).split(" ");
            if (requestLine.length != 3) {
                sendBadRequest(out);
                return;
            }

            final var method = requestLine[0];
            final var fullPath = requestLine[1];

            // ЛОГ 1: Запрос пришел
            System.out.println(">> Request: " + method + " " + fullPath);

            // Ищем Заголовки
            final var headersDelimiter = new byte[]{'\r', '\n', '\r', '\n'};
            final var headersStart = requestLineEnd + requestLineDelimiter.length;
            final var headersEnd = indexOf(buffer, headersDelimiter, headersStart, read);
            if (headersEnd == -1) {
                sendBadRequest(out);
                return;
            }

            // Читаем заголовки
            in.reset();
            in.skip(headersStart);

            final var headersBytes = in.readNBytes(headersEnd - headersStart);
            final var headers = Arrays.asList(new String(headersBytes).split("\r\n"));

            // ЛОГ 2: Заголовки (можно раскомментировать, если нужно детально)
             System.out.println("Headers: " + headers);

            // Пропускаем \r\n\r\n
            in.skip(headersDelimiter.length);

            // Читаем Тело (если есть Content-Length)
            byte[] bodyBytes = new byte[0];
            final var contentLength = extractHeader(headers, "Content-Length");
            if (contentLength.isPresent()) {
                final var length = Integer.parseInt(contentLength.get());

                // ЛОГ 3: Длина тела
                System.out.println("Content-Length: " + length);

                if (length > MAX_FORM_SIZE) {
                    // Либо кидаем исключение, либо просто закрываем соединение
                    throw new IOException("Body too large");
                }
                bodyBytes = in.readNBytes(length);

                // ЛОГ 4: Тело (показываем как строку для отладки)
                if (length > 0) {
                    System.out.println("Body: " + new String(bodyBytes));
                }
            }

            // Создаем Request
            Request request;
            try {
                // Передаем ТЕЛО КАК БАЙТЫ!
                request = new Request(method, fullPath, headers, bodyBytes);
            } catch (URISyntaxException e) {
                sendBadRequest(out);
                return;
            }

            // Ищем и вызываем хендлер
            var handlerMap = handlers.get(request.getMethod());
            if (handlerMap == null) { sendNotFound(out); return; }

            var handler = handlerMap.get(request.getPath());
            if (handler == null) { sendNotFound(out); return; }

            handler.handle(request, out);

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static Optional<String> extractHeader(List<String> headers, String header) {
        return headers.stream()
                .filter(o -> o.startsWith(header))
                .map(o -> o.substring(o.indexOf(" ") + 1)) // +1 чтобы убрать пробел
                .map(String::trim)
                .findFirst();
    }

    private static int indexOf(byte[] array, byte[] target, int start, int max) {
        outer:
        for (int i = start; i < max - target.length + 1; i++) {
            for (int j = 0; j < target.length; j++) {
                if (array[i + j] != target[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }


    private void sendNotFound(BufferedOutputStream out) throws IOException {
        out.write((
                "HTTP/1.1 404 Not Found\r\n" +
                        "Content-Length: 0\r\n" +
                        "Connection: close\r\n" +
                        "\r\n"
        ).getBytes());
        out.flush();
    }

    private void sendBadRequest(BufferedOutputStream out) throws IOException {
        out.write((
                "HTTP/1.1 400 Bad Request\r\n" +
                        "Content-Length: 0\r\n" +
                        "Connection: close\r\n" +
                        "\r\n"
        ).getBytes());
        out.flush();
    }
}