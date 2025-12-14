package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Year;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {

    private static final Gson gson = new Gson();

    private static HttpClient client;
    private static MoviesStore moviesStore;
    private static MoviesServer moviesServer;

    @BeforeAll
    static void beforeAll() {
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        moviesStore = new MoviesStore();
        moviesServer = new MoviesServer(moviesStore, 8080);
        moviesServer.start();
    }

    @BeforeEach
    void beforeEach() {
        moviesStore.clear();
    }

    @AfterAll
    static void afterAll() {
        moviesServer.stop();
    }

    @Test
    void getMoviesWhenEmptyReturnsEmptyArray() throws Exception {
        HttpResponse<String> response = sendGet("http://localhost:8080/movies");

        assertEquals(200, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
        assertEquals("[]", response.body());
    }

    @Test
    void postMovieWhenValidReturnsCreatedMovie() throws Exception {
        String json = """
                {"title":"Inception","year":2010}
                """;

        HttpResponse<String> response = sendPostJson("http://localhost:8080/movies", json);

        assertEquals(201, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));

        Movie created = gson.fromJson(response.body(), Movie.class);
        assertTrue(created.getId() > 0);
        assertEquals("Inception", created.getTitle());
        assertEquals(2010, created.getYear());
    }

    @Test
    void getMoviesReturnsAddedMovies() throws Exception {
        Movie created = createMovie("Inception", 2010);

        HttpResponse<String> response = sendGet("http://localhost:8080/movies");

        assertEquals(200, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));

        List<Movie> movies = gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());
        assertEquals(1, movies.size());
        assertEquals(created.getId(), movies.get(0).getId());
    }

    @Test
    void postMovieWhenTitleEmptyReturns422() throws Exception {
        String json = """
                {"title":"","year":2010}
                """;

        HttpResponse<String> response = sendPostJson("http://localhost:8080/movies", json);

        assertEquals(422, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
        assertEquals("Ошибка валидации.", error.getError());
        assertNotNull(error.getDetails());
        assertTrue(error.getDetails().stream().anyMatch(s -> s.contains("название")));
    }

    @Test
    void postMovieWhenTitleTooLongReturns422() throws Exception {
        String longTitle = "a".repeat(101);
        String json = """
                {"title":"%s","year":2010}
                """.formatted(longTitle);

        HttpResponse<String> response = sendPostJson("http://localhost:8080/movies", json);

        assertEquals(422, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void postMovieWhenYearOutOfRangeReturns422() throws Exception {
        int maxYear = Year.now().getValue() + 1;
        String json = """
                {"title":"Ok","year":%d}
                """.formatted(maxYear + 1);

        HttpResponse<String> response = sendPostJson("http://localhost:8080/movies", json);

        assertEquals(422, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void postMovieWhenWrongContentTypeReturns415() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8080/movies"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("{}", StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(415, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void postMovieWhenInvalidJsonReturns400() throws Exception {
        HttpResponse<String> response = sendPostJson("http://localhost:8080/movies", "{bad");

        assertEquals(400, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void getMovieByIdWhenExistsReturnsMovie() throws Exception {
        Movie created = createMovie("Inception", 2010);

        HttpResponse<String> response = sendGet("http://localhost:8080/movies/" + created.getId());

        assertEquals(200, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));

        Movie found = gson.fromJson(response.body(), Movie.class);
        assertEquals(created.getId(), found.getId());
    }

    @Test
    void getMovieByIdWhenNotFoundReturns404() throws Exception {
        HttpResponse<String> response = sendGet("http://localhost:8080/movies/999");

        assertEquals(404, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void getMovieByIdWhenIdNotNumberReturns400() throws Exception {
        HttpResponse<String> response = sendGet("http://localhost:8080/movies/abc");

        assertEquals(400, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void deleteMovieByIdWhenExistsReturns204() throws Exception {
        Movie created = createMovie("Inception", 2010);

        HttpResponse<String> response = sendDelete("http://localhost:8080/movies/" + created.getId());

        assertEquals(204, response.statusCode());
    }

    @Test
    void deleteMovieByIdWhenNotFoundReturns404() throws Exception {
        HttpResponse<String> response = sendDelete("http://localhost:8080/movies/999");

        assertEquals(404, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void deleteMovieByIdWhenIdNotNumberReturns400() throws Exception {
        HttpResponse<String> response = sendDelete("http://localhost:8080/movies/abc");

        assertEquals(400, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void getMoviesByYearReturnsFilteredMovies() throws Exception {
        createMovie("A", 2010);
        createMovie("B", 2011);

        HttpResponse<String> response = sendGet("http://localhost:8080/movies?year=2010");

        assertEquals(200, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));

        List<Movie> movies = gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());
        assertEquals(1, movies.size());
        assertEquals(2010, movies.get(0).getYear());
    }

    @Test
    void getMoviesByYearWhenNoMatchesReturnsEmptyList() throws Exception {
        createMovie("A", 2010);

        HttpResponse<String> response = sendGet("http://localhost:8080/movies?year=2011");

        assertEquals(200, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
        assertEquals("[]", response.body());
    }

    @Test
    void getMoviesByYearWhenYearNotNumberReturns400() throws Exception {
        HttpResponse<String> response = sendGet("http://localhost:8080/movies?year=abc");

        assertEquals(400, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void methodNotAllowedOnMoviesReturns405() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8080/movies"))
                .PUT(HttpRequest.BodyPublishers.ofString("{}", StandardCharsets.UTF_8))
                .header("Content-Type", "application/json; charset=UTF-8")
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(405, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    @Test
    void methodNotAllowedOnMovieByIdReturns405() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8080/movies/1"))
                .POST(HttpRequest.BodyPublishers.ofString("{}", StandardCharsets.UTF_8))
                .header("Content-Type", "application/json; charset=UTF-8")
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(405, response.statusCode());
        assertEquals("application/json; charset=UTF-8", firstHeader(response, "Content-Type"));
    }

    private static Movie createMovie(String title, int year) throws Exception {
        String json = """
                {"title":"%s","year":%d}
                """.formatted(title, year);

        HttpResponse<String> response = sendPostJson("http://localhost:8080/movies", json);
        return gson.fromJson(response.body(), Movie.class);
    }

    private static HttpResponse<String> sendGet(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static HttpResponse<String> sendPostJson(String url, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static HttpResponse<String> sendDelete(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .DELETE()
                .build();

        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String firstHeader(HttpResponse<String> response, String headerName) {
        return response.headers().firstValue(headerName).orElse("");
    }
}
