package io.github.vikasbairwa.testanalyzer.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.vikasbairwa.testanalyzer.api.AlertNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class NotificationBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(NotificationBroadcaster.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Set<SseEmitter> emitters = ConcurrentHashMap.newKeySet();

    public SseEmitter connect() {
        SseEmitter emitter = new SseEmitter(0L);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(ignored -> emitters.remove(emitter));
        emitters.add(emitter);
        log.info("SSE client connected. activeEmitters={}", emitters.size());
        return emitter;
    }

    public void handleMessage(String rawMessage) {
        try {
            AlertNotification alert = objectMapper.readValue(rawMessage, AlertNotification.class);
            broadcast(alert);
        } catch (IOException ex) {
            log.warn("Ignoring malformed alert payload from Redis: {}", ex.getMessage());
        }
    }

    private void broadcast(AlertNotification alert) {
        emitters.removeIf(emitter -> {
            try {
                emitter.send(SseEmitter.event().name("alert").data(alert));
                return false;
            } catch (IOException sendFailure) {
                return true;
            }
        });
        log.info("Broadcasted alert '{}' to {} active SSE clients", alert.testName(), emitters.size());
    }
}
