package io.github.vikasbairwa.testanalyzer.service;

import io.github.vikasbairwa.testanalyzer.model.JaCoCoReport;
import io.github.vikasbairwa.testanalyzer.model.JUnitReport;
import io.github.vikasbairwa.testanalyzer.model.ParsedReport;
import io.github.vikasbairwa.testanalyzer.model.junit.TestCase;
import io.github.vikasbairwa.testanalyzer.model.junit.TestSuite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ReportParserServiceTest {

    private ReportParserService parserService;

    @BeforeEach
    void setUp() {
        parserService = new ReportParserService();
    }

    @Test
    void parseJUnitReport_withTestSuitesRoot() throws IOException {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuites>
                  <testsuite name="com.example.CalculatorTest" tests="3" failures="1" errors="0" skipped="1"
                             time="0.123" timestamp="2025-01-15T10:30:00">
                    <testcase name="testAdd" classname="com.example.CalculatorTest" time="0.045"/>
                    <testcase name="testSubtract" classname="com.example.CalculatorTest" time="0.078">
                      <failure message="expected 5 but was 3" type="java.lang.AssertionError">
                        at com.example.CalculatorTest.testSubtract(CalculatorTest.java:25)
                      </failure>
                    </testcase>
                    <testcase name="testDivideByZero" classname="com.example.CalculatorTest" time="0.0">
                      <skipped message="Not yet implemented"/>
                    </testcase>
                  </testsuite>
                </testsuites>
                """;

        ParsedReport result = parserService.parse(toStream(xml));

        assertInstanceOf(JUnitReport.class, result);
        JUnitReport report = (JUnitReport) result;

        assertEquals(1, report.testSuites().size());

        TestSuite suite = report.testSuites().getFirst();
        assertEquals("com.example.CalculatorTest", suite.name());
        assertEquals(3, suite.tests());
        assertEquals(1, suite.failures());
        assertEquals(0, suite.errors());
        assertEquals(1, suite.skipped());
        assertEquals(3, suite.testCases().size());

        TestCase passing = suite.testCases().get(0);
        assertEquals("testAdd", passing.name());
        assertTrue(passing.passed());

        TestCase failing = suite.testCases().get(1);
        assertEquals("testSubtract", failing.name());
        assertTrue(failing.failed());
        assertNotNull(failing.failure());
        assertEquals("expected 5 but was 3", failing.failure().message());
        assertEquals("java.lang.AssertionError", failing.failure().type());

        TestCase skipped = suite.testCases().get(2);
        assertEquals("testDivideByZero", skipped.name());
        assertTrue(skipped.wasSkipped());
        assertEquals("Not yet implemented", skipped.skipped().message());
    }

    @Test
    void parseJUnitReport_singleTestSuiteRoot() throws IOException {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <testsuite name="com.example.SimpleTest" tests="1" failures="0" errors="0" skipped="0" time="0.01">
                  <testcase name="testHello" classname="com.example.SimpleTest" time="0.005"/>
                </testsuite>
                """;

        ParsedReport result = parserService.parse(toStream(xml));

        assertInstanceOf(JUnitReport.class, result);
        JUnitReport report = (JUnitReport) result;
        assertEquals(1, report.testSuites().size());
        assertEquals("com.example.SimpleTest", report.testSuites().getFirst().name());
        assertEquals(1, report.testSuites().getFirst().testCases().size());
    }

    @Test
    void parseJaCoCoReport() throws IOException {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <report name="test-project">
                  <sessioninfo id="session1" start="1700000000000" dump="1700000060000"/>
                  <package name="com/example">
                    <class name="com/example/Calculator" sourcefilename="Calculator.java">
                      <method name="add" desc="(II)I" line="10">
                        <counter type="INSTRUCTION" missed="0" covered="5"/>
                        <counter type="LINE" missed="0" covered="2"/>
                      </method>
                      <counter type="INSTRUCTION" missed="0" covered="5"/>
                      <counter type="LINE" missed="0" covered="2"/>
                    </class>
                    <counter type="CLASS" missed="0" covered="1"/>
                    <counter type="LINE" missed="0" covered="2"/>
                  </package>
                  <counter type="INSTRUCTION" missed="0" covered="5"/>
                  <counter type="LINE" missed="0" covered="2"/>
                </report>
                """;

        ParsedReport result = parserService.parse(toStream(xml));

        assertInstanceOf(JaCoCoReport.class, result);
        JaCoCoReport report = (JaCoCoReport) result;
        assertEquals("test-project", report.name());
        assertEquals(1, report.sessionInfos().size());
        assertEquals("session1", report.sessionInfos().getFirst().id());
        assertEquals(1, report.packages().size());
        assertEquals("com/example", report.packages().getFirst().name());
        assertEquals(1, report.packages().getFirst().classes().size());
        assertEquals("com/example/Calculator", report.packages().getFirst().classes().getFirst().name());
        assertEquals(2, report.counters().size());
    }

    @Test
    void describe_junitReport() throws IOException {
        String xml = """
                <testsuites>
                  <testsuite name="Suite1" tests="5" failures="2" errors="1" skipped="0" time="1.5">
                    <testcase name="t1" classname="S1" time="0.1"/>
                  </testsuite>
                </testsuites>
                """;

        ParsedReport report = parserService.parse(toStream(xml));
        String description = parserService.describe(report);

        assertTrue(description.contains("JUnit Report"));
        assertTrue(description.contains("5 tests"));
        assertTrue(description.contains("2 failures"));
        assertTrue(description.contains("1 errors"));
    }

    @Test
    void describe_jacocoReport() throws IOException {
        String xml = """
                <report name="my-lib">
                  <package name="com/example">
                    <counter type="LINE" missed="10" covered="90"/>
                  </package>
                  <counter type="INSTRUCTION" missed="20" covered="80"/>
                  <counter type="LINE" missed="10" covered="90"/>
                </report>
                """;

        ParsedReport report = parserService.parse(toStream(xml));
        String description = parserService.describe(report);

        assertTrue(description.contains("JaCoCo Report"));
        assertTrue(description.contains("my-lib"));
        assertTrue(description.contains("1 packages"));
        assertTrue(description.contains("90.0%"));
    }

    @Test
    void parseUnknownFormat_throwsException() {
        String xml = "<unknown><element/></unknown>";

        assertThrows(IllegalArgumentException.class,
                () -> parserService.parse(toStream(xml)));
    }

    @Test
    void parseXmlWithExternalEntity_throwsException() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE testsuite [
                    <!ENTITY xxe SYSTEM "file:///etc/passwd">
                ]>
                <testsuite name="xxe" tests="1" failures="0" errors="0" skipped="0" time="0.01">
                  <testcase name="testHello" classname="&xxe;" time="0.001"/>
                </testsuite>
                """;

        assertThrows(IllegalArgumentException.class,
                () -> parserService.parse(toStream(xml)));
    }

    private ByteArrayInputStream toStream(String xml) {
        return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
    }
}
