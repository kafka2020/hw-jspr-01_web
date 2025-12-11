package ru.netology;

import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.FileUploadException;
import org.apache.commons.fileupload.RequestContext;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.hc.core5.http.NameValuePair;
import org.apache.hc.core5.net.URLEncodedUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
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
    private final byte[] body;
    private final List<NameValuePair> queryParams; // Распаршенные параметры
    private List<NameValuePair> postParams = new ArrayList<>();

    // Части multipart запроса
    private List<FileItem> parts = new ArrayList<>();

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

        // Multipart (файлы)
        if (contentType != null && contentType.toLowerCase().startsWith("multipart/form-data")) {
            parseMultipart();
        }
    }

    private void parseMultipart() {
        System.out.println("--- DEBUG MULTIPART ---");
        System.out.println("Body length: " + body.length);
        String ct = getHeader("Content-Type");
        System.out.println("Content-Type header: '" + ct + "'");

        if (ct == null) {
            System.out.println("ERROR: Content-Type is NULL! Parsing aborted.");
            return;
        }

        DiskFileItemFactory factory = new DiskFileItemFactory();
        org.apache.commons.fileupload.FileUpload upload = new org.apache.commons.fileupload.FileUpload(factory);
        upload.setHeaderEncoding("UTF-8");

        try {
            this.parts = upload.parseRequest(new RequestContext() {
                @Override
                public String getCharacterEncoding() { return "UTF-8"; }

                @Override
                public String getContentType() { return ct; }

                @Override
                public int getContentLength() { return body.length; }

                @Override
                public InputStream getInputStream() { return new ByteArrayInputStream(body); }
            });

            System.out.println("Parsed parts count: " + parts.size());

        } catch (FileUploadException e) {
            System.out.println("FileUpload Exception:");
            e.printStackTrace();
        }
    }

    public String getHeader(String headerName) {
        for (String header : headers) {
            // Игнорируем регистр при поиске
            if (header.toLowerCase().startsWith(headerName.toLowerCase() + ":")) {
                return header.substring(header.indexOf(":") + 1).trim();
            }
        }
        return null;
    }

    // Методы для получения частей (файлов)
    public FileItem getPart(String name) {
        for (FileItem item : parts) {
            if (item.getFieldName().equals(name)) return item;
        }
        return null;
    }

    public List<FileItem> getParts() {
        return parts;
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