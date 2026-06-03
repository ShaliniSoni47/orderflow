# OrderFlow - Batch Processing System

## Environment Proof
* **Java Version:** JDK 17+ (Verified via `java -version`)
* **Build Tool:** Apache Maven (Verified via `mvn -v`)

## Dependencies
This project relies on the following standard libraries (managed via `pom.xml`):
* **Jackson Databind (2.15.2):** For streaming and parsing JSONL requests and JSON workflow definitions.
* **Apache POI (5.2.3):** For generating the required `.xlsx` operational reports and summaries.
* **Log4j-core (2.20.0):** Added specifically to provide a logging implementation for Apache POI to ensure a clean, error-free console output.
* **JUnit Jupiter API (5.9.2):** For unit testing pipeline stages.

---

## Build Instructions
To build the project from a clean checkout, resolve all dependencies, and compile the code, run:
```bash
mvn clean compile
```
## Running Tests
To execute the unit tests for the pipeline stages, run:
```bash
mvn test
```

## Execution Commands & Examples
### Task 1: Workflow Replay & Operations Report
To execute the workflow replay and generate the operations report, use:
```bash
mvn exec:java -Dexec.mainClass="com.orderflow.Main" -Dexec.args="--workflow workflow_definition.json --requests requests.jsonl --output report.xlsx"
```
Expected Output in ./out:
* `workflow-audit.jsonl`
* `invalid-events.log`
* `workflow-report.xlsx`
* `highlights.md`

### Task 2: Workflow Replay with Summary Report
To execute the workflow replay and generate a summary report, use:
```bash
mvn exec:java -Dexec.mainClass="com.orderflow.Main" -Dexec.args="--workflow workflow_definition.json --requests requests.jsonl --output summary_report.xlsx --summary"
```
Expected Output in ./out:
* `request-timeline.txt (Contains 80-char wrapped text and Hindi localization)`
* `parse-errors.log`
* `pipeline-summary.xlsx`

### Included Sample Data

The following sample files are included in the root directory to execute the commands above:

* **workflow-definition.json** - Contains the allowed state transitions (RECEIVED → VALIDATED → PROCESSING → COMPLETED).
* **order-events.csv** - Contains mock event data, including successful flows and intentional invalid events to test error logging.
* **requests.jsonl** - Contains standard requests, malformed JSON for parse testing, and invalid timestamps for validation testing.

## Honesty Declaration

* **Local Execution:** All code, including compilation, execution, and Excel generation, was run and verified entirely on my local machine using Maven and JDK 17.

* **AI Tools Usage:** AI assistance was utilized to bootstrap the initial boilerplate for Maven, structure the basic while-loop file reading patterns, and outline the Apache POI syntax. The core pipeline logic, validation rules, state machine enforcement, logging resolution, and localized glossary implementations were manually configured and reviewed to strictly meet the assignment specifications. No external translation or LLM APIs or tools are used at runtime.

