package com.bank.ingestion.adapter.file.parser;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.ParsedRow;
import com.bank.ingestion.domain.port.outbound.FileParsingException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Component
public class JsonParser implements FileParserStrategy {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public List<ParsedRow> parse(Path filePath, UUID fileId) throws FileParsingException {
        try {
            return objectMapper.readValue(filePath.toFile(), new TypeReference<>() {});
        } catch (IOException ex) {
            throw new FileParsingException("Unable to parse JSON file: " + filePath.getFileName(), ex);
        }
    }

    @Override
    public FileFormat supportedFormat() {
        return FileFormat.JSON;
    }
}
