package io.github.vikasbairwa.testanalyzer.service;

import io.github.vikasbairwa.testanalyzer.entity.TestRun;
import io.github.vikasbairwa.testanalyzer.mapper.ReportMapper;
import io.github.vikasbairwa.testanalyzer.repository.TestRunRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

@Service
public class TestReportService {

    private static final Logger log = LoggerFactory.getLogger(TestReportService.class);

    private final ReportParserService reportParserService;
    private final ReportMapper reportMapper;
    private final TestRunRepository testRunRepository;
    private final ApplicationEventPublisher eventPublisher;

    public TestReportService(
            ReportParserService reportParserService,
            ReportMapper reportMapper,
            TestRunRepository testRunRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.reportParserService = reportParserService;
        this.reportMapper = reportMapper;
        this.testRunRepository = testRunRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * This method performs blocking I/O (multipart stream + XML parsing) and DB writes.
     * With spring.threads.virtual.enabled=true, Spring MVC runs this on virtual threads.
     */
    @Transactional
    public TestRun uploadAndPersist(MultipartFile file) throws IOException {
        long startedAt = System.currentTimeMillis();
        Thread currentThread = Thread.currentThread();
        log.info(
                "Upload processing started | thread={} | filename={} | sizeBytes={}",
                currentThread,
                file.getOriginalFilename(),
                file.getSize()
        );

        try (InputStream inputStream = file.getInputStream()) {
            var parsedReport = reportParserService.parse(inputStream);
            var run = reportMapper.toTestRun(parsedReport);
            var savedRun = testRunRepository.save(run);
            eventPublisher.publishEvent(new TestRunStoredEvent(savedRun.getId()));

            long elapsedMs = System.currentTimeMillis() - startedAt;
            log.info(
                    "Upload processing finished | thread={} | runId={} | reportName={} | elapsedMs={}",
                    currentThread,
                    savedRun.getId(),
                    savedRun.getReportName(),
                    elapsedMs
            );
            return savedRun;
        } catch (IOException | RuntimeException ex) {
            long elapsedMs = System.currentTimeMillis() - startedAt;
            log.warn(
                    "Upload processing failed | thread={} | filename={} | elapsedMs={} | reason={}",
                    currentThread,
                    file.getOriginalFilename(),
                    elapsedMs,
                    ex.getMessage()
            );
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public Optional<TestRun> latestRun() {
        var runsByUploadTimeAsc = testRunRepository.findAllByOrderByUploadedAtAsc();
        if (runsByUploadTimeAsc.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(runsByUploadTimeAsc.reversed().getFirst());
    }
}
