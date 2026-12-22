
package com.krikbuzz.krikbuzz_live.chat.moderation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(
        prefix = "app.moderation.azure",
        name = "enabled",
        havingValue = "true"
)
public class AzureContentSafetyModerationProvider
        implements AiModerationProvider {

    private static final String API_VERSION = "2024-09-01";

    private static final List<String> CATEGORIES = List.of(
            "Hate",
            "Sexual",
            "SelfHarm",
            "Violence"
    );

    private final RestClient restClient;
    private final String endpoint;
    private final String apiKey;
    private final int blockSeverity;

    public AzureContentSafetyModerationProvider(
            @Value("${app.moderation.azure.endpoint:}") String endpoint,
            @Value("${app.moderation.azure.key:}") String apiKey,
            @Value("${app.moderation.azure.block-severity:4}") int blockSeverity
    ) {

        if (endpoint == null || endpoint.isBlank()
                || apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Azure Content Safety endpoint and key are required"
            );
        }

        if (blockSeverity < 0 || blockSeverity > 6
                || blockSeverity % 2 != 0) {
            throw new IllegalArgumentException(
                    "Block severity must be 0, 2, 4 or 6"
            );
        }

        this.endpoint = endpoint.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.blockSeverity = blockSeverity;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        requestFactory.setReadTimeout(Duration.ofSeconds(5));

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public ModerationResult moderate(String text) {

        Map<String, Object> requestBody = Map.of(
                "text", text,
                "categories", CATEGORIES,
                "outputType", "FourSeverityLevels"
        );

        try {

            Map<String, Object> response = restClient.post()
                    .uri(
                            endpoint
                                    + "/contentsafety/text:analyze"
                                    + "?api-version=" + API_VERSION
                    )
                    .header("Ocp-Apim-Subscription-Key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (response == null) {
                throw new ModerationUnavailableException(
                        "Empty response from moderation provider"
                );
            }

            Object analysisObject = response.get("categoriesAnalysis");

            if (!(analysisObject instanceof List<?> analyses)) {
                throw new ModerationUnavailableException(
                        "Invalid moderation response"
                );
            }

            List<String> flaggedCategories = new ArrayList<>();

            for (Object analysis : analyses) {

                if (!(analysis instanceof Map<?, ?> categoryResult)) {
                    throw new ModerationUnavailableException(
                            "Invalid moderation category result"
                    );
                }

                Object categoryObject = categoryResult.get("category");
                Object severityObject = categoryResult.get("severity");

                if (!(categoryObject instanceof String category)
                        || !(severityObject instanceof Number severity)) {
                    throw new ModerationUnavailableException(
                            "Incomplete moderation category result"
                    );
                }

                if (severity.intValue() >= blockSeverity) {
                    flaggedCategories.add(category);
                }
            }

            return new ModerationResult(
                    flaggedCategories.isEmpty(),
                    flaggedCategories
            );

        } catch (RestClientException exception) {

            throw new ModerationUnavailableException(
                    "Azure Content Safety request failed",
                    exception
            );
        }
    }
}
