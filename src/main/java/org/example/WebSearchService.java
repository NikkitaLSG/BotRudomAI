package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class WebSearchService {

    @Value("${google.api.key}")
    private String apiKey;

    @Value("${google.search.engine.id}")
    private String searchEngineId;

    private WebClient webClient;
    private final ObjectMapper objectMapper;

    public WebSearchService() {
        this.objectMapper = new ObjectMapper();
        this.webClient = WebClient.builder()
                .baseUrl("https://www.googleapis.com/customsearch/v1")
                .build();
    }

    public String search(String query) {
        // Проверяем наличие API ключей
        if (apiKey == null || apiKey.isEmpty() || searchEngineId == null || searchEngineId.isEmpty()) {
            return "🔍 *Режим демонстрации*\n\nПоиск временно недоступен. Для включения полноценного поиска настройте Google Search API ключи.\n\n*Ваш запрос:* " + query;
        }

        try {
            String response = webClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .queryParam("key", apiKey)
                            .queryParam("cx", searchEngineId)
                            .queryParam("q", query)
                            .queryParam("num", 3) // Уменьшим количество для демо
                            .build())
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            return parseSearchResults(response);

        } catch (Exception e) {
            e.printStackTrace();
            return "⚠️ *Временные результаты поиска*\n\nИз-за ограничений API поиск временно работает в демо-режиме.\n\n*Запрос:* " + query + "\n\n*Пример найденной информации:*\nВ реальной реализации здесь будут результаты из Google Search API";
        }
    }

    private String parseSearchResults(String jsonResponse) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(jsonResponse);
            JsonNode items = root.path("items");

            if (!items.isArray() || items.size() == 0) {
                return "По вашему запросу ничего не найдено.";
            }

            StringBuilder results = new StringBuilder();
            results.append("🔍 *Результаты поиска:*\n\n");

            for (JsonNode item : items) {
                String title = item.path("title").asText();
                String snippet = item.path("snippet").asText();
                String link = item.path("link").asText();

                results.append("📌 **").append(title).append("**\n")
                        .append("📝 ").append(snippet).append("\n")
                        .append("🔗 ").append(link).append("\n\n");
            }

            return results.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return "Не удалось обработать результаты поиска";
        }
    }
}