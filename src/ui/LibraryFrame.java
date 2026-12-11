package ui;

import model.Book;
import model.ReadingStatus;
import storage.AutoSaveWorker;
import storage.LibraryStorage;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Головне вікно програми «Домашня бібліотека».
 */
public class LibraryFrame extends JFrame {
    private static final File DEFAULT_DATA_FILE = new File("library.dat");
    private static final int AUTO_SAVE_INTERVAL_SECONDS = 30;
    private static final String ALL_LANGUAGES = "Усі мови";
    private static final String ALL_STATUSES = "Усі статуси";

    private final BookTableModel tableModel = new BookTableModel();
    private final JTable table = new JTable(tableModel);
    private final TableRowSorter<BookTableModel> sorter = new TableRowSorter<>(tableModel);

    private final JTextField searchField = new JTextField(18);
    private final JComboBox<String> languageFilterCombo = new JComboBox<>();
    private final JComboBox<Object> statusFilterCombo = new JComboBox<>();

    private final JLabel countStatusLabel = new JLabel();
    private final JLabel saveStatusLabel = new JLabel("Готово до роботи");

    private final AutoSaveWorker autoSaveWorker;
    private boolean updatingFilters = false;

    public LibraryFrame() {
        super("Домашня бібліотека — Каталог книг");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(1120, 640);
        setMinimumSize(new Dimension(860, 480));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(0, 5));

        setJMenuBar(buildMenuBar());
        add(buildTopPanel(), BorderLayout.NORTH);
        add(buildTablePanel(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        loadInitialData();

        autoSaveWorker = new AutoSaveWorker(
                DEFAULT_DATA_FILE,
                tableModel::getBooksSnapshot,
                statusText -> SwingUtilities.invokeLater(() -> saveStatusLabel.setText(statusText)),
                AUTO_SAVE_INTERVAL_SECONDS
        );

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                exitApplication();
            }
        });

        refreshLanguageFilter();
        updateCountStatus();
    }

    // =========================================================================
    // Побудова елементів інтерфейсу
    // =========================================================================

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        // Меню «Файл»
        JMenu fileMenu = new JMenu("Файл");
        fileMenu.setMnemonic('Ф');

        JMenuItem saveItem = new JMenuItem("Зберегти зараз");
        saveItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK));
        saveItem.addActionListener(_ -> saveManually());

        JMenuItem importCsvItem = new JMenuItem("Імпорт із CSV...");
        importCsvItem.addActionListener(_ -> importFromCsv());

        JMenuItem exportCsvItem = new JMenuItem("Експорт у CSV...");
        exportCsvItem.addActionListener(_ -> exportToCsv());

        JMenuItem exitItem = new JMenuItem("Вихід");
        exitItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK));
        exitItem.addActionListener(_ -> exitApplication());

        fileMenu.add(saveItem);
        fileMenu.addSeparator();
        fileMenu.add(importCsvItem);
        fileMenu.add(exportCsvItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        // Меню «Книги»
        JMenu booksMenu = new JMenu("Книги");
        booksMenu.setMnemonic('К');

        JMenuItem addItem = new JMenuItem("Додати книгу");
        addItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK));
        addItem.addActionListener(_ -> addBook());

        JMenuItem editItem = new JMenuItem("Редагувати обрану");
        editItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_E, InputEvent.CTRL_DOWN_MASK));
        editItem.addActionListener(_ -> editSelectedBook());

        JMenuItem deleteItem = new JMenuItem("Видалити обрану");
        deleteItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        deleteItem.addActionListener(_ -> deleteSelectedBook());

        booksMenu.add(addItem);
        booksMenu.add(editItem);
        booksMenu.add(deleteItem);

        // Меню «Вигляд» (динамічне перемикання Look-and-Feel)
        JMenu viewMenu = new JMenu("Вигляд");
        viewMenu.setMnemonic('В');
        buildLookAndFeelMenu(viewMenu);

        // Меню «Довідка»
        JMenu helpMenu = new JMenu("Довідка");
        helpMenu.setMnemonic('Д');

        JMenuItem aboutItem = new JMenuItem("Про програму");
        aboutItem.addActionListener(_ -> showAboutDialog());
        helpMenu.add(aboutItem);

        menuBar.add(fileMenu);
        menuBar.add(booksMenu);
        menuBar.add(viewMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    private void buildLookAndFeelMenu(JMenu viewMenu) {
        ButtonGroup lafGroup = new ButtonGroup();
        String currentLafClass = UIManager.getLookAndFeel().getClass().getName();

        for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(
                    info.getName(),
                    info.getClassName().equals(currentLafClass)
            );
            item.addActionListener(_ -> switchLookAndFeel(info.getClassName()));
            lafGroup.add(item);
            viewMenu.add(item);
        }
    }

    private JPanel buildTopPanel() {
        JPanel topPanel = new JPanel(new BorderLayout(0, 4));

        // Панель швидких дій
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);

        JButton addBtn = new JButton("Додати");
        addBtn.setToolTipText("Додати нову книгу (Ctrl+N)");
        addBtn.addActionListener(_ -> addBook());

        JButton editBtn = new JButton("Редагувати");
        editBtn.setToolTipText("Редагувати обрану книгу (Ctrl+E)");
        editBtn.addActionListener(_ -> editSelectedBook());

        JButton deleteBtn = new JButton("Видалити");
        deleteBtn.setToolTipText("Видалити обрану книгу (Delete)");
        deleteBtn.addActionListener(_ -> deleteSelectedBook());

        JButton saveBtn = new JButton("Зберегти");
        saveBtn.setToolTipText("Зберегти зміни у library.dat (Ctrl+S)");
        saveBtn.addActionListener(_ -> saveManually());

        toolBar.add(addBtn);
        toolBar.add(editBtn);
        toolBar.add(deleteBtn);
        toolBar.addSeparator();
        toolBar.add(saveBtn);

        // Панель пошуку та фільтрації
        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        filterPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, new Color(210, 210, 210)));

        searchField.setToolTipText("Пошук за назвою, автором або видавництвом");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { if (!updatingFilters) applyFilters(); }
            @Override
            public void removeUpdate(DocumentEvent e) { if (!updatingFilters) applyFilters(); }
            @Override
            public void changedUpdate(DocumentEvent e) { if (!updatingFilters) applyFilters(); }
        });

        languageFilterCombo.setPreferredSize(new Dimension(130, 26));
        languageFilterCombo.addActionListener(_ -> {
            if (!updatingFilters) applyFilters();
        });

        statusFilterCombo.addItem(ALL_STATUSES);
        for (ReadingStatus status : ReadingStatus.values()) {
            statusFilterCombo.addItem(status);
        }
        statusFilterCombo.setPreferredSize(new Dimension(135, 26));
        statusFilterCombo.addActionListener(_ -> {
            if (!updatingFilters) applyFilters();
        });

        JButton resetFilterBtn = new JButton("Скинути фільтри");
        resetFilterBtn.addActionListener(_ -> resetFilters());

        filterPanel.add(new JLabel("Пошук:"));
        filterPanel.add(searchField);
        filterPanel.add(new JLabel("Мова:"));
        filterPanel.add(languageFilterCombo);
        filterPanel.add(new JLabel("Статус:"));
        filterPanel.add(statusFilterCombo);
        filterPanel.add(resetFilterBtn);

        topPanel.add(toolBar, BorderLayout.NORTH);
        topPanel.add(filterPanel, BorderLayout.SOUTH);
        return topPanel;
    }

    private JScrollPane buildTablePanel() {
        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(26);
        table.setAutoCreateRowSorter(false);
        table.getTableHeader().setReorderingAllowed(false);

        // Пропорційні ширини: ID, Назва, Автор, Рік, Мова, Видавництво, Сторінки, Рейтинг, Статус
        int[] widths = {50, 270, 185, 55, 65, 165, 75, 70, 100};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }

        // Вирівнювання числових стовпців і коду мови по центру
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        table.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);
        table.getColumnModel().getColumn(3).setCellRenderer(centerRenderer);
        table.getColumnModel().getColumn(4).setCellRenderer(centerRenderer);
        table.getColumnModel().getColumn(6).setCellRenderer(centerRenderer);

        // Форматування рейтингу до 2 знаків після крапки
        DefaultTableCellRenderer ratingRenderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                if (value instanceof Double d) {
                    setText(String.format(Locale.US, "%.2f", d));
                } else {
                    super.setValue(value);
                }
            }
        };
        ratingRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        table.getColumnModel().getColumn(7).setCellRenderer(ratingRenderer);

        // Подвійний клік по рядку відкриває редагування
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() != -1) {
                    editSelectedBook();
                }
            }
        });

        return new JScrollPane(table);
    }

    private JPanel buildStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(200, 200, 200)),
                BorderFactory.createEmptyBorder(5, 12, 5, 12)
        ));
        statusBar.add(countStatusLabel, BorderLayout.WEST);
        statusBar.add(saveStatusLabel, BorderLayout.EAST);
        return statusBar;
    }

    // =========================================================================
    // Операції над даними
    // =========================================================================

    private void loadInitialData() {
        try {
            List<Book> loaded = LibraryStorage.loadBinary(DEFAULT_DATA_FILE);
            tableModel.setBooks(loaded);
            if (!loaded.isEmpty()) {
                saveStatusLabel.setText("Завантажено з " + DEFAULT_DATA_FILE.getName());
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Не вдалося прочитати " + DEFAULT_DATA_FILE.getName() + ": " + e.getMessage(),
                    "Помилка завантаження",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void addBook() {
        BookDialog dialog = new BookDialog(this, null, tableModel.getNextId(), tableModel.getUniqueLanguages());
        Book newBook = dialog.showDialog();
        if (newBook != null) {
            tableModel.addBook(newBook);
            onDataModified();
        }
    }

    private void editSelectedBook() {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) {
            JOptionPane.showMessageDialog(this, "Оберіть книгу в таблиці для редагування.",
                    "Увага", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        Book existing = tableModel.getBookAt(modelRow);

        BookDialog dialog = new BookDialog(this, existing, existing.getId(), tableModel.getUniqueLanguages());
        Book updated = dialog.showDialog();
        if (updated != null) {
            tableModel.updateBook(modelRow, updated);
            onDataModified();
        }
    }

    private void deleteSelectedBook() {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) {
            JOptionPane.showMessageDialog(this, "Оберіть книгу в таблиці для видалення.",
                    "Увага", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        Book target = tableModel.getBookAt(modelRow);

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Видалити книгу «" + target.getTitle() + "»?",
                "Підтвердження видалення",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );

        if (confirm == JOptionPane.YES_OPTION) {
            tableModel.removeBook(modelRow);
            onDataModified();
        }
    }

    private void saveManually() {
        try {
            autoSaveWorker.saveNow(false);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Помилка збереження: " + e.getMessage(),
                    "Помилка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void importFromCsv() {
        JFileChooser chooser = createCsvFileChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        try {
            List<Book> imported = LibraryStorage.importCsv(file);
            if (imported.isEmpty()) {
                JOptionPane.showMessageDialog(this, "У вибраному файлі не знайдено коректних записів.",
                        "Імпорт CSV", JOptionPane.WARNING_MESSAGE);
                return;
            }

            int mode = JOptionPane.showOptionDialog(
                    this,
                    "Знайдено книг: " + imported.size() + ". Як виконати імпорт?",
                    "Імпорт із CSV",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.QUESTION_MESSAGE,
                    null,
                    new String[]{"Замінити поточний список", "Додати до існуючих", "Скасувати"},
                    "Замінити поточний список"
            );

            if (mode == 0) {
                tableModel.setBooks(imported);
                onDataModified();
            } else if (mode == 1) {
                int nextId = tableModel.getNextId();
                List<Book> booksToAdd = new ArrayList<>(imported.size());
                for (Book b : imported) {
                    booksToAdd.add(new Book(
                            nextId++, b.getTitle(), b.getAuthor(),
                            b.getYear(), b.getLanguage(), b.getPublisher(),
                            b.getPages(), b.getRating(), b.getStatus()
                    ));
                }
                tableModel.addBooks(booksToAdd);
                onDataModified();
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Помилка імпорту CSV: " + e.getMessage(),
                    "Помилка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportToCsv() {
        JFileChooser chooser = createCsvFileChooser();
        chooser.setSelectedFile(new File("library.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }

        try {
            LibraryStorage.exportCsv(tableModel.getBooksSnapshot(), file);
            JOptionPane.showMessageDialog(this, "Успішно експортовано у " + file.getName(),
                    "Експорт CSV", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Помилка експорту CSV: " + e.getMessage(),
                    "Помилка", JOptionPane.ERROR_MESSAGE);
        }
    }

    private JFileChooser createCsvFileChooser() {
        JFileChooser chooser = new JFileChooser(new File("."));
        chooser.setFileFilter(new FileNameExtensionFilter("CSV-файли (*.csv)", "csv"));
        return chooser;
    }

    // =========================================================================
    // Фільтрація, Look-and-Feel, допоміжні методи
    // =========================================================================

    private void applyFilters() {
        String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
        String selectedLanguage = (String) languageFilterCombo.getSelectedItem();
        Object selectedStatus = statusFilterCombo.getSelectedItem();

        List<RowFilter<BookTableModel, Integer>> filters = new ArrayList<>();

        if (!query.isEmpty()) {
            filters.add(new RowFilter<>() {
                @Override
                public boolean include(Entry<? extends BookTableModel, ? extends Integer> entry) {
                    String title = String.valueOf(entry.getValue(1)).toLowerCase(Locale.ROOT);
                    String author = String.valueOf(entry.getValue(2)).toLowerCase(Locale.ROOT);
                    String publisher = String.valueOf(entry.getValue(5)).toLowerCase(Locale.ROOT);
                    return title.contains(query) || author.contains(query) || publisher.contains(query);
                }
            });
        }

        if (selectedLanguage != null && !ALL_LANGUAGES.equals(selectedLanguage)) {
            filters.add(new RowFilter<>() {
                @Override
                public boolean include(Entry<? extends BookTableModel, ? extends Integer> entry) {
                    return selectedLanguage.equalsIgnoreCase(String.valueOf(entry.getValue(4)));
                }
            });
        }

        if (selectedStatus instanceof ReadingStatus targetStatus) {
            filters.add(new RowFilter<>() {
                @Override
                public boolean include(Entry<? extends BookTableModel, ? extends Integer> entry) {
                    return targetStatus.equals(entry.getValue(8));
                }
            });
        }

        sorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
        updateCountStatus();
    }

    private void resetFilters() {
        updatingFilters = true;
        searchField.setText("");
        languageFilterCombo.setSelectedItem(ALL_LANGUAGES);
        statusFilterCombo.setSelectedItem(ALL_STATUSES);
        updatingFilters = false;
        applyFilters();
    }

    private void refreshLanguageFilter() {
        updatingFilters = true;
        String previouslySelected = (String) languageFilterCombo.getSelectedItem();
        languageFilterCombo.removeAllItems();
        languageFilterCombo.addItem(ALL_LANGUAGES);

        for (String lang : tableModel.getUniqueLanguages()) {
            languageFilterCombo.addItem(lang);
        }

        if (previouslySelected != null) {
            languageFilterCombo.setSelectedItem(previouslySelected);
        }
        if (languageFilterCombo.getSelectedIndex() == -1) {
            languageFilterCombo.setSelectedItem(ALL_LANGUAGES);
        }
        updatingFilters = false;
    }

    private void onDataModified() {
        autoSaveWorker.markDirty();
        saveStatusLabel.setText("Є незбережені зміни (автозбереження кожні " + AUTO_SAVE_INTERVAL_SECONDS + " с)");
        refreshLanguageFilter();
        applyFilters();
    }

    private void updateCountStatus() {
        int total = tableModel.getRowCount();
        int visible = table.getRowCount();
        countStatusLabel.setText("Усього книг: " + total + " | Показано: " + visible);
    }

    private void switchLookAndFeel(String className) {
        try {
            UIManager.setLookAndFeel(className);
            SwingUtilities.updateComponentTreeUI(this);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Не вдалося змінити тему оформлення: " + e.getMessage(),
                    "Помилка Look-and-Feel", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showAboutDialog() {
        String info = """
                <html>
                <h3>Домашня бібліотека</h3>
                <p>Курсова робота з дисципліни «Об'єктно-орієнтоване програмування».</p>
                <p>Можливості: каталог книг, пошук і фільтрація, сортування,<br>
                серіалізація (.dat), імпорт/експорт CSV, автозбереження та зміна тем Swing.</p>
                </html>
                """;
        JOptionPane.showMessageDialog(this, info, "Про програму", JOptionPane.INFORMATION_MESSAGE);
    }

    private void exitApplication() {
        autoSaveWorker.shutdown();
        dispose();
        System.exit(0);
    }
}