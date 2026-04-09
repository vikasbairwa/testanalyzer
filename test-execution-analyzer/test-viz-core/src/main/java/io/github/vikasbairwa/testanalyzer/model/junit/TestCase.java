package io.github.vikasbairwa.testanalyzer.model.junit;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

public record TestCase(
        @JacksonXmlProperty(isAttribute = true) String name,
        @JacksonXmlProperty(isAttribute = true) String classname,
        @JacksonXmlProperty(isAttribute = true) double time,
        TestFailure failure,
        TestError error,
        Skipped skipped
) {

    /**
     * Determines if the test case completed with no failure/error/skip marker.
     *
     * @return {@code true} when the case is considered passed
     */
    public boolean passed() {
        return failure == null && error == null && skipped == null;
    }

    /**
     * Determines whether the test case has a JUnit failure node.
     *
     * @return {@code true} when the case failed
     */
    public boolean failed() {
        return failure != null;
    }

    /**
     * Determines whether the test case has a JUnit error node.
     *
     * @return {@code true} when the case errored
     */
    public boolean errored() {
        return error != null;
    }

    /**
     * Determines whether the test case was skipped.
     *
     * @return {@code true} when skipped
     */
    public boolean wasSkipped() {
        return skipped != null;
    }
}
