package com.bank.ingestion.adapter.file.parser;

import com.bank.ingestion.domain.model.ParsedRow;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.port.outbound.FileParsingException;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public interface FileParserStrategy {

    List<ParsedRow> parse(Path filePath, UUID fileId) throws FileParsingException;

    FileFormat supportedFormat();
}
