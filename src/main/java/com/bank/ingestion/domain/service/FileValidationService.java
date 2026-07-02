package com.bank.ingestion.domain.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

public class FileValidationService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "DEBIT", "CREDIT", "TRANSFER", "PAYMENT", "REFUND", "FEE"
    );
    private static final Set<String> ALLOWED_STATUSES = Set.of(
            "PENDING", "COMPLETED", "FAILED", "REVERSED"
    );

    public ValidationReport validate(Path filePath, String expectedChecksum, int expectedLineLength) {
        List<ValidationIssue> issues = new ArrayList<>();
        List<String> lines;

        try {
            lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
        } catch (IOException e) {
            issues.add(new ValidationIssue(0, "FILE_READ_ERROR", "Unable to read file: " + e.getMessage()));
            return new ValidationReport(false, 0, issues);
        }

        if (lines.isEmpty()) {
            issues.add(new ValidationIssue(0, "EMPTY_FILE", "Input file is empty"));
            return new ValidationReport(false, 0, issues);
        }

        validateChecksum(filePath, expectedChecksum, issues);
        validateStructure(lines, issues);
        validateLineLength(lines, expectedLineLength, issues);
        validateSemanticFields(lines, issues);

        int detailRows = Math.max(0, lines.size() - 2);
        return new ValidationReport(issues.isEmpty(), detailRows, issues);
    }

    public Path moveToErrorDirectory(Path filePath, Path errorDirectory) {
        try {
            Files.createDirectories(errorDirectory);
            Path destination = errorDirectory.resolve(filePath.getFileName());
            return Files.move(filePath, destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed moving file to error directory", ex);
        }
    }

    private void validateChecksum(Path filePath, String expectedChecksum, List<ValidationIssue> issues) {
        if (expectedChecksum == null || expectedChecksum.isBlank()) {
            issues.add(new ValidationIssue(0, "CHECKSUM_MISSING", "Checksum from event is missing"));
            return;
        }

        String normalizedExpected = expectedChecksum.trim().toLowerCase();
        String calculated;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(Files.readAllBytes(filePath));
            calculated = HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException | IOException e) {
            issues.add(new ValidationIssue(0, "CHECKSUM_ERROR", "Unable to compute checksum: " + e.getMessage()));
            return;
        }

        if (!calculated.equals(normalizedExpected)) {
            issues.add(new ValidationIssue(0, "CHECKSUM_MISMATCH", "Expected " + normalizedExpected + " but got " + calculated));
        }
    }

    private void validateStructure(List<String> lines, List<ValidationIssue> issues) {
        if (lines.get(0).isEmpty() || lines.get(0).charAt(0) != 'H') {
            issues.add(new ValidationIssue(1, "INVALID_HEADER", "First line must start with H"));
        }

        int lastLineNumber = lines.size();
        String trailer = lines.get(lastLineNumber - 1);
        if (trailer.isEmpty() || trailer.charAt(0) != 'T') {
            issues.add(new ValidationIssue(lastLineNumber, "INVALID_TRAILER", "Last line must start with T"));
        }

        for (int i = 1; i < lines.size() - 1; i++) {
            String line = lines.get(i);
            if (line.isEmpty() || line.charAt(0) != 'D') {
                issues.add(new ValidationIssue(i + 1, "INVALID_DETAIL_RECORD", "Detail lines must start with D"));
            }
        }
    }

    private void validateLineLength(List<String> lines, int expectedLineLength, List<ValidationIssue> issues) {
        for (int i = 0; i < lines.size(); i++) {
            int length = lines.get(i).length();
            if (length != expectedLineLength) {
                issues.add(new ValidationIssue(i + 1, "INVALID_LINE_LENGTH",
                        "Line length " + length + " differs from expected " + expectedLineLength));
            }
        }
    }

    private void validateSemanticFields(List<String> lines, List<ValidationIssue> issues) {
        for (int i = 1; i < lines.size() - 1; i++) {
            String line = lines.get(i);
            if (line.isEmpty() || line.charAt(0) != 'D') {
                continue;
            }

            String externalRef = field(line, 2, 31).trim();
            String transactionAt = field(line, 32, 45).trim();
            String type = field(line, 46, 53).trim();
            String status = field(line, 54, 62).trim();
            String amount = field(line, 63, 77).trim();
            String currency = field(line, 78, 80).trim();
            String benefactorCbu = field(line, 81, 102).trim();
            String benefactorCuit = field(line, 103, 113).trim();
            String beneficiaryCbu = field(line, 154, 175).trim();
            String beneficiaryCuit = field(line, 176, 186).trim();
            String flagged = field(line, 277, 277).trim();

            int lineNumber = i + 1;

            if (externalRef.isBlank()) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_EXTERNAL_REF", "external_ref is required"));
            }
            if (!transactionAt.matches("\\d{14}")) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_TRANSACTION_AT", "transaction_at must be YYYYMMDDHHMMSS"));
            }
            if (!ALLOWED_TYPES.contains(type)) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_TYPE", "type is not allowed: " + type));
            }
            if (!ALLOWED_STATUSES.contains(status)) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_STATUS", "status is not allowed: " + status));
            }
            if (!amount.matches("\\d{1,15}")) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_AMOUNT", "amount_cents must be numeric"));
            }
            if (!currency.matches("[A-Z]{3}")) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_CURRENCY", "currency must be ISO-4217"));
            }
            if (!benefactorCbu.matches("\\d{22}")) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_BENEFACTOR_CBU", "benefactor_cbu must be 22 digits"));
            }
            if (!benefactorCuit.matches("\\d{11}")) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_BENEFACTOR_CUIT", "benefactor_cuit must be 11 digits"));
            }
            if (!beneficiaryCbu.matches("\\d{22}")) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_BENEFICIARY_CBU", "beneficiary_cbu must be 22 digits"));
            }
            if (!beneficiaryCuit.matches("\\d{11}")) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_BENEFICIARY_CUIT", "beneficiary_cuit must be 11 digits"));
            }
            if (!benefactorCbu.isBlank() && benefactorCbu.equals(beneficiaryCbu)) {
                issues.add(new ValidationIssue(lineNumber, "SELF_TRANSFER", "benefactor_cbu and beneficiary_cbu cannot be equal"));
            }
            if (!("Y".equals(flagged) || "N".equals(flagged))) {
                issues.add(new ValidationIssue(lineNumber, "INVALID_FLAGGED", "flagged must be Y or N"));
            }
        }
    }

    private String field(String line, int fromInclusive, int toInclusive) {
        int from = Math.max(0, fromInclusive - 1);
        int to = Math.min(line.length(), toInclusive);
        if (from >= line.length() || from >= to) {
            return "";
        }
        return line.substring(from, to);
    }

    public record ValidationIssue(int lineNumber, String code, String message) {}

    public record ValidationReport(boolean valid, int detailRows, List<ValidationIssue> issues) {}
}
