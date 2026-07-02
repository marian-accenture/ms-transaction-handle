package com.bank.ingestion.application.service;

import com.bank.ingestion.domain.service.FileValidationService;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class FileValidationApplicationServiceImpl implements FileValidationApplicationService {

    private final FileValidationService fileValidationService;

    public FileValidationApplicationServiceImpl() {
        this.fileValidationService = new FileValidationService();
    }

    @Override
    public ValidationResult validateAndHandle(Path filePath, String checksum, int expectedLineLength, Path errorDirectory) {
        FileValidationService.ValidationReport report =
                fileValidationService.validate(filePath, checksum, expectedLineLength);

        if (!report.valid()) {
            writeLineErrorsFile(filePath, errorDirectory, report.issues());
        }

        List<ValidationError> errors = report.issues().stream()
                .map(i -> new ValidationError(i.lineNumber(), i.code(), i.message()))
                .toList();

        return new ValidationResult(report.valid(), report.detailRows(), errors);
    }

    private void writeLineErrorsFile(Path sourceFilePath, Path errorDirectory,
                                     List<FileValidationService.ValidationIssue> issues) {
        try {
            Files.createDirectories(errorDirectory);

            List<String> sourceLines = Files.readAllLines(sourceFilePath, StandardCharsets.UTF_8);
            Map<Integer, List<FileValidationService.ValidationIssue>> issuesByLine = issues.stream()
                    .filter(issue -> issue.lineNumber() > 0)
                    .collect(Collectors.groupingBy(
                            FileValidationService.ValidationIssue::lineNumber,
                            LinkedHashMap::new,
                            Collectors.toList()
                    ));

            List<String> outputLines = issuesByLine.entrySet().stream()
                    .sorted(Comparator.comparingInt(Map.Entry::getKey))
                    .map(entry -> toErrorLine(entry.getKey(), entry.getValue(), sourceLines))
                    .toList();

            if (outputLines.isEmpty()) {
                outputLines = issues.stream()
                        .map(issue -> issue.lineNumber() + "|" + issue.code() + "|" + issue.message() + "|")
                        .toList();
            }

            String originalName = sourceFilePath.getFileName().toString();
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
            String errorFileName = originalName + ".errors." + timestamp + ".txt";
            Path errorFilePath = errorDirectory.resolve(errorFileName);

            List<String> withHeader = new java.util.ArrayList<>();
            withHeader.add("line_number|error_codes|error_messages|line_content");
            withHeader.addAll(outputLines);

            Files.write(errorFilePath, withHeader, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed writing error lines file", e);
        }
    }

    private String toErrorLine(int lineNumber, List<FileValidationService.ValidationIssue> lineIssues,
                               List<String> sourceLines) {
        String codes = lineIssues.stream()
                .map(FileValidationService.ValidationIssue::code)
                .distinct()
                .collect(Collectors.joining(","));
        String messages = lineIssues.stream()
                .map(FileValidationService.ValidationIssue::message)
                .distinct()
                .collect(Collectors.joining(" || "));

        String rawLine = lineNumber <= sourceLines.size() ? sourceLines.get(lineNumber - 1) : "";
        String sanitizedLine = rawLine.replace("|", " ");
        return lineNumber + "|" + codes + "|" + messages + "|" + sanitizedLine;
    }
}
