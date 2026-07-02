package com.bank.ingestion.application.service;

import java.nio.file.Path;

public interface FileValidationApplicationService {

    ValidationResult validateAndHandle(Path filePath, String checksum, int expectedLineLength, Path errorDirectory);

    record ValidationError(int lineNumber, String code, String message) {}

    record ValidationResult(boolean valid, int detailRows, java.util.List<ValidationError> errors) {}
}
