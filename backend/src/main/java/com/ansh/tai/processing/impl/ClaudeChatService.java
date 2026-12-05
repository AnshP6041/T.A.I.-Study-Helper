package com.ansh.tai.processing.impl;

import com.ansh.tai.configuration.AnthropicProperties;
import com.ansh.tai.domain.entity.ChatTurn;
import com.ansh.tai.processing.ChatModelService;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

@Service
public class ClaudeChatService implements ChatModelService {
    private final RestClient http;
    private final String model;

    public ClaudeChatService(AnthropicProperties props) {
        this.model = props.visionModel();
        this.http = RestClient.builder()
                .baseUrl("https://api.anthropic.com/v1")
                .defaultHeader("x-api-key", props.apiKey())
                .defaultHeader("anthropic-version", "2023-06-01")
                .build();
    }

    @Override
    public String complete(String system, List<ChatTurn> messages, int maxTokens) {
        Map<String, Object> body = Map.of(
                "model", model,
                "max_tokens", maxTokens,
                "system", system,
                "messages", messages);

        JsonNode res = http.post().uri("/messages").body(body).retrieve().body(JsonNode.class);
        if (res == null) throw new IllegalStateException("Empty response from Claude API");

        StringBuilder out = new StringBuilder();
        for (JsonNode block : res.path("content")) {
            if ("text".equals(block.path("type").asString(""))) out.append(block.path("text").asString(""));
        }
        return out.toString().strip();
    }
}
