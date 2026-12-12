package com.example.Backend.Directum.user.importer;

import java.util.List;

public record ImportError(int rowNumber, String message) {
}
