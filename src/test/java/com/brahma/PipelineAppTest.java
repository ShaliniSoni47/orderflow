package com.brahma;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PipelineAppTest {

    @TempDir
    Path tempDir; // Automatically creates and cleans up a temp directory for tests

    @Test
    void testParseErrorStage() throws Exception {
        // Arrange: Create an input file with malformed JSON
        File inputFile = tempDir.resolve("requests.jsonl").toFile();
        File outDir = tempDir.resolve("out").toFile();
        Files.writeString(inputFile.toPath(), "{\"request_id\": \"REQ-1\", \"bad_json");

        // Act: Run the pipeline
        PipelineApp.main(new String[]{"--input", inputFile.getAbsolutePath(), "--out-dir", outDir.getAbsolutePath()});

        // Assert: Verify parse-errors.log caught the malformed line
        File errorLog = new File(outDir, "parse-errors.log");
        assertTrue(errorLog.exists(), "Parse error log should be created");

        String logContent = Files.readString(errorLog.toPath());
        assertTrue(logContent.contains("Malformed JSON"), "Log should contain the parse error reason");
    }

    @Test
    void testValidationFailStage() throws Exception {
        // Arrange: Create valid JSON, but missing the required customer_id
        File inputFile = tempDir.resolve("requests.jsonl").toFile();
        File outDir = tempDir.resolve("out").toFile();
        String invalidRequest = "{\"request_id\": \"REQ-2\", \"created_at\": \"2024-06-01T10:00:00Z\", \"customer_id\": \"\", \"action\": \"CREATE_ORDER\", \"payload\": \"items:2\"}";
        Files.writeString(inputFile.toPath(), invalidRequest);

        // Act
        PipelineApp.main(new String[]{"--input", inputFile.getAbsolutePath(), "--out-dir", outDir.getAbsolutePath()});

        // Assert: Timeline should be empty because it was rejected, but summary excel should exist
        File timeline = new File(outDir, "request-timeline.txt");
        assertTrue(timeline.exists());
        assertEquals(0, Files.size(timeline.toPath()), "Timeline should be empty for a rejected request");

        File summaryExcel = new File(outDir, "pipeline-summary.xlsx");
        assertTrue(summaryExcel.exists(), "Summary excel should still be generated");
    }

    @Test
    void testExportFormattingStage() throws Exception {
        // Arrange: Valid request to test the export timeline output
        File inputFile = tempDir.resolve("requests.jsonl").toFile();
        File outDir = tempDir.resolve("out").toFile();
        String validRequest = "{\"request_id\": \"REQ-3\", \"created_at\": \"2024-06-01T10:00:00Z\", \"customer_id\": \"C-99\", \"action\": \"CREATE_ORDER\", \"payload\": \"test\"}";
        Files.writeString(inputFile.toPath(), validRequest);

        // Act
        PipelineApp.main(new String[]{"--input", inputFile.getAbsolutePath(), "--out-dir", outDir.getAbsolutePath()});

        // Assert: Verify the block structure and Hindi translation
        File timeline = new File(outDir, "request-timeline.txt");
        List<String> lines = Files.readAllLines(timeline.toPath());

        assertFalse(lines.isEmpty(), "Timeline should have content");
        assertTrue(lines.get(0).contains("REQ-3 | 2024-06-01T10:00:00Z"), "Header must match format rules");
        assertTrue(lines.get(2).contains("CREATE_ORDER for customer C-99"), "Line 1 must contain action and customer ID");

        // Test translation mapping (should contain Hindi text from our TranslationDict)
        boolean hasHindi = lines.stream().anyMatch(line -> line.contains("ऑर्डर बनाने का अनुरोध"));
        assertTrue(hasHindi, "Block must contain the localized Hindi translation");
    }
}