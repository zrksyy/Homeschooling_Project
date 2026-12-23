package id.edu.homeschool.dao;

import java.util.List;
import java.util.Optional;

/** Persistence abstraction shared by JSON daos. */
public interface Dao<T> {
    List<T> findAll();
    Optional<T> findById(String id);
    T save(T entity);
    boolean deleteById(String id);
}
