package model;

import java.io.Serial;
import java.io.Serializable;
import java.util.Locale;
import java.util.Objects;

/**
 * Модель книги для зберігання в бібліотеці та серіалізації.
 */
public class Book implements Serializable {
    @Serial
    private static final long serialVersionUID = 3L;

    private final int id;
    private String title;
    private String author;
    private int year;
    private String language;
    private String publisher;
    private int pages;
    private double rating;
    private ReadingStatus status;

    public Book(
            int id,
            String title,
            String author,
            int year,
            String language,
            String publisher,
            int pages,
            double rating,
            ReadingStatus status
    ) {
        this.id = id;
        this.title = title != null ? title.trim() : "";
        this.author = author != null ? author.trim() : "";
        this.year = year;
        this.language = (language != null && !language.isBlank()) ? language.trim() : "unknown";
        this.publisher = (publisher != null && !publisher.isBlank()) ? publisher.trim() : "Не вказано";
        this.pages = pages;
        this.rating = Math.max(0.0, Math.min(5.0, rating));
        this.status = status != null ? status : ReadingStatus.PLANNED;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title != null ? title.trim() : "";
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author != null ? author.trim() : "";
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = (language != null && !language.isBlank()) ? language.trim() : "unknown";
    }

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = (publisher != null && !publisher.isBlank()) ? publisher.trim() : "Не вказано";
    }

    public int getPages() {
        return pages;
    }

    public void setPages(int pages) {
        this.pages = pages;
    }

    public double getRating() {
        return rating;
    }

    public void setRating(double rating) {
        this.rating = Math.max(0.0, Math.min(5.0, rating));
    }

    public ReadingStatus getStatus() {
        return status;
    }

    public void setStatus(ReadingStatus status) {
        this.status = status != null ? status : ReadingStatus.PLANNED;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Book book)) return false;
        return id == book.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format(Locale.US, "[%d] %s — %s (%d, ★%.2f)", id, title, author, year, rating);
    }
}