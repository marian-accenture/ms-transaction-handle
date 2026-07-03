package com.bank.ingestion.domain.port.outbound;

import com.bank.ingestion.domain.model.ParsedRow;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public interface FileParserResolver {

    void ensureSupported(Path filePath);

    List<ParsedRow> parse(Path filePath, UUID fileId) throws FileParsingException;
}