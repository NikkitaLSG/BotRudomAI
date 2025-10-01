package org.example;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.Map;

@Component
public class AIService {

    @Value("${openai.api.key}")
    private String apiKey;

    private WebClient webClient;
    private final ObjectMapper objectMapper;

    public AIService() {
        this.objectMapper = new ObjectMapper();
    }

    private void initializeWebClient() {
        if (webClient == null && apiKey != null) {
            this.webClient = WebClient.builder()
                    .baseUrl("https://api.openai.com/v1")
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .build();
        }
    }
    public String enhanceInformation(String query, String searchResults) {
        initializeWebClient(); // Инициализируем WebClient

        if (webClient == null) {
            return "На основе поиска:\n\n" + searchResults +
                    "\n\n*OpenAI API ключ не настроен*";
        }
        String prompt = createPrompt(query, searchResults);

        try {
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "gpt-3.5-turbo");
            requestBody.put("messages", new Object[]{
                    Map.of("role", "system", "content", "Ты полезный ассистент, который анализирует информацию из поисковых результатов и предоставляет полный, структурированный ответ."),
                    Map.of("role", "user", "content", prompt)
            });
            requestBody.put("max_tokens", 1500);
            requestBody.put("temperature", 0.7);

            String response = webClient.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            return parseAIResponse(response);

        } catch (Exception e) {
            e.printStackTrace();
            return "На основе поиска:\n\n" + searchResults +
                    "\n\n*Примечание: ИИ-обработка временно недоступна*";
        }
    }

    private String createPrompt(String query, String searchResults) {
        return "Пользователь задал вопрос: \"" + query + "\"\n\n" +
                "Вот результаты поиска:\n" + searchResults + "\n\n" +
                "Проанализируй эти результаты и предоставь:\n" +
                "1. Краткий ответ на вопрос\n" +
                "2. Ключевые факты\n" +
                "3. Дополнительную контекстную информацию\n" +
                "4. Источники (если применимо)\n\n" +
                "Ответ должен быть структурированным и информативным.";
    }

    private String parseAIResponse(String jsonResponse) {
        try {
            JsonNode root = objectMapper.readTree(jsonResponse);
            JsonNode choices = root.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                return choices.get(0).path("message").path("content").asText();
            }
            return "Не удалось получить ответ от ИИ";
        } catch (Exception e) {
            e.printStackTrace();
            return "Ошибка при обработке ответа ИИ";
        }
    }
}