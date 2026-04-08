package io.github.vikasbairwa.testanalyzer.repository;

import io.github.vikasbairwa.testanalyzer.entity.TestCaseResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TestCaseResultRepository extends JpaRepository<TestCaseResult, Long> {

    List<TestCaseResult> findByTestRunId(Long testRunId);

    List<TestCaseResult> findByNameAndClassName(String name, String className);
}
