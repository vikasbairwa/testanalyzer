package io.github.vikasbairwa.testanalyzer.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String API_KEY_SCHEME = "ApiKeyAuth";

    @Bean
    OpenAPI testVizOpenApi() {
        String description = """
                API contract for TestViz Engine.

                Security:
                - All POST and PUT endpoints require `X-API-KEY`.
                - Key is provided through `TESTVIZ_API_KEY` environment variable.

                Rate limits:
                - `POST /api/reports/upload` is limited to 5 requests/minute per API key.
                - Exceeding this limit returns HTTP 429.

                PSS (Project Stability Score) algorithm:
                - Evaluate last 5 runs.
                - Convert statuses into PASS/FAIL sequence per test.
                - Count status flips and compute PSS = 1 - (flips / (n-1)).
                - Gate checks compare PSS and master LINE coverage against thresholds.
                """;

        return new OpenAPI()
                .info(new Info()
                        .title("TestViz API")
                        .version("v1")
                        .description(description))
                .components(new Components()
                        .addSecuritySchemes(API_KEY_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-API-KEY")))
                .addSecurityItem(new SecurityRequirement().addList(API_KEY_SCHEME));
    }
}
