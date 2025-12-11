package ru.netology;

import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.net.URLEncodedUtils;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class Request {
    private final String method;
    private final String path; // Чистый путь, без параметров
    private final List<String> headers;
    private final byte[] body;
    private final List<NameValuePair> queryParams; // Распаршенные параметры
    private List<NameValuePair> postParams = new ArrayList<>();

    public Request(String method, String path, List<String> headers, byte[] body) throws URISyntaxException, IOException {
        this.method = method;
        this.headers = headers;
        this.body = body;

        // Создаем URI из строки пути (например, "/messages?last=10")
        URI uri = new URI(path);

        // Получаем путь без query (например, "/messages")
        this.path = uri.getPath();

        // Парсим параметры запроса (все, что после ?)
        this.queryParams = URLEncodedUtils.parse(uri, StandardCharsets.UTF_8);

        // Проверяем Content-Type (используем вспомогательный метод)
        String contentType = getHeader("Content-Type");

        if (contentType != null && contentType.contains("application/x-www-form-urlencoded")) {

            // Получаем длину тела
            String contentLengthStr = getHeader("Content-Length");

            // Если это форма и тело не пустое
            if (contentType != null
                    && contentType.contains("application/x-www-form-urlencoded")
                    && body.length > 0) {
                int length = Integer.parseInt(contentLengthStr);

                // Преобразуем байты в строку ТОЛЬКО ТУТ для парсинга
                String bodyString = new String(body, StandardCharsets.UTF_8);
                this.postParams = URLEncodedUtils.parse(bodyString, StandardCharsets.UTF_8);
            }
        }
    }

    // Вспомогательный метод для поиска заголовка
    private String getHeader(String headerName) {
        for (String header : headers) {
            if (header.startsWith(headerName + ":")) {
                return header.substring(header.indexOf(":") + 1).trim();
            }
        }
        return null;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public List<String> getHeaders() {
        return headers;
    }

    public byte[] getBody() {
        return body;
    }

    // Возвращает одно значение параметра по имени (первое найденное)
    public String getQueryParam(String name) {
        for (NameValuePair param : queryParams) {
            if (param.getName().equals(name)) {
                return param.getValue();
            }
        }
        return null;
    }

    // Возвращает список значений параметра по имени (для ?id=1&id=2)
    public List<String> getQueryParams(String name) {
        List<String> values = new ArrayList<>();
        for (NameValuePair param : queryParams) {
            if (param.getName().equals(name)) {
                values.add(param.getValue());
            }
        }
        return values;
    }

    // Возвращает все параметры "как есть"
    public List<NameValuePair> getAllQueryParams() {
        return queryParams;
    }

    public String getPostParam(String name) {
        return getParam(name, postParams);
    }

    public List<String> getPostParams(String name) {
        return getParams(name, postParams);
    }

    public List<NameValuePair> getAllPostParams() {
        return postParams;
    }

    // Общая логика поиска
    private String getParam(String name, List<NameValuePair> source) {
        for (NameValuePair param : source) {
            if (param.getName().equals(name)) {
                return param.getValue();
            }
        }
        return null;
    }

    private List<String> getParams(String name, List<NameValuePair> source) {
        List<String> values = new ArrayList<>();
        for (NameValuePair param : source) {
            if (param.getName().equals(name)) {
                values.add(param.getValue());
            }
        }
        return values;
    }
}