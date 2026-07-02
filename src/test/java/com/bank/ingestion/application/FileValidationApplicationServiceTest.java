package com.bank.ingestion.application;

import com.bank.ingestion.application.service.FileValidationApplicationService;
import com.bank.ingestion.application.service.FileValidationApplicationServiceImpl;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class FileValidationApplicationServiceTest {

    @Test
    void validateAndHandleReturnsInvalidForChecksumMismatch() throws Exception {
        Path file = Files.createTempFile("validation", ".txt");
        Files.writeString(file,
                "H" + " ".repeat(299) + "\n" +
                "D" + " ".repeat(299) + "\n" +
                "T" + " ".repeat(299) + "\n");

        Path errorDir = Files.createTempDirectory("error-dir");
        FileValidationApplicationService service = new FileValidationApplicationServiceImpl();

        FileValidationApplicationService.ValidationResult result =
                service.validateAndHandle(file, "bad-checksum", 300, errorDir);

        assertThat(result.valid()).isFalse();
        assertThat(result.errors()).isNotEmpty();

        try (Stream<Path> files = Files.list(errorDir)) {
            List<Path> generatedFiles = files.toList();
            assertThat(generatedFiles).hasSize(1);
            String content = Files.readString(generatedFiles.get(0));
            assertThat(content).contains("line_number|error_codes|error_messages|line_content");
            assertThat(content).contains("2|INVALID_EXTERNAL_REF");
            assertThat(content).contains("|D");
        }
    }

    @Test
    void validateAndHandleDoesNotCreateErrorFileWhenInputIsValid() throws Exception {
        Path file = Files.createTempFile("validation-valid", ".txt");
        Files.write(file, List.of(
                record('H'),
                validDetailRecord(),
                record('T')
        ), StandardCharsets.UTF_8);

        String checksum = sha256(file);
        Path errorDir = Files.createTempDirectory("error-dir-valid");
        FileValidationApplicationService service = new FileValidationApplicationServiceImpl();

        FileValidationApplicationService.ValidationResult result =
                service.validateAndHandle(file, checksum, 300, errorDir);

        assertThat(result.valid()).isTrue();
        assertThat(result.errors()).isEmpty();
        try (Stream<Path> files = Files.list(errorDir)) {
            assertThat(files.toList()).isEmpty();
        }
    }

    @Test
    void validateAndHandleGroupsMultipleErrorsInSameLineIntoSingleErrorOutputLine() throws Exception {
        Path file = Files.createTempFile("validation-grouped", ".txt");
        Files.write(file, List.of(
                record('H'),
                "X", // invalid detail record and invalid length for line 2
                record('T')
        ), StandardCharsets.UTF_8);

        Path errorDir = Files.createTempDirectory("error-dir-grouped");
        FileValidationApplicationService service = new FileValidationApplicationServiceImpl();

        service.validateAndHandle(file, "bad-checksum", 300, errorDir);

        try (Stream<Path> files = Files.list(errorDir)) {
            List<Path> generatedFiles = files.toList();
            assertThat(generatedFiles).hasSize(1);
            String content = Files.readString(generatedFiles.get(0));
            assertThat(content).contains("2|INVALID_DETAIL_RECORD,INVALID_LINE_LENGTH|");
        }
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
        byte[] bytes = Files.readAllBytes(path);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        return HexFormat.of().formatHex(digest);
    }
}
