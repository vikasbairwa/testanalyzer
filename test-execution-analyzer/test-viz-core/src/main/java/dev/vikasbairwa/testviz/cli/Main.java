package dev.vikasbairwa.testviz.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.vikasbairwa.testanalyzer.model.JaCoCoReport;
import io.github.vikasbairwa.testanalyzer.model.JUnitReport;
import io.github.vikasbairwa.testanalyzer.model.ParsedReport;
import io.github.vikasbairwa.testanalyzer.model.jacoco.JaCoCoCounter;
import io.github.vikasbairwa.testanalyzer.model.junit.TestSuite;
import io.github.vikasbairwa.testanalyzer.service.ReportParserService;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

public final class Main {

    private Main() {
    }

    /**
     * CLI entrypoint for parsing, uploading, and optional gate evaluation.
     *
     * @param args command-line arguments (file path and optional flags)
     */
    public static void main(String[] args) {
        if (args.length == 0 || isHelp(args[0])) {
            printHelp();
            return;
        }

        CliOptions options;
        try {
            options = parseOptions(args);
        } catch (IllegalArgumentException ex) {
            System.err.println("Error: " + ex.getMessage());
            printHelp();
            System.exit(1);
            return;
        }

        Path reportPath = Path.of(options.reportPath()).toAbsolutePath().normalize();
        if (!Files.exists(reportPath)) {
            System.err.println("Error: file not found: " + reportPath);
            System.exit(1);
        }
        if (!Files.isRegularFile(reportPath)) {
            System.err.println("Error: path is not a file: " + reportPath);
            System.exit(1);
        }

        String hint = detectFileHint(reportPath);
        if (!hint.isEmpty()) {
            System.out.println("Detected input hint: " + hint);
        }

        var parser = new ReportParserService();
        try (InputStream in = Files.newInputStream(reportPath)) {
            ParsedReport report = parser.parse(in);
            printSummary(reportPath, report);
            uploadAndCheckGate(reportPath, options);
        } catch (IOException | IllegalArgumentException ex) {
            System.err.println("Error: unable to parse report: " + ex.getMessage());
            System.exit(1);
        }
    }

    private static boolean isHelp(String arg) {
        return "-h".equals(arg) || "--help".equals(arg);
    }

    private static CliOptions parseOptions(String[] args) {
        String reportPath = args[0];
        String apiBaseUrl = "http://localhost:8080";
        String apiKey = System.getenv().getOrDefault("TESTVIZ_API_KEY", "dev-secret-123");
        Double minPss = null;
        Double minCoverage = null;

        for (int i = 1; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--api-base-url" -> {
                    i = requireValueIndex(args, i, arg);
                    apiBaseUrl = args[i];
                }
                case "--min-pss" -> {
                    i = requireValueIndex(args, i, arg);
                    minPss = parseDouble(args[i], arg);
                }
                case "--min-coverage" -> {
                    i = requireValueIndex(args, i, arg);
                    minCoverage = parseDouble(args[i], arg);
                }
                case "--api-key" -> {
                    i = requireValueIndex(args, i, arg);
                    apiKey = args[i];
                }
                default -> throw new IllegalArgumentException("Unknown option: " + arg);
            }
        }

        return new CliOptions(reportPath, apiBaseUrl, apiKey, minPss, minCoverage);
    }

    private static int requireValueIndex(String[] args, int current, String flag) {
        int next = current + 1;
        if (next >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return next;
    }

    private static double parseDouble(String value, String flag) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException badNumber) {
            throw new IllegalArgumentException("Invalid numeric value for " + flag + ": " + value);
        }
    }

    private static String detectFileHint(Path path) {
        String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return switch (fileName) {
            case String n when n.contains("jacoco") -> "JaCoCo report (filename)";
            case String n when n.contains("junit") || n.contains("surefire") || n.contains("test") ->
                    "JUnit report (filename)";
            default -> "";
        };
    }

    private static void printSummary(Path reportPath, ParsedReport report) {
        System.out.println("Report file: " + reportPath);

        // Java 25 pattern matching over sealed ParsedReport.
        switch (report) {
            case JUnitReport(var suites) -> {
                int totalTests = suites.stream().mapToInt(TestSuite::tests).sum();
                int failures = suites.stream().mapToInt(TestSuite::failures).sum();
                int errors = suites.stream().mapToInt(TestSuite::errors).sum();
                int skipped = suites.stream().mapToInt(TestSuite::skipped).sum();
                int passed = Math.max(0, totalTests - failures - errors - skipped);
                System.out.println("Type       : JUnit");
                System.out.println("Suites     : " + suites.size());
                System.out.println("Total tests: " + totalTests);
                System.out.println("Passed     : " + passed);
                System.out.println("Failed     : " + failures);
                System.out.println("Errors     : " + errors);
                System.out.println("Skipped    : " + skipped);
                System.out.printf(Locale.ROOT, "Pass rate  : %.2f%%%n", percentage(passed, totalTests));
            }
            case JaCoCoReport(var name, _, var packages, var counters) -> {
                double lineCoverage = counters.stream()
                        .filter(counter -> "LINE".equals(counter.type()))
                        .findFirst()
                        .map(JaCoCoCounter::coveragePercentage)
                        .orElse(0.0);
                System.out.println("Type       : JaCoCo");
                System.out.println("Name       : " + name);
                System.out.println("Packages   : " + packages.size());
                System.out.println("Counters   : " + counters.size());
                System.out.printf(Locale.ROOT, "Coverage %% : %.2f%%%n", lineCoverage);
            }
        }
    }

    private static double percentage(int part, int total) {
        return total == 0 ? 0.0 : (part * 100.0) / total;
    }

    private static void uploadAndCheckGate(Path reportPath, CliOptions options) {
        String baseUrl = options.apiBaseUrl().endsWith("/")
                ? options.apiBaseUrl().substring(0, options.apiBaseUrl().length() - 1)
                : options.apiBaseUrl();

        HttpClient client = HttpClient.newHttpClient();
        ObjectMapper objectMapper = new ObjectMapper();
        String boundary = "Boundary-" + UUID.randomUUID();

        try {
            HttpRequest uploadRequest = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/reports/upload"))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .header("X-API-KEY", options.apiKey())
                    .POST(HttpRequest.BodyPublishers.ofByteArray(multipartBody(reportPath, boundary)))
                    .build();

            HttpResponse<String> uploadResponse = client.send(uploadRequest, HttpResponse.BodyHandlers.ofString());
            if (uploadResponse.statusCode() != 201) {
                System.err.println("GATE FAILED: upload rejected with HTTP " + uploadResponse.statusCode());
                System.exit(1);
            }

            JsonNode uploadJson = objectMapper.readTree(uploadResponse.body());
            long runId = uploadJson.path("runId").asLong(-1);
            if (runId < 0) {
                System.err.println("GATE FAILED: upload response missing runId");
                System.exit(1);
            }

            StringBuilder gateUrl = new StringBuilder(baseUrl).append("/api/reports/check-gate?runId=").append(runId);
            if (options.minPss() != null) {
                gateUrl.append("&minPss=").append(options.minPss());
            }
            if (options.minCoverage() != null) {
                gateUrl.append("&minCoverage=").append(options.minCoverage());
            }

            HttpRequest gateRequest = HttpRequest.newBuilder()
                    .uri(URI.create(gateUrl.toString()))
                    .header("X-API-KEY", options.apiKey())
                    .GET()
                    .build();
            HttpResponse<String> gateResponse = client.send(gateRequest, HttpResponse.BodyHandlers.ofString());
            if (gateResponse.statusCode() != 200) {
                System.err.println("GATE FAILED: check-gate endpoint returned HTTP " + gateResponse.statusCode());
                System.exit(1);
            }

            JsonNode gateJson = objectMapper.readTree(gateResponse.body());
            boolean passed = gateJson.path("passed").asBoolean(false);
            System.out.println("Gate status: " + (passed ? "PASSED" : "FAILED"));
            if (!passed) {
                JsonNode reasons = gateJson.path("reasons");
                for (int i = 0; i < reasons.size(); i++) {
                    System.err.println(" - " + reasons.get(i).asText());
                }
                System.err.println("GATE FAILED");
                System.exit(1);
            }
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            System.err.println("GATE FAILED: unable to complete gate check: " + ex.getMessage());
            System.exit(1);
        }
    }

    private static byte[] multipartBody(Path reportPath, String boundary) throws IOException {
        byte[] fileBytes = Files.readAllBytes(reportPath);
        String fileName = reportPath.getFileName().toString();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\n").getBytes());
        out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n").getBytes());
        out.write("Content-Type: application/xml\r\n\r\n".getBytes());
        out.write(fileBytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes());
        return out.toByteArray();
    }

    private static void printHelp() {
        System.out.println("Test Viz Core CLI");
        System.out.println("Usage:");
        System.out.println("  java -jar test-viz-core-<version>.jar <path-to-junit-or-jacoco-xml> [options]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  -h, --help                Show this help message");
        System.out.println("  --api-base-url <url>      TestViz app base URL (default: http://localhost:8080)");
        System.out.println("  --api-key <key>           API key for secured endpoints");
        System.out.println("  --min-pss <value>         Minimum required project PSS (0.0 - 1.0)");
        System.out.println("  --min-coverage <value>    Minimum required master coverage percent (0 - 100)");
    }

    private record CliOptions(
            String reportPath,
            String apiBaseUrl,
            String apiKey,
            Double minPss,
            Double minCoverage
    ) {
    }
}
