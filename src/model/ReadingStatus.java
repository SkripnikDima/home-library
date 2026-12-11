package model;

public enum ReadingStatus {
    PLANNED("У планах"),
    READING("Читаю"),
    COMPLETED("Прочитано");

    private final String displayName;

    ReadingStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Перетворює рядок із CSV-файлу у відповідний статус.
     * Якщо значення невідоме або порожнє — повертає PLANNED.
     */
    public static ReadingStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return PLANNED;
        }
        String normalized = value.trim();
        for (ReadingStatus status : values()) {
            if (status.name().equalsIgnoreCase(normalized)
                    || status.displayName.equalsIgnoreCase(normalized)) {
                return status;
            }
        }
        return PLANNED;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
