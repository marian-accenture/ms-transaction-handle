package com.bank.ingestion.adapter.inbound.kafka;

import com.bank.ingestion.adapter.inbound.kafka.dto.FileReadyEvent;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Component
@Profile("demo")
public class DemoRunner implements CommandLineRunner {

    private final FileReadyKafkaMockHandler handler;

    public DemoRunner(FileReadyKafkaMockHandler handler) {
        this.handler = handler;
    }

    @Override
    public void run(String... args) {
        System.out.println("Starting ingestion demo (profile=demo). Creating sample TXT file...");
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

            FileReadyEvent event = new FileReadyEvent(
                   UUID.randomUUID(),
                   tempFile.toAbsolutePath().toString(),
                   tempFile.getFileName().toString(),
                   "txt",
                   checksum,
                   Files.size(tempFile),
                   "001",
                   "demo-user",
                   Instant.now()
            );

            System.out.println("Triggering FileReadyKafkaMockHandler with file: " + tempFile);
            handler.handle(event);
            System.out.println("Demo run completed. Check logs for mock Kafka publish and ingestion output.");

        } catch (IOException | NoSuchAlgorithmException e) {
            System.err.println("Failed to create demo sample file: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            System.err.println("Demo execution error: " + e.getMessage());
            e.printStackTrace();
        }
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
