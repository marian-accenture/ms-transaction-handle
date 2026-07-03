package com.bank.ingestion.domain.port.outbound;

public class FileParsingException extends Exception {

    public FileParsingException(String message) {
        super(message);
    }

    public FileParsingException(String message, Throwable cause) {
        super(message, cause);
    }
}
