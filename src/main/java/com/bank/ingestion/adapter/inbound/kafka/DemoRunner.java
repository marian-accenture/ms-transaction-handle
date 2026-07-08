package com.bank.ingestion.adapter.inbound.kafka;

import com.bank.ingestion.adapter.inbound.kafka.dto.FileReadyEvent;
import com.bank.ingestion.domain.model.FileProcessingOutcome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Component
@Profile("demo")
public class DemoRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoRunner.class);

    private final FileReadyKafkaMockHandler handler;

    public DemoRunner(FileReadyKafkaMockHandler handler) {
        this.handler = handler;
    }

    @Override
    public void run(String... args) {
        Instant startedAt = Instant.now();
        logBanner("DEMO FLOW START");
        log.info("Step 1/4 - Build sample fixed-width TXT file");
        try {
            Path tempFile = Files.createTempFile("demo-sample-", ".txt");

            // Build a fixed-width TXT with header, one data line (starting with 'D') and trailer.
            String header = padRight("H", 300) + System.lineSeparator();

            String recType = "D"; // position 1
            String externalRef = padRight("EXTREF12345", 30); // 2-31
            String transactionAt = padRight("20260703121400", 14); // 32-45 (YYYYMMDDhhmmss)
            String type = padRight("PAYMENT", 8); // 46-53
            String status = padRight("COMPLETED", 9); // 54-62
            String amountCents = padLeftZeros("100", 15); // 63-77 (100 cents = 1.00)
            String currency = padRight("USD", 3); // 78-80
            String benefactorCbu = padRight("0000000000000000000001", 22); // 81-102
            String benefactorCuit = padRight("20304050607", 11); // 103-113
            String benefactorName = padRight("Demo Benefactor", 40); // 114-153
            String beneficiaryCbu = padRight("0000000000000000000002", 22); // 154-175
            String beneficiaryCuit = padRight("30304050608", 11); // 176-186
            String beneficiaryName = padRight("Demo Beneficiary", 40); // 187-226
            String description = padRight("Demo payment", 50); // 227-276
            String flagged = padRight("N", 1); // 277

                String dataLine = padRight(
                    recType + externalRef + transactionAt + type + status + amountCents + currency
                        + benefactorCbu + benefactorCuit + benefactorName + beneficiaryCbu
                        + beneficiaryCuit + beneficiaryName + description + flagged,
                    300
                ) + System.lineSeparator();

                String trailer = padRight("T", 300) + System.lineSeparator();

            String fileContent = header + dataLine + trailer;
            Files.writeString(tempFile, fileContent, StandardCharsets.UTF_8);
            String checksum = sha256(tempFile);
                 String shortChecksum = shorten(checksum, 12);

            log.info("  File path      : {}", tempFile.toAbsolutePath());
            log.info("  File size      : {} bytes", Files.size(tempFile));
                 log.info("  File checksum  : {}", shortChecksum);
                 log.debug("  File checksum (full): {}", checksum);

                 UUID eventId = UUID.randomUUID();

            FileReadyEvent event = new FileReadyEvent(
                     eventId,
                   tempFile.toAbsolutePath().toString(),
                   tempFile.getFileName().toString(),
                   "txt",
                   checksum,
                   Files.size(tempFile),
                   "001",
                   "demo-user",
                   Instant.now()
            );

            log.info("Step 2/4 - Trigger mock inbound event");
            FileProcessingOutcome outcome = handler.handle(event);

            log.info("Step 3/4 - Persisted outcome (quick view)");
            log.info("  Status         : {}", outcome.getStatus());
            log.info("  Rows           : total={} success={} failed={} flagged={}",
                    safeInt(outcome.getTotalRows()),
                    safeInt(outcome.getSuccessRows()),
                    safeInt(outcome.getFailedRows()),
                    safeInt(outcome.getFlaggedCount()));
            log.info("  File id        : {}", shorten(String.valueOf(outcome.getFileId()), 8));
            log.info("  Processed at   : {}", outcome.getProcessedAt());
            if (outcome.getErrorMessage() != null && !outcome.getErrorMessage().isBlank()) {
                log.warn("  Error message  : {}", outcome.getErrorMessage());
            }

            long elapsedMs = Duration.between(startedAt, Instant.now()).toMillis();
            log.info("Step 4/4 - Demo finished in {} ms", elapsedMs);
            logSummaryCard(eventId, outcome, elapsedMs);
            logBanner("DEMO FLOW END");

        } catch (IOException | NoSuchAlgorithmException e) {
            log.error("Demo failed while preparing sample file", e);
        } catch (Exception e) {
            log.error("Demo execution error", e);
        }
    }

    private static int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private static String shorten(String value, int visibleChars) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        if (value.length() <= visibleChars) {
            return value;
        }
        return value.substring(0, visibleChars) + "...";
    }

    private void logSummaryCard(UUID eventId, FileProcessingOutcome outcome, long elapsedMs) {
        String border = "+----------------------------------------------------------+";
        log.info(border);
        log.info("| DEMO SUMMARY                                             |");
        log.info(border);
        log.info("| Result         : {}", padCardValue(String.valueOf(outcome.getStatus())));
        log.info("| Event Id       : {}", padCardValue(shorten(String.valueOf(eventId), 8)));
        log.info("| File Id        : {}", padCardValue(shorten(String.valueOf(outcome.getFileId()), 8)));
        log.info("| Rows           : total={} success={} failed={} flagged={}",
                safeInt(outcome.getTotalRows()),
                safeInt(outcome.getSuccessRows()),
                safeInt(outcome.getFailedRows()),
                safeInt(outcome.getFlaggedCount()));
        log.info("| Audit (Mongo)  : {}", padCardValue("SIMULATED WRITE"));
        log.info("| Event publish  : {}", padCardValue("MOCK PUBLISHED"));
        log.info("| Elapsed        : {}", padCardValue(elapsedMs + " ms"));
        log.info(border);
    }

    private static String padCardValue(String value) {
        return String.format("%-36s|", value == null ? "-" : value);
    }

    private static void logBanner(String title) {
        String border = "============================================================";
        log.info(border);
        log.info("{}", title);
        log.info(border);
    }

    private static String padRight(String s, int n) {
        if (s == null) {
            s = "";
        }
        if (s.length() >= n) return s.substring(0, n);
        return String.format("%-" + n + "s", s);
    }

    private static String padLeftZeros(String s, int n) {
        if (s == null) s = "";
        if (s.length() >= n) return s.substring(0, n);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n - s.length(); i++) sb.append('0');
        sb.append(s);
        return sb.toString();
    }

    private static String sha256(Path filePath) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(Files.readAllBytes(filePath));
        return HexFormat.of().formatHex(hash);
    }
}
