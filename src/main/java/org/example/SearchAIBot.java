package org.example;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.ParseMode;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

@Component
public class SearchAIBot extends TelegramLongPollingBot {

    private final WebSearchService webSearchService;
    private final AIService aiService;

    @Autowired
    public SearchAIBot(@Value("${telegram.bot.token}") String botToken,
                       WebSearchService webSearchService,
                       AIService aiService) {
        super(botToken);
        this.webSearchService = webSearchService;
        this.aiService = aiService;
    }

    @Override
    public String getBotUsername() {
        return "RudomTestBot";
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            Message message = update.getMessage();
            String messageText = message.getText();
            Long chatId = message.getChatId();

            if (messageText.equals("/start")) {
                sendWelcomeMessage(chatId);
                return;
            }

            sendTypingAction(chatId);

            processUserRequest(chatId, messageText);
        }
    }

    private void sendWelcomeMessage(Long chatId) {
        String welcomeText = """
            🤖 *Добро пожаловать в бота самой лучшей строительной компании*
            
            *Начните с любого вопроса!*""";

        sendMessage(chatId, welcomeText);
    }

    private void processUserRequest(Long chatId, String query) {
        try {
            sendMessage(chatId, "🔍 *Ищу информацию...*");


            String searchResults = webSearchService.search(query); //Поиск в Инете

            sendMessage(chatId, "🤖 *Анализирую и обрабатываю...*");
            String enhancedResponse = aiService.enhanceInformation(query, searchResults); // Обработка через ИИ
            sendFormattedResponse(chatId, enhancedResponse); // Отправка ответа обратно

        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ Произошла ошибка при обработке запроса. Попробуйте позже.");
        }
    }

    private void sendTypingAction(Long chatId) {
        try {
            SendChatAction action = SendChatAction.builder()
                    .chatId(chatId.toString())
                    .action("typing")
                    .build();
            execute(action);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendFormattedResponse(Long chatId, String text) {
        SendMessage message = SendMessage.builder()
                .chatId(chatId.toString())
                .text(truncateText(text, 4096))
                .parseMode(ParseMode.MARKDOWN)
                .build();

        try {
            execute(message);
        } catch (TelegramApiException e) {
            message.setParseMode(null);
            try {
                execute(message);
            } catch (TelegramApiException ex) {
                ex.printStackTrace();
            }
        }
    }

    private void sendMessage(Long chatId, String text) {
        SendMessage message = SendMessage.builder()
                .chatId(chatId.toString())
                .text(truncateText(text, 4096))
                .parseMode(ParseMode.MARKDOWN)
                .build();

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private String truncateText(String text, int maxLength) {
        if (text == null) return "";
        return text.length() > maxLength ? text.substring(0, maxLength - 3) + "..." : text;
    }
}