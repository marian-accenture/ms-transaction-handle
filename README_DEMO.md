Demo instructions

This project includes a demo profile that runs the application using:
- H2 in-memory database (no Postgres required)
- Kafka interactions simulated by MockFileProcessedEventPublisher (do NOT activate the 'kafka' profile)

How to run the demo (Windows):
1. Build and start: start-demo.bat
   This runs: mvn -Dspring-boot.run.profiles=demo spring-boot:run
2. The application will create a small sample TXT file and trigger the ingestion flow via a DemoRunner.
3. Watch the logs for lines like "Mock Kafka publish: ..." which indicate the mock publisher was used.

Notes:
- Flyway migrations are disabled in the demo profile and JPA is configured with create-drop for ease of demo.
- The demo runner now generates a valid 300-character fixed-width TXT and computes the real SHA-256 checksum before invoking the mock Kafka flow.
- To run against real Kafka and Postgres, use a different profile (e.g., 'kafka') and provide the required services.
