package io.github.vikasbairwa.testanalyzer.config;

import io.github.vikasbairwa.testanalyzer.service.ReportParserService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public ReportParserService reportParserService() {
        return new ReportParserService();
    }
}
