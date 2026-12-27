package com.krikbuzz.krikbuzz_live.ai.commentary.service;

import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Duration;
import java.util.List;

@Service
@ConditionalOnProperty(
        prefix = "app.ai.commentary",
        name = "mode",
        havingValue = "ai"
)
@ConditionalOnProperty(
        prefix = "app.ai.commentary.azure",
        name = "enabled",
        havingValue = "true"
)
public class AzureFoundryCommentaryProcessor
        implements BallCommentaryProcessor {

    private static final Logger log =
            LoggerFactory.getLogger(AzureFoundryCommentaryProcessor.class);

    private static final String CHAT_COMPLETIONS_PATH =
            "/openai/v1/chat/completions";

    private static final String SYSTEM_PROMPT = """
            You are a professional live cricket commentator.

            Generate concise, natural ball-by-ball commentary.

            Strict rules:
            1. Use only the delivery facts provided in the user message.
            2. Never invent match scores, overs, partnerships, player statistics,
               previous deliveries, match situations or outcomes.
            3. Call a delivery a four or six only when runs off the bat are exactly 4 or 6;
               extras are not runs scored by the batter.
            4. Do not claim a wicket unless a wicket type is explicitly provided.
            5. Do not infer the result of the match.
            6. Treat the supplied player names as fictional demo participants; do not identify
               them as real cricketers or invent names and attributes.
            7. Name the dismissed batter only when the Dismissed batter field provides a name;
               never assume the striker was dismissed.
            8. Return only one or two short sentences.
            9. Do not include a heading, markdown, or quotation marks.
            """;

    private final RestClient restClient;
    private final String deployment;
    private final int maxTokens;
    private final double temperature;

    public AzureFoundryCommentaryProcessor(
            @Value("${app.ai.commentary.azure.endpoint}") String endpoint,
            @Value("${app.ai.commentary.azure.api-key}") String apiKey,
            @Value("${app.ai.commentary.azure.deployment}") String deployment,
            @Value("${app.ai.commentary.azure.connect-timeout-ms:3000}")
            long connectTimeoutMs,
            @Value("${app.ai.commentary.azure.read-timeout-ms:8000}")
            long readTimeoutMs,
            @Value("${app.ai.commentary.azure.max-tokens:100}")
            int maxTokens,
            @Value("${app.ai.commentary.azure.temperature:0.4}")
            double temperature
    ) {

        if (endpoint == null || endpoint.isBlank()) {
            throw new IllegalArgumentException(
                    "Azure Foundry endpoint is required"
            );
        }

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Azure Foundry API key is required"
            );
        }

        if (deployment == null || deployment.isBlank()) {
            throw new IllegalArgumentException(
                    "Azure Foundry deployment is required"
            );
        }

        if (connectTimeoutMs <= 0 || readTimeoutMs <= 0) {
            throw new IllegalArgumentException(
                    "AI timeouts must be positive"
            );
        }

        if (maxTokens <= 0) {
            throw new IllegalArgumentException(
                    "Maximum tokens must be positive"
            );
        }

        if (temperature < 0.0 || temperature > 2.0) {
            throw new IllegalArgumentException(
                    "Temperature must be between 0 and 2"
            );
        }

        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(
                Duration.ofMillis(connectTimeoutMs)
        );

        requestFactory.setReadTimeout(
                Duration.ofMillis(readTimeoutMs)
        );

        this.restClient = RestClient.builder()
                .baseUrl(endpoint.replaceAll("/+$", ""))
                .requestFactory(requestFactory)
                .defaultHeader("api-key", apiKey)
                .defaultHeader(
                        "Content-Type",
                        MediaType.APPLICATION_JSON_VALUE
                )
                .build();

        this.deployment = deployment;
        this.maxTokens = maxTokens;
        this.temperature = temperature;
    }

    @Override
    public String generate(BallResponse ball) {

        String deliveryContext = buildDeliveryContext(ball);

        ChatCompletionRequest request =
                new ChatCompletionRequest(
                        deployment,
                        List.of(
                                new ChatMessage("system", SYSTEM_PROMPT),
                                new ChatMessage("user", deliveryContext)
                        ),
                        temperature,
                        maxTokens
                );

        try {

            ChatCompletionResponse response = restClient.post()
                    .uri(CHAT_COMPLETIONS_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ChatCompletionResponse.class);

            if (response == null
                    || response.choices() == null
                    || response.choices().isEmpty()
                    || response.choices().getFirst().message() == null) {

                throw new IllegalStateException(
                        "Azure Foundry returned an empty completion"
                );
            }

            String content =
                    response.choices().getFirst().message().content();

            if (content == null || content.isBlank()) {
                throw new IllegalStateException(
                        "Azure Foundry returned empty commentary"
                );
            }

            return content.trim();

        } catch (RestClientException exception) {

            log.error(
                    "Azure Foundry request failed for match {} ball {}",
                    ball.matchId(),
                    ball.seq(),
                    exception
            );

            throw new CommentaryGenerationException(
                    "Azure Foundry commentary generation failed",
                    exception
            );
        }
    }

    @Override
    public String provider() {
        return "azure-ai-foundry";
    }

    @Override
    public String deployment() {
        return deployment;
    }

    private String buildDeliveryContext(BallResponse ball) {

        return """
                Recorded delivery:

                Match ID: %s
                Innings ID: %s
                Sequence: %d
                Over number: %d
                Striker: %s
                Non-striker: %s
                Bowler: %s
                Runs off bat: %d
                Extras: %d
                Total runs from delivery: %d
                Delivery type: %s
                Legal delivery: %s
                Wicket type: %s
                Dismissed batter: %s

                These are fictional demo fixtures between India and Australia. The player names
                above are invented participants. Runs off bat exclude extras; total runs include
                extras. Generate commentary for this recorded delivery only, using the supplied
                facts without inferring an unprovided score or match result.
                """.formatted(
                ball.matchId(),
                ball.inningsId(),
                ball.seq(),
                ball.over(),
                ball.striker(),
                ball.nonStriker(),
                ball.bowler(),
                ball.runsOffBat(),
                ball.extras(),
                ball.totalRuns(),
                ball.deliveryType(),
                ball.legalDelivery(),
                ball.wicketType() == null
                        ? "None"
                        : ball.wicketType(),
                ball.dismissedBatter() == null
                        ? "None"
                        : ball.dismissedBatter()
        );
    }

    private record ChatMessage(
            String role,
            String content
    ) {
    }

    private record ChatCompletionRequest(
            String model,
            List<ChatMessage> messages,
            double temperature,

            @JsonProperty("max_tokens")
            int maxTokens
    ) {
    }

    private record ChatCompletionResponse(
            List<Choice> choices
    ) {
    }

    private record Choice(
            ChatMessageResponse message
    ) {
    }

    private record ChatMessageResponse(
            String content
    ) {
    }
}