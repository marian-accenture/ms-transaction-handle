# App 1 — Validation Test Evidence

Este documento sirve como guía para juntar evidencia del ticket de validaciones y adjuntarla en formato gráfico.

## Comando base

Ejecutar:

```powershell
& "C:\Java\maven\apache-maven-3.9.16\apache-maven-3.9.16\bin\mvn.cmd" test jacoco:report
```

Con eso quedan dos tipos de evidencia:

1. Resultado por caso de prueba en `target/surefire-reports/`
2. Cobertura HTML navegable en `target/site/jacoco/index.html`

## Qué adjuntar al ticket

### Evidencia mínima recomendada

1. Captura de `target/site/jacoco/index.html`
   Demuestra ejecución exitosa y cobertura generada.

2. Captura de la página HTML de la clase validada
   Ejemplos:
   - `target/site/jacoco/com.bank.ingestion.application.usecase/FileIngestionUseCaseImpl.html`
   - `target/site/jacoco/com.bank.ingestion.application.service/FileValidationApplicationServiceImpl.html`

3. Captura o adjunto del resultado por test en `target/surefire-reports/`
   Ejemplos:
   - `com.bank.ingestion.application.FileIngestionUseCaseImplTest.txt`
   - `com.bank.ingestion.application.FileValidationApplicationServiceTest.txt`

4. Si aplica, adjuntar ejemplo del archivo generado en carpeta `errores/`
   Esto demuestra visualmente que las líneas inválidas se separan para reproceso manual futuro.

## Casos del ticket a evidenciar

| Caso | Test | Evidencia principal |
|------|------|---------------------|
| Validación OK | `FileIngestionUseCaseImplTest.ingestReturnsProcessingWhenValidationIsSuccessful` | surefire + jacoco clase use case |
| Validación fallida | `FileIngestionUseCaseImplTest.ingestReturnsFailedAndAtLeastOneFailedRowWhenValidationFailsWithoutErrorDetails` | surefire + jacoco clase use case |
| Delegación de carpeta `errores` | `FileIngestionUseCaseImplTest.ingestDelegatesExpectedLineLengthAndErrorDirectory` | surefire |
| Generación de archivo de errores | `FileValidationApplicationServiceTest.validateAndHandleReturnsInvalidForChecksumMismatch` | surefire + archivo en `errores/` |
| Archivo válido no genera error | `FileValidationApplicationServiceTest.validateAndHandleDoesNotCreateErrorFileWhenInputIsValid` | surefire |
| Múltiples errores agrupados por línea | `FileValidationApplicationServiceTest.validateAndHandleGroupsMultipleErrorsInSameLineIntoSingleErrorOutputLine` | surefire + contenido del archivo generado |

## Secuencia sugerida para evidencia gráfica

```mermaid
flowchart TD
    A[Ejecutar mvn test jacoco:report] --> B[Revisar target/surefire-reports]
    A --> C[Abrir target/site/jacoco/index.html]
    B --> D[Captura por clase de test]
    C --> E[Captura de cobertura general]
    D --> F[Adjuntar al ticket]
    E --> F
    G[Si hubo lineas invalidas] --> H[Adjuntar archivo desde carpeta errores]
    H --> F
```

## Paquete de evidencia sugerido para el ticket

Nombrar archivos así:

1. `01-tests-green-overview.png`
2. `02-jacoco-validation-overview.png`
3. `03-jacoco-file-validation-service.png`
4. `04-jacoco-file-ingestion-use-case.png`
5. `05-error-file-sample.png`

## Nota práctica

Si el ticket pide algo visual rápido, con tres piezas alcanza:

1. Captura de `jacoco/index.html`
2. Captura del `.txt` de surefire del test puntual
3. Captura del archivo real generado en `errores/`

Eso demuestra ejecución, cobertura y resultado funcional del caso.