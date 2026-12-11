package storage;

import model.Book;

import java.io.File;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class AutoSaveWorker {
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final File targetFile;
    private final Supplier<List<Book>> snapshotSupplier;
    private final Consumer<String> statusCallback;
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private final ScheduledExecutorService scheduler;

    public AutoSaveWorker(
            File targetFile,
            Supplier<List<Book>> snapshotSupplier,
            Consumer<String> statusCallback,
            int intervalSeconds
    ) {
        this.targetFile = targetFile;
        this.snapshotSupplier = snapshotSupplier;
        this.statusCallback = statusCallback;

        // Потік-демон не заважає коректному завершенню JVM
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "LibraryAutoSaveThread");
            thread.setDaemon(true);
            return thread;
        });

        this.scheduler.scheduleAtFixedRate(
                this::autoSaveIfDirty,
                intervalSeconds,
                intervalSeconds,
                TimeUnit.SECONDS
        );
    }

    public void markDirty() {
        dirty.set(true);
    }

    public synchronized void saveNow(boolean isAuto) throws IOException {
        dirty.set(false);
        List<Book> snapshot = snapshotSupplier.get();
        try {
            LibraryStorage.saveBinary(snapshot, targetFile);
        } catch (IOException e) {
            dirty.set(true);
            throw e;
        }

        String time = LocalTime.now().format(TIME_FORMATTER);
        String prefix = isAuto ? "Автозбереження" : "Збережено";
        statusCallback.accept(prefix + ": " + time);
    }

    private void autoSaveIfDirty() {
        if (!dirty.get()) {
            return;
        }
        try {
            saveNow(true);
        } catch (IOException e) {
            statusCallback.accept("Помилка автозбереження: " + e.getMessage());
        }
    }

    public void shutdown() {
        scheduler.shutdown();
        if (dirty.get()) {
            try {
                saveNow(false);
            } catch (IOException e) {
                System.err.println("Не вдалося зберегти бібліотеку під час виходу: " + e.getMessage());
            }
        }
    }
}
