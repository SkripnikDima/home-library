package storage;

import model.Book;
import model.ReadingStatus;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Клас для збереження та завантаження каталогу книг
 * у бінарному форматі (серіалізація .dat) та текстовому форматі (.csv).
 * Підтримує як власний формат експорту, так і прямий імпорт датасету Goodreads (books.csv).
 */
public final class LibraryStorage {
    private static final String CSV_HEADER = "id,title,author,year,language,publisher,pages,rating,status";
    private static final String CSV_SPLIT_REGEX = ",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)";
    private static final Pattern YEAR_PATTERN = Pattern.compile("\\b(1[5-9]\\d{2}|20[0-2]\\d)\\b");

    private LibraryStorage() {
    }

    /**
     * Серіалізує список книг у бінарний файл.
     */
    public static void saveBinary(List<Book> books, File file) throws IOException {
        ArrayList<Book> listToSave = new ArrayList<>(books);
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new BufferedOutputStream(new FileOutputStream(file)))) {
            oos.writeObject(listToSave);
        }
    }

    /**
     * Десеріалізує список книг із бінарного файлу.
     * Якщо файл ще не створено, повертає порожній список.
     */
    public static List<Book> loadBinary(File file) throws IOException, ClassNotFoundException {
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try (ObjectInputStream ois = new ObjectInputStream(
                new BufferedInputStream(new FileInputStream(file)))) {
            Object obj = ois.readObject();
            if (obj instanceof List<?> rawList) {
                List<Book> result = new ArrayList<>(rawList.size());
                for (Object item : rawList) {
                    if (item instanceof Book book) {
                        result.add(book);
                    }
                }
                return result;
            }
            return new ArrayList<>();
        }
    }

    /**
     * Експортує список книг у текстовий CSV-файл у кодуванні UTF-8.
     */
    public static void exportCsv(List<Book> books, File file) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            writer.write(CSV_HEADER);
            writer.newLine();
            for (Book book : books) {
                writer.write(toCsvLine(book));
                writer.newLine();
            }
        }
    }

    /**
     * Імпортує книги з CSV-файлу. Автоматично розпізнає власний формат
     * програми або сирий датасет Goodreads (books.csv).
     */
    public static List<Book> importCsv(File file) throws IOException {
        List<Book> books = new ArrayList<>();
        int autoId = 1;
        boolean goodreadsFormat = false;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            boolean isFirstLine = true;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                // Видаляємо UTF-8 BOM, якщо файл збережено в Excel
                if (isFirstLine && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }

                String[] parts = line.split(CSV_SPLIT_REGEX, -1);

                if (isFirstLine) {
                    isFirstLine = false;
                    String firstCol = unescapeCsv(parts[0]).toLowerCase(Locale.ROOT);
                    if (firstCol.equals("bookid") || (parts.length >= 12 && !isInteger(firstCol))) {
                        goodreadsFormat = true;
                        continue;
                    }
                    if (!isInteger(firstCol)) {
                        continue;
                    }
                }

                Book parsed = goodreadsFormat
                        ? parseGoodreadsRow(parts, autoId)
                        : parseNativeRow(parts, autoId);

                if (parsed != null) {
                    books.add(parsed);
                    autoId = Math.max(autoId, parsed.getId()) + 1;
                }
            }
        }
        return books;
    }

    /**
     * Парсинг рядка власного формату:
     * id,title,author,year,language,publisher,pages,rating,status
     */
    private static Book parseNativeRow(String[] parts, int fallbackId) {
        if (parts.length < 8) {
            return null;
        }
        int id = parseIntOrDefault(unescapeCsv(parts[0]), fallbackId);
        String title = unescapeCsv(parts[1]);
        String author = unescapeCsv(parts[2]);
        int year = parseIntOrDefault(unescapeCsv(parts[3]), 0);
        String language = unescapeCsv(parts[4]);
        String publisher = unescapeCsv(parts[5]);
        int pages = parseIntOrDefault(unescapeCsv(parts[6]), 0);
        double rating = parseDoubleOrDefault(unescapeCsv(parts[7]), 0.0);
        ReadingStatus status = parts.length >= 9
                ? ReadingStatus.fromString(unescapeCsv(parts[8]))
                : ReadingStatus.PLANNED;

        if (title.isEmpty()) {
            return null;
        }
        return new Book(id, title, author, year, language, publisher, pages, rating, status);
    }

    /**
     * Парсинг рядка оригінального датасету Goodreads (12 стовпців):
     * bookID,title,authors,average_rating,isbn,isbn13,language_code,num_pages,
     * ratings_count,text_reviews_count,publication_date,publisher
     */
    private static Book parseGoodreadsRow(String[] parts, int fallbackId) {
        // Пропускаємо пошкоджені рядки з зайвою комою в авторі
        if (parts.length != 12) {
            return null;
        }
        int id = parseIntOrDefault(unescapeCsv(parts[0]), fallbackId);
        String title = unescapeCsv(parts[1]);
        String author = unescapeCsv(parts[2]).replace("/", ", ");
        double rating = parseDoubleOrDefault(unescapeCsv(parts[3]), 0.0);
        String language = unescapeCsv(parts[6]);
        int pages = parseIntOrDefault(unescapeCsv(parts[7]), 0);
        int year = extractYear(unescapeCsv(parts[10]));
        String publisher = unescapeCsv(parts[11]);

        if (title.isEmpty() || pages <= 0) {
            return null;
        }
        return new Book(id, title, author, year, language, publisher, pages, rating, ReadingStatus.PLANNED);
    }

    private static int extractYear(String dateStr) {
        Matcher matcher = YEAR_PATTERN.matcher(dateStr);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        return 0;
    }

    private static String toCsvLine(Book book) {
        return book.getId() + ","
                + escapeCsv(book.getTitle()) + ","
                + escapeCsv(book.getAuthor()) + ","
                + book.getYear() + ","
                + escapeCsv(book.getLanguage()) + ","
                + escapeCsv(book.getPublisher()) + ","
                + book.getPages() + ","
                + String.format(Locale.US, "%.2f", book.getRating()) + ","
                + book.getStatus().name();
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static String unescapeCsv(String value) {
        String trimmed = value.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).replace("\"\"", "\"");
        }
        return trimmed;
    }

    private static boolean isInteger(String s) {
        try {
            Integer.parseInt(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static int parseIntOrDefault(String s, int fallback) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDoubleOrDefault(String s, double fallback) {
        try {
            return Double.parseDouble(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}