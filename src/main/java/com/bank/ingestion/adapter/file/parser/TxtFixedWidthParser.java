package com.bank.ingestion.adapter.file.parser;

import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.ParsedRow;
import com.bank.ingestion.domain.port.outbound.FileParsingException;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class TxtFixedWidthParser implements FileParserStrategy {

    @Override
    public List<ParsedRow> parse(Path filePath, UUID fileId) throws FileParsingException {
        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            List<ParsedRow> rows = new ArrayList<>();

            // First line is the header. Last line is trailer and is ignored by parser.
            reader.readLine();
            String current = reader.readLine();
            if (current == null) {
                return rows;
            }

            String next;
            while ((next = reader.readLine()) != null) {
                String line = current;
                if (line.isEmpty() || line.charAt(0) != 'D') {
                    current = next;
                    continue;
                }

                ParsedRow row = new ParsedRow();
                row.setRecType(value(line, 1, 1));
                row.setExternalRef(value(line, 2, 31));
                row.setTransactionAt(value(line, 32, 45));
                row.setType(value(line, 46, 53));
                row.setStatus(value(line, 54, 62));
                row.setAmountCents(value(line, 63, 77));
                row.setCurrency(value(line, 78, 80));
                row.setBenefactorCbu(value(line, 81, 102));
                row.setBenefactorCuit(value(line, 103, 113));
                row.setBenefactorName(value(line, 114, 153));
                row.setBeneficiaryCbu(value(line, 154, 175));
                row.setBeneficiaryCuit(value(line, 176, 186));
                row.setBeneficiaryName(value(line, 187, 226));
                row.setDescription(value(line, 227, 276));
                row.setFlagged(value(line, 277, 277));
                rows.add(row);
                current = next;
            }

            return rows;
        } catch (IOException ex) {
            throw new FileParsingException("Unable to parse TXT file: " + filePath.getFileName(), ex);
        }
    }

    @Override
    public FileFormat supportedFormat() {
        return FileFormat.TXT;
    }

    private String value(String line, int fromInclusive, int toInclusive) {
        int from = Math.max(0, fromInclusive - 1);
        int to = Math.min(line.length(), toInclusive);
        if (from >= line.length() || from >= to) {
            return "";
        }
        return line.substring(from, to).trim();
    }
}
