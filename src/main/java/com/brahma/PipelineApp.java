package com.brahma;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class PipelineApp {

    private static final Set<String> ALLOWED_ACTIONS = Set.of("CREATE_ORDER", "CANCEL_ORDER", "UPDATE_ADDRESS");

    public static void main(String[] args) throws Exception {
        String inputFile = "", outDir = "";
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--input")) inputFile = args[++i];
            if (args[i].equals("--out-dir")) outDir = args[++i];
        }

        Files.createDirectories(Paths.get(outDir));
        File parseErrorsLog = new File(outDir, "parse-errors.log");
        File timelineExport = new File(outDir, "request-timeline.txt");

        ObjectMapper mapper = new ObjectMapper();
        int validBlockCounter = 1;

        // Track statistics for the Excel report: action -> [accepted_count, rejected_count]
        Map<String, int[]> actionStats = new HashMap<>();

        try (BufferedReader br = new BufferedReader(new FileReader(inputFile));
             FileWriter errorWriter = new FileWriter(parseErrorsLog);
             FileWriter timelineWriter = new FileWriter(timelineExport)) {

            String line;
            int lineNumber = 0;

            while ((line = br.readLine()) != null) {
                lineNumber++;
                ObjectNode request;

                try {
                    request = (ObjectNode) mapper.readTree(line);
                } catch (Exception e) {
                    errorWriter.write("Line " + lineNumber + ": Malformed JSON\n");
                    continue;
                }

                String reqId = request.path("request_id").asText("");
                String custId = request.path("customer_id").asText("");
                String action = request.path("action").asText("UNKNOWN_ACTION");
                String createdAt = request.path("created_at").asText("");
                String payload = request.path("payload").asText("");

                String rejectionReason = null;

                if (reqId.isEmpty() || custId.isEmpty()) {
                    rejectionReason = "Missing request_id or customer_id";
                } else if (!ALLOWED_ACTIONS.contains(action)) {
                    rejectionReason = "Invalid action type";
                } else if (action.equals("CANCEL_ORDER") && !payload.contains("order_id=")) {
                    rejectionReason = "CANCEL_ORDER missing order_id in payload";
                } else {
                    try {
                        Instant.parse(createdAt);
                    } catch (Exception e) {
                        rejectionReason = "Invalid ISO-8601 timestamp";
                    }
                }

                // Initialize stats array if this is a new action type
                actionStats.putIfAbsent(action, new int[]{0, 0});

                if (rejectionReason == null) {
                    request.put("stage", "VALIDATED");
                    actionStats.get(action)[0]++; // Increment accepted

                    Instant start = Instant.parse(createdAt);
                    Instant end = start.plus(5, ChronoUnit.SECONDS);
                    String hindiAction = TranslationDictionary.HINDI_ACTIONS.getOrDefault(action, action);

                    timelineWriter.write(validBlockCounter + reqId + " | " + createdAt + "\n");
                    timelineWriter.write(start.toString() + " --> " + end.toString() + "\n");
                    timelineWriter.write(action + " for customer " + custId + ": payload processed.\n");
                    timelineWriter.write("ग्राहक " + custId + " के लिए " + hindiAction + "।\n\n");

                    validBlockCounter++;
                } else {
                    request.put("stage", "REJECTED");
                    request.put("rejection_reason", rejectionReason);
                    actionStats.get(action)[1]++; // Increment rejected
                }
            }
        }

        // --- EXCEL GENERATION START ---
        generateSummaryExcel(actionStats, outDir);
        // --- EXCEL GENERATION END ---

        System.out.println("Task 2 Complete. Timeline and summary generated.");
    }

    private static void generateSummaryExcel(Map<String, int[]> actionStats, String outDir) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {

            // Create a sheet for every action type encountered
            for (Map.Entry<String, int[]> entry : actionStats.entrySet()) {
                String actionName = entry.getKey();
                int acceptedCount = entry.getValue()[0];
                int rejectedCount = entry.getValue()[1];

                // Excel limits sheet names to 31 chars and bans certain characters, sanitize to be safe
                String sheetName = actionName.replaceAll("[^a-zA-Z0-9_]", "");
                if (sheetName.length() > 30) sheetName = sheetName.substring(0, 30);

                XSSFSheet sheet = workbook.createSheet(sheetName);

                // Header
                XSSFRow headerRow = sheet.createRow(0);
                headerRow.createCell(0).setCellValue("action");
                headerRow.createCell(1).setCellValue("accepted_count");
                headerRow.createCell(2).setCellValue("rejected_count");

                // Data Row
                XSSFRow dataRow = sheet.createRow(1);
                dataRow.createCell(0).setCellValue(actionName);
                dataRow.createCell(1).setCellValue(acceptedCount);
                dataRow.createCell(2).setCellValue(rejectedCount);
            }

            try (FileOutputStream fos = new FileOutputStream(new File(outDir, "pipeline-summary.xlsx"))) {
                workbook.write(fos);
            }
        }
    }
}