package ru.netology;

import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.net.URLEncodedUtils;

import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class Request {
    private final String method;
    private final String path; // Чистый путь, без параметров
    private final List<String> headers;
    private final InputStream body;
    private final List<NameValuePair> queryParams; // Распаршенные параметры

    public Request(String method, String path, List<String> headers, InputStream body) throws URISyntaxException {
        this.method = method;
        this.headers = headers;
        this.body = body;

        // Создаем URI из строки пути (например, "/messages?last=10")
        URI uri = new URI(path);

        // Получаем путь без query (например, "/messages")
        this.path = uri.getPath();

        // Парсим параметры запроса (все, что после ?)
        this.queryParams = URLEncodedUtils.parse(uri, StandardCharsets.UTF_8);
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

    public InputStream getBody() {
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
}