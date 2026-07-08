# App 1 — Solution Flow Diagram

This diagram summarizes the end-to-end ingestion flow for App 1.

![App 1 flow diagram](08-flow-diagram.svg)

```mermaid
flowchart TD
    A[Kafka topic: transaction.file.ready] --> B[Consume FileReadyEvent]
    B --> C[Idempotency check\neventId already processed?]
    C -- yes --> C1[Ignore duplicate event\nACK offset]
    C -- no --> D[SHA-256 duplicate file check]
    D -- duplicate --> D1[Mark file DUPLICATE\nPublish FileProcessedEvent\nACK offset]
    D -- new file --> E[Resolve parser by FileFormat\nFileParserFactory]
    E -- unsupported --> E1[Mark file FAILED\nPublish failure event\nACK offset]
    E --> F[Parse file into ParsedRow list]
    F --> G[File-level validation\nV01-V10]
    G -- invalid --> G1[Mark file FAILED\nPublish failure event\nACK offset]
    G -- valid --> H[Row-level processing]
    H --> H1[Validate row\nV11-V24]
    H1 -- invalid row --> H2[Skip row\nStore warning]
    H1 -- valid row --> H3[Resolve / auto-create account]
    H3 --> H4[Persist transaction batch\nPostgreSQL]
    H4 --> H5[Write audit log\nMongoDB]
    H2 --> I[Continue with next row]
    H5 --> I
    I --> J[Reconciliation checks\nV25-V29]
    J --> K[Persist file metadata\nPostgreSQL + MongoDB]
    K --> L[Publish FileProcessedEvent\ntransaction.file.processed]
    L --> M[ACK Kafka offset\nMANUAL_IMMEDIATE]

    C1 --> Z[End]
    D1 --> Z
    E1 --> Z
    G1 --> Z
    M --> Z
```

## Supporting components

```mermaid
flowchart LR
    subgraph Inbound
        K1[Kafka listener] --> U1[FileIngestionUseCaseImpl]
    end

    subgraph Application
        U1 --> O1[IngestionOrchestrator]
        U1 --> V1[FileValidationService]
        U1 --> R1[RowValidationService]
        U1 --> A1[AccountResolutionService]
    end

    subgraph File Parsing
        F1[FileParserFactory] --> S1[CsvParser]
        F1 --> S2[JsonParser]
        F1 --> S3[TxtFixedWidthParser]
        F1 --> S4[XmlParser]
    end

    subgraph Outbound
        O1 --> P1[PostgreSQL repositories]
        O1 --> M1[MongoDB audit repository]
        O1 --> K2[Kafka publisher]
    end
```

## Reading guide

- The file is rejected early for duplicates, unsupported formats, or file-level validation failures.
- Invalid rows do not fail the whole file; they are skipped with warnings.
- The Kafka offset is committed only after the file metadata is persisted and the processed event is published.
