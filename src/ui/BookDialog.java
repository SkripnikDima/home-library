package ui;

import model.Book;
import model.ReadingStatus;

import javax.swing.*;
import java.awt.*;
import java.time.Year;
import java.util.Locale;
import java.util.Set;

/**
 * Модальне діалогове вікно для додавання та редагування книги.
 */
public class BookDialog extends JDialog {
    private final JTextField titleField = new JTextField(24);
    private final JTextField authorField = new JTextField(24);
    private final JTextField yearField = new JTextField(10);
    private final JComboBox<String> languageCombo = new JComboBox<>();
    private final JTextField publisherField = new JTextField(24);
    private final JTextField pagesField = new JTextField(10);
    private final JTextField ratingField = new JTextField(10);
    private final JComboBox<ReadingStatus> statusCombo = new JComboBox<>(ReadingStatus.values());

    private final int bookId;
    private Book result;

    public BookDialog(Frame owner, Book existingBook, int nextId, Set<String> existingLanguages) {
        super(owner, existingBook == null ? "Додати книгу" : "Редагувати книгу", true);
        this.bookId = existingBook != null ? existingBook.getId() : nextId;

        languageCombo.setEditable(true);
        for (String lang : existingLanguages) {
            languageCombo.addItem(lang);
        }

        if (existingBook != null) {
            titleField.setText(existingBook.getTitle());
            authorField.setText(existingBook.getAuthor());
            yearField.setText(String.valueOf(existingBook.getYear()));
            languageCombo.setSelectedItem(existingBook.getLanguage());
            publisherField.setText(existingBook.getPublisher());
            pagesField.setText(String.valueOf(existingBook.getPages()));
            ratingField.setText(String.format(Locale.US, "%.2f", existingBook.getRating()));
            statusCombo.setSelectedItem(existingBook.getStatus());
        } else {
            languageCombo.setSelectedItem("eng");
            ratingField.setText("0.00");
        }

        setLayout(new BorderLayout(10, 10));
        add(buildFormPanel(), BorderLayout.CENTER);
        add(buildButtonPanel(), BorderLayout.SOUTH);

        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private JPanel buildFormPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 5, 15));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        addField(panel, gbc, 0, "Назва:", titleField);
        addField(panel, gbc, 1, "Автор:", authorField);
        addField(panel, gbc, 2, "Рік видання:", yearField);
        addField(panel, gbc, 3, "Мова (код):", languageCombo);
        addField(panel, gbc, 4, "Видавництво:", publisherField);
        addField(panel, gbc, 5, "Кількість сторінок:", pagesField);
        addField(panel, gbc, 6, "Рейтинг (0.0 – 5.0):", ratingField);
        addField(panel, gbc, 7, "Статус:", statusCombo);

        return panel;
    }

    private void addField(JPanel panel, GridBagConstraints gbc, int row, String labelText, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        panel.add(new JLabel(labelText), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(field, gbc);
    }

    private JPanel buildButtonPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));

        JButton okButton = new JButton("Зберегти");
        JButton cancelButton = new JButton("Скасувати");

        okButton.addActionListener(_ -> onConfirm());
        cancelButton.addActionListener(_ -> dispose());

        getRootPane().setDefaultButton(okButton);

        panel.add(okButton);
        panel.add(cancelButton);
        return panel;
    }

    private void onConfirm() {
        String title = titleField.getText().trim();
        String author = authorField.getText().trim();
        Object langItem = languageCombo.getEditor().getItem();
        String language = langItem != null ? langItem.toString().trim() : "";
        String publisher = publisherField.getText().trim();

        if (title.isEmpty() || author.isEmpty() || language.isEmpty()) {
            showValidationError("Поля «Назва», «Автор» та «Мова» не можуть бути порожніми.");
            return;
        }

        int year;
        int currentYear = Year.now().getValue();
        try {
            year = Integer.parseInt(yearField.getText().trim());
            if (year <= 0 || year > currentYear + 1) {
                showValidationError("Введіть коректний рік видання (від 1 до " + (currentYear + 1) + ").");
                return;
            }
        } catch (NumberFormatException ex) {
            showValidationError("Рік видання має бути цілим числом.");
            return;
        }

        int pages;
        try {
            pages = Integer.parseInt(pagesField.getText().trim());
            if (pages <= 0) {
                showValidationError("Кількість сторінок має бути більшою за 0.");
                return;
            }
        } catch (NumberFormatException ex) {
            showValidationError("Кількість сторінок має бути цілим числом.");
            return;
        }

        double rating;
        try {
            rating = Double.parseDouble(ratingField.getText().trim().replace(',', '.'));
            if (rating < 0.0 || rating > 5.0) {
                showValidationError("Рейтинг має бути в межах від 0.0 до 5.0.");
                return;
            }
        } catch (NumberFormatException ex) {
            showValidationError("Рейтинг має бути числом (наприклад, 4.55).");
            return;
        }

        ReadingStatus status = (ReadingStatus) statusCombo.getSelectedItem();
        result = new Book(bookId, title, author, year, language, publisher, pages, rating, status);
        dispose();
    }

    private void showValidationError(String message) {
        JOptionPane.showMessageDialog(this, message, "Помилка введення", JOptionPane.WARNING_MESSAGE);
    }

    public Book showDialog() {
        setVisible(true);
        return result;
    }
}