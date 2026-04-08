package io.github.vikasbairwa.testanalyzer.api;

import io.github.vikasbairwa.testanalyzer.repository.TestRunRepository;
import io.github.vikasbairwa.testanalyzer.PostgresTestContainerConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(PostgresTestContainerConfig.class)
class TestReportControllerIntegrationTest {

    private static final String API_KEY = "dev-secret-123";

    @Autowired
    private TestRunRepository testRunRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @BeforeEach
    void cleanDb() {
        testRunRepository.deleteAll();
    }

    @Test
    void uploadJUnit_thenLatestReturnsPersistedRun() throws Exception {
        String junitXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuites>
                  <testsuite name="CalculatorSuite" tests="3" failures="1" errors="0" skipped="1" time="0.23">
                    <testcase name="testAdd" classname="CalculatorSuite" time="0.10"/>
                    <testcase name="testSub" classname="CalculatorSuite" time="0.08">
                      <failure message="expected 5 but was 3" type="AssertionError"/>
                    </testcase>
                    <testcase name="testDiv" classname="CalculatorSuite" time="0.05">
                      <skipped message="Not implemented"/>
                    </testcase>
                  </testsuite>
                </testsuites>
                """;

        HttpResponse<String> uploadResponse = uploadXml("junit-report.xml", junitXml);
        assertThat(uploadResponse.statusCode()).isEqualTo(201);
        Map<?, ?> uploadBody = objectMapper.readValue(uploadResponse.body(), Map.class);
        assertThat(uploadBody.get("reportName")).isEqualTo("CalculatorSuite");
        assertThat(uploadBody.get("totalTests")).isEqualTo(3);
        assertThat(uploadBody.get("totalFailures")).isEqualTo(1);
        assertThat(uploadBody.get("totalErrors")).isEqualTo(0);
        assertThat(uploadBody.get("totalSkipped")).isEqualTo(1);
        assertThat(uploadBody.get("coverageCounterCount")).isEqualTo(0);

        HttpResponse<String> latestResponse = getLatest();
        assertThat(latestResponse.statusCode()).isEqualTo(200);
        Map<?, ?> latestBody = objectMapper.readValue(latestResponse.body(), Map.class);
        assertThat(latestBody.get("reportName")).isEqualTo("CalculatorSuite");
        assertThat(latestBody.get("totalTests")).isEqualTo(3);

        HttpResponse<String> trendResponse = get("/api/reports/trends");
        assertThat(trendResponse.statusCode()).isEqualTo(200);
        Map<?, ?> trendBody = objectMapper.readValue(trendResponse.body(), Map.class);
        assertThat(trendBody.get("movingAverages")).isInstanceOf(List.class);

        Object runId = uploadBody.get("runId");
        HttpResponse<String> gateResponse = get("/api/reports/check-gate?runId=" + runId + "&minPss=0&minCoverage=0");
        assertThat(gateResponse.statusCode()).isEqualTo(200);
        Map<?, ?> gateBody = objectMapper.readValue(gateResponse.body(), Map.class);
        assertThat(gateBody.get("passed")).isEqualTo(true);
    }

    @Test
    void uploadJaCoCo_thenLatestReturnsCoverageData() throws Exception {
        String jacocoXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <report name="coverage-module">
                  <counter type="INSTRUCTION" missed="20" covered="80"/>
                  <counter type="LINE" missed="5" covered="45"/>
                </report>
                """;

        HttpResponse<String> uploadResponse = uploadXml("jacoco.xml", jacocoXml);
        assertThat(uploadResponse.statusCode()).isEqualTo(201);
        Map<?, ?> uploadBody = objectMapper.readValue(uploadResponse.body(), Map.class);
        assertThat(uploadBody.get("reportName")).isEqualTo("coverage-module");
        assertThat(uploadBody.get("coverageCounterCount")).isEqualTo(2);
        assertThat(uploadBody.get("totalTests")).isEqualTo(0);

        HttpResponse<String> latestResponse = getLatest();
        assertThat(latestResponse.statusCode()).isEqualTo(200);
        Map<?, ?> latestBody = objectMapper.readValue(latestResponse.body(), Map.class);
        assertThat(latestBody.get("reportName")).isEqualTo("coverage-module");
        assertThat(latestBody.get("coverageCounterCount")).isEqualTo(2);

        HttpResponse<String> flakyResponse = get("/api/reports/flaky");
        assertThat(flakyResponse.statusCode()).isEqualTo(200);
        assertThat(flakyResponse.body()).contains("[");

        Object runId = uploadBody.get("runId");
        HttpResponse<String> gateResponse = get("/api/reports/check-gate?runId=" + runId + "&minPss=0&minCoverage=95");
        assertThat(gateResponse.statusCode()).isEqualTo(200);
        Map<?, ?> gateBody = objectMapper.readValue(gateResponse.body(), Map.class);
        assertThat(gateBody.get("passed")).isEqualTo(false);
    }

    @Test
    void uploadWithoutApiKey_returnsUnauthorized() throws Exception {
        String junitXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuites><testsuite name="s" tests="1" failures="0" errors="0" skipped="0"/></testsuites>
                """;
        HttpResponse<String> response = uploadXmlWithoutApiKey("junit-report.xml", junitXml);
        assertThat(response.statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> uploadXml(String filename, String xmlContent) throws Exception {
        String boundary = "Boundary-" + UUID.randomUUID();
        String multipartBody = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: application/xml\r\n\r\n"
                + xmlContent + "\r\n"
                + "--" + boundary + "--\r\n";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/reports/upload")))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-API-KEY", API_KEY)
                .POST(HttpRequest.BodyPublishers.ofString(multipartBody, StandardCharsets.UTF_8))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> uploadXmlWithoutApiKey(String filename, String xmlContent) throws Exception {
        String boundary = "Boundary-" + UUID.randomUUID();
        String multipartBody = "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: application/xml\r\n\r\n"
                + xmlContent + "\r\n"
                + "--" + boundary + "--\r\n";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl("/api/reports/upload")))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofString(multipartBody, StandardCharsets.UTF_8))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> getLatest() throws Exception {
        return get("/api/reports/latest");
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl(path)))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String baseUrl(String path) {
        return "http://localhost:" + port + path;
    }

}
