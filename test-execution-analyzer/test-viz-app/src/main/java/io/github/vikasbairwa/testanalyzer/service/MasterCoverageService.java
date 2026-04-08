package io.github.vikasbairwa.testanalyzer.service;

import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.XMLConstants;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.OptionalDouble;

@Service
public class MasterCoverageService {

    private static final Logger log = LoggerFactory.getLogger(MasterCoverageService.class);

    private final Path aggregateJacocoXmlPath;

    public MasterCoverageService(
            @Value("${testviz.jacoco.aggregate-report-path:target/site/jacoco-aggregate/jacoco.xml}")
            String aggregateJacocoXmlPath
    ) {
        this.aggregateJacocoXmlPath = Path.of(aggregateJacocoXmlPath);
    }

    public OptionalDouble masterLineCoverage() {
        try {
            if (!Files.exists(aggregateJacocoXmlPath)) {
                log.debug("Aggregate JaCoCo report not found at {}", aggregateJacocoXmlPath);
                return OptionalDouble.empty();
            }
            String xml = Files.readString(aggregateJacocoXmlPath, StandardCharsets.UTF_8)
                    .replaceFirst("(?is)<!DOCTYPE[^>]*>", "");
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            Document document = factory.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            NodeList counters = document.getElementsByTagName("counter");
            for (int i = 0; i < counters.getLength(); i++) {
                Element counter = (Element) counters.item(i);
                if (!"LINE".equals(counter.getAttribute("type"))) {
                    continue;
                }
                int missed = Integer.parseInt(counter.getAttribute("missed"));
                int covered = Integer.parseInt(counter.getAttribute("covered"));
                int total = missed + covered;
                double coverage = total == 0 ? 0.0 : (covered * 100.0) / total;
                log.info("Resolved master LINE coverage={} from {}", coverage, aggregateJacocoXmlPath);
                return OptionalDouble.of(coverage);
            }
            log.warn("No LINE counter found in aggregate JaCoCo report at {}", aggregateJacocoXmlPath);
            return OptionalDouble.empty();
        } catch (Exception ex) {
            log.warn("Unable to compute master coverage from {}: {}", aggregateJacocoXmlPath, ex.getMessage());
            return OptionalDouble.empty();
        }
    }
}
