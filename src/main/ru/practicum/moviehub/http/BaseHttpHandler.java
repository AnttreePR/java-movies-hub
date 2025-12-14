package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import ru.practicum.moviehub.api.ErrorResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

public abstract class BaseHttpHandler implements HttpHandler {

    protected static final String JsonContentType = "application/json; charset=UTF-8";
    protected final Gson gson = new Gson();

    protected String readBody(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    protected void writeJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] responseBytes = gson.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", JsonContentType);
        exchange.sendResponseHeaders(statusCode, responseBytes.length);
        exchange.getResponseBody().write(responseBytes);
        exchange.close();
    }

    protected void writeNoContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
        exchange.close();
    }

    protected void writeError(HttpExchange exchange, int statusCode, String errorMessage) throws IOException {
        writeJson(exchange, statusCode, new ErrorResponse(errorMessage, null));
    }

    protected void writeValidationError(HttpExchange exchange, List<String> details) throws IOException {
        writeJson(exchange, 422, new ErrorResponse("Ошибка валидации.", details));
    }

    protected boolean isJsonContentType(HttpExchange exchange) {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        return contentType != null && contentType.startsWith("application/json");
    }
}
