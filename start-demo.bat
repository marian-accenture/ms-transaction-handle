@echo off
REM Start the application with the 'demo' profile (uses H2 in-memory and Kafka mocks)
mvn -Dspring-boot.run.profiles=demo spring-boot:run
