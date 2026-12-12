package com.example.Backend.Directum.user.importer;

/**
 * Импорт прерывается и транзакция откатывается, если обнаружены ошибки (FR-05).
 */
public class ImportValidationException extends RuntimeException {

    private final ImportReport report;

    public ImportValidationException(ImportReport report) {
        super("Импорт содержит ошибки: " + report.errors().size());
        this.report = report;
    }

    public ImportReport getReport() {
        return report;
    }
}
