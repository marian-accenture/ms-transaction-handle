package com.bank.ingestion.adapter.inbound.rest;

import com.bank.ingestion.adapter.inbound.kafka.FileReadyKafkaMockHandler;
import com.bank.ingestion.adapter.inbound.kafka.dto.FileReadyEvent;
import com.bank.ingestion.adapter.inbound.rest.dto.DemoFileReadyRequest;
import com.bank.ingestion.adapter.inbound.rest.dto.DemoFileReadyResponse;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestController
@Profile("demo")
@RequestMapping("/demo/listener")
public class DemoListenerSimulationController {

    private static final Logger log = LoggerFactory.getLogger(DemoListenerSimulationController.class);

    private final FileReadyKafkaMockHandler fileReadyKafkaMockHandler;

    public DemoListenerSimulationController(FileReadyKafkaMockHandler fileReadyKafkaMockHandler) {
        this.fileReadyKafkaMockHandler = fileReadyKafkaMockHandler;
    }

    @PostMapping("/file-ready")
    public ResponseEntity<DemoFileReadyResponse> simulateFileReady(@RequestBody DemoFileReadyRequest request) {
        validateRequest(request);

        Path path = Path.of(request.filePath());
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            throw new ResponseStatusException(BAD_REQUEST, "filePath does not exist or is not a file: " + request.filePath());
        }

        String format = resolveFormat(request.fileName(), request.filePath());
        UUID eventId = UUID.randomUUID();

        try {
            FileReadyEvent event = new FileReadyEvent(
                    eventId,
                    path.toAbsolutePath().toString(),
                    request.fileName(),
                    format,
                    request.checksum(),
                    Files.size(path),
                    defaultIfBlank(request.branchCode(), "001"),
                    defaultIfBlank(request.uploadedBy(), "demo-user"),
                    Instant.now()
            );

            log.info("[DEMO-LISTENER] Triggering simulated FileReadyEvent for file={} path={}",
                    request.fileName(), path.toAbsolutePath());

            FileProcessingOutcome outcome = fileReadyKafkaMockHandler.handle(event);
            DemoFileReadyResponse response = new DemoFileReadyResponse(
                    eventId,
                    outcome.getFileId(),
                    request.fileName(),
                    path.toAbsolutePath().toString(),
                    format,
                    request.checksum(),
                    outcome.getStatus(),
                    outcome.getTotalRows(),
                    outcome.getSuccessRows(),
                    outcome.getFailedRows(),
                    outcome.getFlaggedCount(),
                    outcome.getProcessedAt(),
                    outcome.getErrorMessage()
            );

            return ResponseEntity.ok(response);
        } catch (IOException ex) {
            throw new ResponseStatusException(BAD_REQUEST, "Unable to read file metadata from path: " + request.filePath(), ex);
        }
    }

    private static void validateRequest(DemoFileReadyRequest request) {
        if (request == null) {
            throw new ResponseStatusException(BAD_REQUEST, "request body is required");
        }
        if (isBlank(request.fileName())) {
            throw new ResponseStatusException(BAD_REQUEST, "fileName is required");
        }
        if (isBlank(request.filePath())) {
            throw new ResponseStatusException(BAD_REQUEST, "filePath is required");
        }
        if (isBlank(request.checksum())) {
            throw new ResponseStatusException(BAD_REQUEST, "checksum is required");
        }
    }

    private static String resolveFormat(String fileName, String filePath) {
        String candidate = isBlank(fileName) ? filePath : fileName;
        int dot = candidate.lastIndexOf('.');
        if (dot < 0 || dot == candidate.length() - 1) {
            throw new ResponseStatusException(BAD_REQUEST, "Unable to infer file format from fileName/filePath");
        }
        return candidate.substring(dot + 1).toUpperCase(Locale.ROOT);
    }

    private static String defaultIfBlank(String value, String defaultValue) {
        return isBlank(value) ? defaultValue : value;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
