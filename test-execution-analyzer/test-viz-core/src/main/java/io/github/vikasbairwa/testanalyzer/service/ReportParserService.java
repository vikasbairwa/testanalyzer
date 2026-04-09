package io.github.vikasbairwa.testanalyzer.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.dataformat.xml.XmlFactory;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import io.github.vikasbairwa.testanalyzer.model.JaCoCoReport;
import io.github.vikasbairwa.testanalyzer.model.JUnitReport;
import io.github.vikasbairwa.testanalyzer.model.ParsedReport;
import io.github.vikasbairwa.testanalyzer.model.junit.TestSuite;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public class ReportParserService {

    private static final Logger log = LoggerFactory.getLogger(ReportParserService.class);

    private final XmlMapper xmlMapper;

    public ReportParserService() {
        XMLInputFactory secureInputFactory = XMLInputFactory.newFactory();
        secureInputFactory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        secureInputFactory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);

        this.xmlMapper = XmlMapper.builder(new XmlFactory(secureInputFactory))
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .configure(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY, true)
                .build();
    }

    /**
     * Parses an XML input stream into a typed {@link ParsedReport} using
     * pattern matching for switch to dispatch based on the root element.
     * Designed to be called from Virtual Threads — all I/O is blocking-friendly.
     *
     * @param xmlStream XML input stream for either JUnit or JaCoCo format
     * @return parsed report instance as either {@link JUnitReport} or {@link JaCoCoReport}
     * @throws IOException if the input stream cannot be read
     */
    public ParsedReport parse(InputStream xmlStream) throws IOException {
        byte[] bytes = xmlStream.readAllBytes();
        String rootElement = detectRootElement(bytes);
        log.debug("Detected XML root element '{}' for report parsing", rootElement);

        try {
            ParsedReport parsedReport = switch (rootElement) {
                case "testsuites" -> xmlMapper.readValue(bytes, JUnitReport.class);
                case "testsuite" -> {
                    TestSuite suite = xmlMapper.readValue(bytes, TestSuite.class);
                    yield new JUnitReport(List.of(suite));
                }
                case "report" -> xmlMapper.readValue(bytes, JaCoCoReport.class);
                default -> throw new IllegalArgumentException(
                        "Unsupported XML report format with root element: <%s>".formatted(rootElement)
                );
            };
            log.info("Parsed XML report successfully as {}", parsedReport.getClass().getSimpleName());
            return parsedReport;
        } catch (IOException | RuntimeException parseFailure) {
            log.warn("Failed to parse XML with root '{}': {}", rootElement, parseFailure.getMessage());
            throw new IllegalArgumentException("Failed to parse XML: " + parseFailure.getMessage(), parseFailure);
        }
    }

    /**
     * Produces a human-readable summary of a parsed report using
     * Java 25 record patterns in a switch expression.
     *
     * @param report parsed report model
     * @return formatted summary string for console output
     */
    public String describe(ParsedReport report) {
        return switch (report) {
            case JUnitReport(var suites) -> {
                int totalTests = suites.stream().mapToInt(TestSuite::tests).sum();
                int totalFailures = suites.stream().mapToInt(TestSuite::failures).sum();
                int totalErrors = suites.stream().mapToInt(TestSuite::errors).sum();
                yield "JUnit Report: %d tests, %d failures, %d errors across %d suites"
                        .formatted(totalTests, totalFailures, totalErrors, suites.size());
            }
            case JaCoCoReport(var name, _, var packages, var counters) -> {
                String coverage = counters.stream()
                        .filter(c -> "LINE".equals(c.type()))
                        .findFirst()
                        .map(c -> "%.1f%%".formatted(c.coveragePercentage()))
                        .orElse("N/A");
                yield "JaCoCo Report '%s': %d packages, line coverage: %s"
                        .formatted(name, packages.size(), coverage);
            }
        };
    }

    private String detectRootElement(byte[] bytes) {
        try {
            var factory = XMLInputFactory.newFactory();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            var reader = factory.createXMLStreamReader(new ByteArrayInputStream(bytes));
            while (reader.hasNext()) {
                if (reader.next() == XMLStreamConstants.START_ELEMENT) {
                    String localName = reader.getLocalName();
                    reader.close();
                    return localName;
                }
            }
            reader.close();
        } catch (XMLStreamException e) {
            throw new IllegalArgumentException("Failed to parse XML: " + e.getMessage(), e);
        }
        throw new IllegalArgumentException("Empty or invalid XML document");
    }
}
