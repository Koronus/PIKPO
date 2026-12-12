package com.example.Backend.Directum.user.importer;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Порт (Adapter) чтения оргструктуры. Реализация на Apache POI скрыта от доменного сервиса.
 */
public interface EmployeeImportParser {

    List<EmployeeImportRow> parse(InputStream inputStream) throws IOException;
}
