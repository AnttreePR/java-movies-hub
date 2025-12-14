package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

public class MoviesServer {

    private final MoviesStore moviesStore;
    private final int port;
    private HttpServer server;

    public MoviesServer(MoviesStore moviesStore, int port) {
        this.moviesStore = moviesStore;
        this.port = port;
    }

    public void start() {
        if (server != null) {
            return;
        }
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
            server.createContext("/movies", new MoviesHandler(moviesStore));
            server.createContext("/movies/", new MovieByIdHandler(moviesStore));
            server.start();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void stop() {
        if (server == null) {
            return;
        }
        server.stop(0);
        server = null;
    }

    private static final class MoviesHandler extends BaseHttpHandler {
        private final MoviesStore moviesStore;

        private MoviesHandler(MoviesStore moviesStore) {
            this.moviesStore = moviesStore;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                handleGet(exchange);
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                handlePost(exchange);
                return;
            }

            writeError(exchange, 405, "Не разрешенный метод");
        }

        private void handleGet(HttpExchange exchange) throws IOException {
            String query = exchange.getRequestURI().getQuery();

            if (query == null || query.isBlank()) {
                writeJson(exchange, 200, moviesStore.findAll());
                return;
            }

            // По ТЗ: GET /movies?year=YYYY, иначе 400
            if (!query.startsWith("year=") || query.contains("&") || query.equals("year=")) {
                writeError(exchange, 400, "Некорректный параметр запроса — 'year'.");
                return;
            }

            int year;
            try {
                year = Integer.parseInt(query.substring("year=".length()));
            } catch (NumberFormatException e) {
                writeError(exchange, 400, "Некорректный параметр запроса — 'year'.");
                return;
            }

            writeJson(exchange, 200, moviesStore.findByYear(year));
        }

        private void handlePost(HttpExchange exchange) throws IOException {
            if (!isJsonContentType(exchange)) {
                writeError(exchange, 415, "Неподдерживаемый тип носителя");
                return;
            }

            Movie movie;
            try {
                String body = readBody(exchange);
                movie = gson.fromJson(body, Movie.class);
            } catch (Exception e) {
                writeError(exchange, 400, "Некорректный JSON.");
                return;
            }

            List<String> validationErrors = validateMovie(movie);
            if (!validationErrors.isEmpty()) {
                writeValidationError(exchange, validationErrors);
                return;
            }

            Movie savedMovie = moviesStore.add(movie);
            writeJson(exchange, 201, savedMovie);
        }

        private List<String> validateMovie(Movie movie) {
            List<String> errors = new ArrayList<>();

            String title = movie == null ? null : movie.getTitle();
            if (title == null || title.isBlank()) {
                errors.add("название не должно быть пустым");
            } else if (title.length() > 100) {
                errors.add("название не должно превышать 100 символов");
            }

            int year = movie == null ? 0 : movie.getYear();
            int maxYear = Year.now().getValue() + 1;
            if (year < 1888 || year > maxYear) {
                errors.add("год должен быть между 1888 и " + maxYear);
            }

            return errors;
        }
    }

    private static final class MovieByIdHandler extends BaseHttpHandler {
        private final MoviesStore moviesStore;

        private MovieByIdHandler(MoviesStore moviesStore) {
            this.moviesStore = moviesStore;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String idPart = exchange.getRequestURI().getPath().substring("/movies/".length());

            long id;
            try {
                id = Long.parseLong(idPart);
            } catch (NumberFormatException e) {
                writeError(exchange, 400, "Некорректный ID.");
                return;
            }

            String method = exchange.getRequestMethod();

            if ("GET".equalsIgnoreCase(method)) {
                Movie movie = moviesStore.findById(id);
                if (movie == null) {
                    writeError(exchange, 404, "Фильм не найден.");
                    return;
                }
                writeJson(exchange, 200, movie);
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                boolean deleted = moviesStore.deleteById(id);
                if (!deleted) {
                    writeError(exchange, 404, "Фильм не найден.");
                    return;
                }
                writeNoContent(exchange);
                return;
            }

            writeError(exchange, 405, "Не разрешенный метод");
        }
    }
}
