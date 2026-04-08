package io.github.vikasbairwa.testanalyzer.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Component
public class UploadRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(UploadRateLimitFilter.class);
    private static final String API_KEY_HEADER = "X-API-KEY";
    private static final String UPLOAD_PATH = "/api/reports/upload";

    private final StringRedisTemplate redisTemplate;
    private final int maxUploadsPerMinute;

    public UploadRateLimitFilter(
            StringRedisTemplate redisTemplate,
            @Value("${testviz.rate-limit.uploads-per-minute:5}") int maxUploadsPerMinute
    ) {
        this.redisTemplate = redisTemplate;
        this.maxUploadsPerMinute = maxUploadsPerMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!HttpMethod.POST.matches(request.getMethod()) || !request.getRequestURI().startsWith(UPLOAD_PATH)) {
            filterChain.doFilter(request, response);
            return;
        }

        String apiKey = Objects.toString(request.getHeader(API_KEY_HEADER), "anonymous");
        long epochMinute = Instant.now().getEpochSecond() / 60;
        String redisKey = "testviz:rate:upload:%s:%d".formatted(apiKey, epochMinute);

        try {
            Long count = redisTemplate.opsForValue().increment(redisKey);
            if (count != null && count == 1L) {
                redisTemplate.expire(redisKey, Duration.ofSeconds(70));
            }
            if (count != null && count > maxUploadsPerMinute) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"Too Many Requests: upload limit exceeded\"}");
                return;
            }
        } catch (RuntimeException ex) {
            log.warn("Redis rate limit check failed, allowing request: {}", ex.getMessage());
        }

        filterChain.doFilter(request, response);
    }
}
