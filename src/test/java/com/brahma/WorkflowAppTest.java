package com.brahma;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorkflowAppTest {

    @TempDir
    Path tempDir;

    private File createMockDefinition() throws Exception {
        File defFile = tempDir.resolve("workflow-definition.json").toFile();
        String json = """
            {
              "states": ["RECEIVED", "VALIDATED", "COMPLETED"],
              "transitions": [
                {"from": "RECEIVED", "on": "VALIDATE", "to": "VALIDATED"},
                {"from": "VALIDATED", "on": "FINISH", "to": "COMPLETED"}
              ]
            }
            """;
        Files.writeString(defFile.toPath(), json);
        return defFile;
    }

    @Test
    void testValidTransitionsAndAuditLog() throws Exception {
        // Arrange
        File defFile = createMockDefinition();
        File eventsFile = tempDir.resolve("events.csv").toFile();
        File outDir = tempDir.resolve("out").toFile();

        String csv = "order_id, timestamp, event_type, actor, note\n" +
                "ORD-1, 2024-01-01T10:00:00Z, VALIDATE, System, OK\n" +
                "ORD-1, 2024-01-01T10:05:00Z, FINISH, System, Done";
        Files.writeString(eventsFile.toPath(), csv);

        // Act
        WorkflowApp.main(new String[]{"--events", eventsFile.getAbsolutePath(), "--definition", defFile.getAbsolutePath(), "--out-dir", outDir.getAbsolutePath()});

        // Assert: Check Audit Log
        File auditLog = new File(outDir, "workflow-audit.jsonl");
        assertTrue(auditLog.exists());
        List<String> auditLines = Files.readAllLines(auditLog.toPath());
        assertEquals(2, auditLines.size(), "Should log exactly 2 successful transitions");
        assertTrue(auditLines.get(0).contains("\"to\":\"VALIDATED\""));
        assertTrue(auditLines.get(1).contains("\"to\":\"COMPLETED\""));
    }

    @Test
    void testInvalidTransitionLogging() throws Exception {
        // Arrange
        File defFile = createMockDefinition();
        File eventsFile = tempDir.resolve("events.csv").toFile();
        File outDir = tempDir.resolve("out").toFile();

        // ILLEGAL_EVENT is not in the JSON definition for the RECEIVED state
        String csv = "order_id, timestamp, event_type, actor, note\n" +
                "ORD-2, 2024-01-01T10:00:00Z, ILLEGAL_EVENT, System, Bad";
        Files.writeString(eventsFile.toPath(), csv);

        // Act
        WorkflowApp.main(new String[]{"--events", eventsFile.getAbsolutePath(), "--definition", defFile.getAbsolutePath(), "--out-dir", outDir.getAbsolutePath()});

        // Assert: Check Invalid Log
        File invalidLog = new File(outDir, "invalid-events.log");
        assertTrue(invalidLog.exists());
        String logContent = Files.readString(invalidLog.toPath());
        assertTrue(logContent.contains("Illegal event 'ILLEGAL_EVENT' for state 'RECEIVED'"));
    }

    @Test
    void testTerminalStateEnforcement() throws Exception {
        // Arrange
        File defFile = createMockDefinition();
        File eventsFile = tempDir.resolve("events.csv").toFile();
        File outDir = tempDir.resolve("out").toFile();

        // Push to COMPLETED (terminal), then try to send another event
        String csv = "order_id, timestamp, event_type, actor, note\n" +
                "ORD-3, 2024-01-01T10:00:00Z, VALIDATE, System, OK\n" +
                "ORD-3, 2024-01-01T10:05:00Z, FINISH, System, Done\n" +
                "ORD-3, 2024-01-01T10:10:00Z, ANY_EVENT, System, Fails";
        Files.writeString(eventsFile.toPath(), csv);

        // Act
        WorkflowApp.main(new String[]{"--events", eventsFile.getAbsolutePath(), "--definition", defFile.getAbsolutePath(), "--out-dir", outDir.getAbsolutePath()});

        // Assert: Check that the third event was rejected because the state was terminal
        File invalidLog = new File(outDir, "invalid-events.log");
        String logContent = Files.readString(invalidLog.toPath());
        assertTrue(logContent.contains("already in terminal state COMPLETED"));
    }

    @Test
    void testExcelAndHighlightsGeneration() throws Exception {
        // Arrange
        File defFile = createMockDefinition();
        File eventsFile = tempDir.resolve("events.csv").toFile();
        File outDir = tempDir.resolve("out").toFile();

        String csv = "order_id, timestamp, event_type, actor, note\n" +
                "ORD-4, 2024-01-01T10:00:00Z, VALIDATE, System, OK";
        Files.writeString(eventsFile.toPath(), csv);

        // Act
        WorkflowApp.main(new String[]{"--events", eventsFile.getAbsolutePath(), "--definition", defFile.getAbsolutePath(), "--out-dir", outDir.getAbsolutePath()});

        // Assert
        File excelReport = new File(outDir, "workflow-report.xlsx");
        assertTrue(excelReport.exists(), "Excel report should be generated");
        assertTrue(excelReport.length() > 0, "Excel report should not be empty");

        File highlights = new File(outDir, "highlights.md");
        assertTrue(highlights.exists(), "Highlights markdown should be generated");
        assertTrue(Files.readString(highlights.toPath()).contains("ORD-4"), "Highlights should track the order");
    }
}