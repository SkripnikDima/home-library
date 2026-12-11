package ui;

import model.Book;
import model.ReadingStatus;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Таблична модель даних для відображення каталогу книг у JTable.
 */
public class BookTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {
            "ID", "Назва", "Автор", "Рік", "Мова", "Видавництво", "Сторінки", "Рейтинг", "Статус"
    };

    private final List<Book> books = new ArrayList<>();

    public synchronized void setBooks(List<Book> newBooks) {
        books.clear();
        books.addAll(newBooks);
        fireTableDataChanged();
    }

    public synchronized void addBook(Book book) {
        books.add(book);
        int row = books.size() - 1;
        fireTableRowsInserted(row, row);
    }

    public synchronized void addBooks(List<Book> newBooks) {
        if (newBooks == null || newBooks.isEmpty()) {
            return;
        }
        int startRow = books.size();
        books.addAll(newBooks);
        fireTableRowsInserted(startRow, books.size() - 1);
    }

    public synchronized void updateBook(int modelRow, Book updated) {
        books.set(modelRow, updated);
        fireTableRowsUpdated(modelRow, modelRow);
    }

    public synchronized void removeBook(int modelRow) {
        books.remove(modelRow);
        fireTableRowsDeleted(modelRow, modelRow);
    }

    public synchronized Book getBookAt(int modelRow) {
        return books.get(modelRow);
    }

    /**
     * Повертає потокобезпечну копію списку для серіалізації у фоновому потоці.
     */
    public synchronized List<Book> getBooksSnapshot() {
        return new ArrayList<>(books);
    }

    public synchronized int getNextId() {
        int maxId = 0;
        for (Book book : books) {
            if (book.getId() > maxId) {
                maxId = book.getId();
            }
        }
        return maxId + 1;
    }

    public synchronized Set<String> getUniqueLanguages() {
        Set<String> languages = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Book book : books) {
            if (book.getLanguage() != null && !book.getLanguage().isBlank()) {
                languages.add(book.getLanguage().trim());
            }
        }
        return languages;
    }

    @Override
    public synchronized int getRowCount() {
        return books.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return switch (columnIndex) {
            case 0, 3, 6 -> Integer.class;
            case 7 -> Double.class;
            case 8 -> ReadingStatus.class;
            default -> String.class;
        };
    }

    @Override
    public synchronized Object getValueAt(int rowIndex, int columnIndex) {
        Book book = books.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> book.getId();
            case 1 -> book.getTitle();
            case 2 -> book.getAuthor();
            case 3 -> book.getYear();
            case 4 -> book.getLanguage();
            case 5 -> book.getPublisher();
            case 6 -> book.getPages();
            case 7 -> book.getRating();
            case 8 -> book.getStatus();
            default -> "";
        };
    }
}