package io.github.vikasbairwa.testanalyzer.repository;

import io.github.vikasbairwa.testanalyzer.entity.CoverageMetric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CoverageMetricRepository extends JpaRepository<CoverageMetric, Long> {

    List<CoverageMetric> findByTestRunId(Long testRunId);
}
