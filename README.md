# Java HTTP Server

Многопоточный HTTP-сервер на Java, реализующий обработку запросов с параметрами (Query), форм (`x-www-form-urlencoded`) и загрузку файлов (`multipart/form-data`).

Задание выполнено в рамках домашнего задания к занятию «1.2. Формы и форматы передачи данных».

## Функциональность

Сервер умеет:
1.  **Обрабатывать GET-параметры** (`Query String`).
    *   Парсинг строки запроса (например, `/messages?last=10&tag=java`).
    *   Поддержка нескольких параметров с одинаковым именем.
2.  **Обрабатывать POST-формы** (`application/x-www-form-urlencoded`).
    *   Автоматическое извлечение параметров из тела запроса.
3.  **Принимать файлы** (`multipart/form-data`).
    *   Парсинг смешанных запросов (текстовые поля + файлы).
    *   Сохранение загруженных файлов в папку `uploads`.
4.  **Работать с бинарными данными**.
    *   Использование `BufferedInputStream` для корректной работы с файлами и изображениями.

## Технологии и Зависимости

Для реализации парсинга используются библиотеки Apache.

В `pom.xml` добавлены:
*   **Apache HttpComponents Client 5** — для утилиты `URLEncodedUtils` (парсинг Query и UrlEncoded).
*   **Apache Commons FileUpload** — для надежного парсинга Multipart-запросов.

## Архитектура и Решения

### Класс `Request`
Центральный элемент архитектуры. В отличие от простой реализации, он инкапсулирует всю логику разбора HTTP-запроса:
*   **Ленивый/Умный парсинг**: Тело запроса считывается как массив байтов (`byte[]`), что позволяет работать с любыми кодировками и бинарными файлами.
*   **Автоопределение типа**: Конструктор сам проверяет заголовок `Content-Type` и запускает соответствующий парсер (Query, UrlEncoded или Multipart).

### Класс `Server`
*   Использует `ExecutorService` (Thread Pool) на 64 потока для конкурентной обработки запросов.
*   Хранит хендлеры в `ConcurrentHashMap` для потокобезопасного доступа.

## Примеры использования

### 1. Получение Query параметров (GET)

```
server.addHandler("GET", "/messages", (request, responseStream) -> {
// Получить один параметр (?inbox=10)
String inbox = request.getQueryParam("inbox");

    // Получить список параметров (?tag=work&tag=urgent)
    List<String> tags = request.getQueryParams("tag");
    
    // Логика ответа...
    });
```

### 2. Обработка формы логина (POST x-www-form-urlencoded)

```
server.addHandler("POST", "/login", (request, responseStream) -> {
// Параметры извлекаются автоматически из тела
String user = request.getPostParam("user");
String pass = request.getPostParam("pass");

    System.out.println("Login attempt: " + user);
    });
```

### 3. Загрузка файлов (POST multipart/form-data)

```
server.addHandler("POST", "/upload", (request, responseStream) -> {
List<FileItem> parts = request.getParts();

    for (FileItem part : parts) {
        if (!part.isFormField()) {
            // Это файл
            String fileName = part.getName();
            part.write(new File("uploads", fileName));
            System.out.println("File saved: " + fileName);
        } else {
            // Это текстовое поле формы
            System.out.println("Field: " + part.getFieldName() + " = " + part.getString());
        }
    }
    });
```

## Запуск

1.  Убедитесь, что установлен **JDK 24+** и **Maven**.
2.  Склонируйте репозиторий.
3.  Соберите проект:
    ```
    mvn clean package
    ```
4.  Запустите класс `Main`. Сервер стартует на порту **9999**.
5.  Файлы загружаются в создаваемую папку `uploads` в корне проекта.