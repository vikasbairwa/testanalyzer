package io.github.vikasbairwa.testanalyzer.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.vikasbairwa.testanalyzer.api.AlertNotification;
import io.github.vikasbairwa.testanalyzer.api.FlakyTestResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@Profile("!test")
public class AlertingService {

    private static final Logger log = LoggerFactory.getLogger(AlertingService.class);

    private final TrendAnalysisService trendAnalysisService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String channelName;
    private final double pssThreshold;

    public AlertingService(
            TrendAnalysisService trendAnalysisService,
            StringRedisTemplate redisTemplate,
            @Value("${testviz.alert.redis-channel:test-viz-alerts}") String channelName,
            @Value("${testviz.alert.pss-threshold:0.6}") double pssThreshold
    ) {
        this.trendAnalysisService = trendAnalysisService;
        this.redisTemplate = redisTemplate;
        this.channelName = channelName;
        this.pssThreshold = pssThreshold;
    }

    public void publishAlertsForRun(long runId) {
        log.info("Evaluating Redis alerts for runId={} with threshold={}", runId, pssThreshold);
        List<FlakyTestResponse> riskyTests = trendAnalysisService.flakyTests().stream()
                .filter(flaky -> flaky.pss() < pssThreshold)
                .toList();
        if (riskyTests.isEmpty()) {
            log.info("No high-risk flaky tests found for runId={}", runId);
            return;
        }
        riskyTests.forEach(flaky -> publishAlert(flaky, new HighRiskAlert(pssThreshold)));
    }

    private void publishAlert(FlakyTestResponse flaky, AlertType alertType) {
        String message = switch (alertType) {
            case HighRiskAlert(var threshold) -> "High Risk: %s stability dropped to %.2f (threshold %.2f)!"
                    .formatted(flaky.testName(), flaky.pss(), threshold);
            case InfoAlert(var infoMessage) -> infoMessage;
        };
        AlertNotification notification = new AlertNotification(
                flaky.testName(),
                flaky.pss(),
                message,
                Instant.now().toString()
        );
        try {
            String payload = objectMapper.writeValueAsString(notification);
            redisTemplate.convertAndSend(channelName, payload);
            log.info("Published Redis alert for {} with pss={}", flaky.testName(), flaky.pss());
        } catch (JsonProcessingException ex) {
            log.warn("Unable to serialize alert payload: {}", ex.getMessage());
        } catch (RuntimeException ex) {
            log.warn("Unable to publish Redis alert: {}", ex.getMessage());
        }
    }

    private sealed interface AlertType permits HighRiskAlert, InfoAlert {
    }

    private record HighRiskAlert(double threshold) implements AlertType {
    }

    private record InfoAlert(String message) implements AlertType {
    }
}
