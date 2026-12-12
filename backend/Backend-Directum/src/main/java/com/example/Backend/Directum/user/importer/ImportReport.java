package com.example.Backend.Directum.user.importer;

import java.util.List;

public record ImportReport(
        String status,
        int added,
        int updated,
        int departmentsCreated,
        int departmentsUpdated,
        List<ImportError> errors
) {
    public static ImportReport failed(List<ImportError> errors) {
        return new ImportReport("FAILED", 0, 0, 0, 0, errors);
    }
}
