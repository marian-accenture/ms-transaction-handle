package com.bank.ingestion.adapter.file.parser;

import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.ParsedRow;
import com.bank.ingestion.domain.port.outbound.FileParsingException;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Component
public class CsvParser implements FileParserStrategy {

    @Override
    public List<ParsedRow> parse(Path filePath, UUID fileId) throws FileParsingException {
        throw new UnsupportedOperationException("TODO: implement CSV parser");
    }

    @Override
    public FileFormat supportedFormat() {
        return FileFormat.CSV;
    }
}
