package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MoviesStore {

    private final Map<Long, Movie> moviesById = new LinkedHashMap<>();
    private long nextId = 1;

    public Movie add(Movie movie) {
        movie.setId(nextId++);
        moviesById.put(movie.getId(), movie);
        return movie;
    }

    public Movie findById(long id) {
        return moviesById.get(id);
    }

    public List<Movie> findAll() {
        return new ArrayList<>(moviesById.values());
    }

    public boolean deleteById(long id) {
        return moviesById.remove(id) != null;
    }

    public List<Movie> findByYear(int year) {
        List<Movie> result = new ArrayList<>();
        for (Movie movie : moviesById.values()) {
            if (movie.getYear() == year) {
                result.add(movie);
            }
        }
        return result;
    }

    public void clear() {
        moviesById.clear();
        nextId = 1;
    }
}
