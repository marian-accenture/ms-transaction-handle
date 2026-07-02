package com.bank.ingestion.domain.service;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FileValidationServiceTest {

    private final FileValidationService service = new FileValidationService();

    @Test
    void validateReturnsFileReadErrorWhenPathDoesNotExist() {
        FileValidationService.ValidationReport report =
                service.validate(Path.of("missing-file.txt"), "abc", 300);

        assertThat(report.valid()).isFalse();
        assertThat(report.detailRows()).isZero();
        assertThat(report.issues())
                .singleElement()
                .satisfies(issue -> {
                    assertThat(issue.lineNumber()).isZero();
                    assertThat(issue.code()).isEqualTo("FILE_READ_ERROR");
                });
    }

    @Test
    void validateReturnsEmptyFileErrorWhenFileHasNoLines() throws Exception {
        Path file = Files.createTempFile("empty-validation", ".txt");

        FileValidationService.ValidationReport report = service.validate(file, "abc", 300);

        assertThat(report.valid()).isFalse();
        assertThat(report.issues())
                .singleElement()
                .satisfies(issue -> assertThat(issue.code()).isEqualTo("EMPTY_FILE"));
    }

    @Test
    void validateReturnsChecksumMissingWhenChecksumIsBlank() throws Exception {
        Path file = Files.createTempFile("missing-checksum", ".txt");
        Files.write(file, List.of(record('H'), validDetailRecord(), record('T')), StandardCharsets.UTF_8);

        FileValidationService.ValidationReport report = service.validate(file, "   ", 300);

        assertThat(report.valid()).isFalse();
        assertThat(report.issues())
                .extracting(FileValidationService.ValidationIssue::code)
                .contains("CHECKSUM_MISSING");
    }

    @Test
    void validateReturnsStructureAndSemanticErrorsForInvalidDetailLine() throws Exception {
        Path file = Files.createTempFile("invalid-detail", ".txt");
        Files.write(file, List.of(record('X'), "X", record('X')), StandardCharsets.UTF_8);

        FileValidationService.ValidationReport report = service.validate(file, "bad-checksum", 300);

        assertThat(report.valid()).isFalse();
        assertThat(report.detailRows()).isEqualTo(1);
        assertThat(report.issues())
                .extracting(FileValidationService.ValidationIssue::code)
                .contains("CHECKSUM_MISMATCH", "INVALID_HEADER", "INVALID_TRAILER", "INVALID_DETAIL_RECORD", "INVALID_LINE_LENGTH");
    }

    @Test
    void validateReturnsValidForFullyValidFile() throws Exception {
        Path file = Files.createTempFile("valid-file", ".txt");
        Files.write(file, List.of(record('H'), validDetailRecord(), record('T')), StandardCharsets.UTF_8);
        String checksum = sha256(file);

        FileValidationService.ValidationReport report = service.validate(file, checksum, 300);

        assertThat(report.valid()).isTrue();
        assertThat(report.detailRows()).isEqualTo(1);
        assertThat(report.issues()).isEmpty();
    }

    @Test
    void moveToErrorDirectoryMovesSourceFile() throws Exception {
        Path source = Files.createTempFile("move-source", ".txt");
        Files.writeString(source, "sample");
        Path errorDirectory = Files.createTempDirectory("move-errors");

        Path moved = service.moveToErrorDirectory(source, errorDirectory);

        assertThat(Files.exists(source)).isFalse();
        assertThat(moved).isEqualTo(errorDirectory.resolve(source.getFileName()));
        assertThat(Files.exists(moved)).isTrue();
    }

    private static String record(char type) {
        return type + " ".repeat(299);
    }

    private static String validDetailRecord() {
        char[] line = new char[300];
        java.util.Arrays.fill(line, ' ');

        put(line, 1, "D");
        put(line, 2, "EXTREF-0001");
        put(line, 32, "20240101120000");
        put(line, 46, "DEBIT");
        put(line, 54, "PENDING");
        put(line, 63, "10000");
        put(line, 78, "ARS");
        put(line, 81, "1234567890123456789012");
        put(line, 103, "20123456789");
        put(line, 154, "2234567890123456789012");
        put(line, 176, "20987654321");
        put(line, 277, "Y");

        return new String(line);
    }

    private static void put(char[] line, int fromInclusive1Based, String value) {
        int idx = fromInclusive1Based - 1;
        for (int i = 0; i < value.length() && idx + i < line.length; i++) {
            line[idx + i] = value.charAt(i);
        }
    }

    private static String sha256(Path path) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path));
        return HexFormat.of().formatHex(digest);
    }
}
