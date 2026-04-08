package io.github.vikasbairwa.testanalyzer.service;

import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.mapper.ReportMapper;
import io.github.vikasbairwa.testanalyzer.repository.TestRunRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.StructuredTaskScope;

@Service
public class ReportProcessingService {

    private static final Logger log = LoggerFactory.getLogger(ReportProcessingService.class);

    private final ReportParserService reportParserService;
    private final ReportMapper reportMapper;
    private final TestRunRepository testRunRepository;
    private final TrendAnalysisService trendAnalysisService;
    private final ObjectProvider<AlertingService> alertingServiceProvider;

    public ReportProcessingService(
            ReportParserService reportParserService,
            ReportMapper reportMapper,
            TestRunRepository testRunRepository,
            TrendAnalysisService trendAnalysisService,
            ObjectProvider<AlertingService> alertingServiceProvider
    ) {
        this.reportParserService = reportParserService;
        this.reportMapper = reportMapper;
        this.testRunRepository = testRunRepository;
        this.trendAnalysisService = trendAnalysisService;
        this.alertingServiceProvider = alertingServiceProvider;
    }

    public TestRun processAndPersist(MultipartFile file) throws IOException {
        long startedAt = System.currentTimeMillis();
        Thread currentThread = Thread.currentThread();
        log.info(
                "Structured upload started | thread={} | filename={} | sizeBytes={}",
                currentThread,
                file.getOriginalFilename(),
                file.getSize()
        );

        try {
            byte[] bytes = file.getBytes();
            var parsedReport = reportParserService.parse(new ByteArrayInputStream(bytes));
            TestRun run = reportMapper.toTestRun(parsedReport);

            try (var scope = StructuredTaskScope.<Object, Void>open(
                    StructuredTaskScope.Joiner.awaitAllSuccessfulOrThrow()
            )) {
                CompletableFuture<TestRun> savedRunFuture = new CompletableFuture<>();

                var pssTask = scope.fork(trendAnalysisService::projectPss);
                var saveTask = scope.fork(() -> {
                    try {
                        TestRun saved = testRunRepository.saveAndFlush(run);
                        savedRunFuture.complete(saved);
                        return saved;
                    } catch (RuntimeException ex) {
                        savedRunFuture.completeExceptionally(ex);
                        throw ex;
                    }
                });
                scope.fork(() -> {
                    TestRun savedRun = savedRunFuture.join();
                    AlertingService alertingService = alertingServiceProvider.getIfAvailable();
                    if (alertingService != null) {
                        alertingService.publishAlertsForRun(savedRun.getId());
                    } else {
                        log.debug("Alerting service unavailable for active profile; skipping Redis publish");
                    }
                    return null;
                });

                scope.join();

                TestRun savedRun = saveTask.get();
                double pssPreview = pssTask.get();
                long elapsedMs = System.currentTimeMillis() - startedAt;
                log.info(
                        "Structured upload finished | thread={} | runId={} | reportName={} | pssPreview={} | elapsedMs={}",
                        currentThread,
                        savedRun.getId(),
                        savedRun.getReportName(),
                        String.format("%.2f", pssPreview),
                        elapsedMs
                );
                return savedRun;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("Upload interrupted", ex);
            } catch (RuntimeException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new IOException("Upload failed during structured processing", ex);
            }
        } catch (IOException | RuntimeException ex) {
            long elapsedMs = System.currentTimeMillis() - startedAt;
            log.warn(
                    "Structured upload failed | thread={} | filename={} | elapsedMs={} | reason={}",
                    currentThread,
                    file.getOriginalFilename(),
                    elapsedMs,
                    ex.getMessage()
            );
            throw ex;
        }
    }
}
