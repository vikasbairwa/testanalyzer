package io.github.vikasbairwa.testanalyzer.repository;

import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TestRunRepository extends JpaRepository<TestRun, Long> {

    List<TestRun> findAllByOrderByUploadedAtDesc();

    @EntityGraph(attributePaths = "coverageMetrics")
    List<TestRun> findAllByOrderByUploadedAtAsc();

    @EntityGraph(attributePaths = "coverageMetrics")
    List<TestRun> findTop20ByOrderByUploadedAtDesc();

    @EntityGraph(attributePaths = "testCaseResults")
    List<TestRun> findTop5ByOrderByUploadedAtDesc();

    @Override
    @EntityGraph(attributePaths = {"coverageMetrics", "testCaseResults"})
    Optional<TestRun> findById(Long id);
}
