package org.example;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.Voice;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

@Component
public class SearchAIBot extends TelegramLongPollingBot {

    private final WebSearchService webSearchService;
    private final AIService aiService;
    private final SpeechToTextService speechToTextService;

    @Value("${telegram.bot.token}")
    private String botToken;

    @Autowired
    public SearchAIBot(@Value("${telegram.bot.token}") String botToken,
                       WebSearchService webSearchService,
                       AIService aiService,
                       SpeechToTextService speechToTextService) {
        super(botToken);
        this.webSearchService = webSearchService;
        this.aiService = aiService;
        this.speechToTextService = speechToTextService;
        this.botToken = botToken;
    }

    @Override
    public String getBotUsername() {
        return "RudomTestBot";
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage()) {
            Message message = update.getMessage();
            Long chatId = message.getChatId();

            if (message.hasText()) {
                handleTextMessage(chatId, message.getText());
            } else if (message.hasVoice()) {
                handleVoiceMessage(chatId, message.getVoice());
            }
        }
    }

    private void handleTextMessage(Long chatId, String text) {
        if (text.equals("/start")) {
            sendWelcomeMessage(chatId);
            return;
        }

        processUserRequest(chatId, text);
    }

    private void handleVoiceMessage(Long chatId, Voice voice) {
        try {
            sendMessage(chatId, "🎤 *Распознаю голосовое сообщение...*");

            // Получаем информацию о файле
            String fileId = voice.getFileId();
            GetFile getFile = new GetFile();
            getFile.setFileId(fileId);

            String filePath = execute(getFile).getFilePath();
            String fileUrl = "https://api.telegram.org/file/bot" + botToken + "/" + filePath;

            // Распознаем голос в текст
            String transcribedText = speechToTextService.transcribeVoiceMessage(
                    "https://api.telegram.org/bot" + botToken + "/getFile?file_id=" + fileId,
                    fileId
            );

            if (transcribedText != null && !transcribedText.trim().isEmpty()) {
                sendMessage(chatId, "📝 *Распознанный текст:* " + transcribedText);
                processUserRequest(chatId, transcribedText);
            } else {
                sendMessage(chatId, "❌ *Не удалось распознать голосовое сообщение.*\nПопробуйте говорить четче или отправьте текстовый запрос.");
            }

        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ *Ошибка при обработке голосового сообщения.*\nПопробуйте отправить текстовый запрос.");
        }
    }

    private void sendWelcomeMessage(Long chatId) {
        String welcomeText = """
            🤖 *Добро пожаловать в AI Search Bot!*
            
            Я могу помочь вам найти информацию в интернете и предоставить структурированный ответ.
            
            *Поддерживаются:*
            📝 Текстовые запросы
            🎤 Голосовые сообщения
            
            *Просто напишите или наговорите ваш вопрос*, и я:
            🔍 Найду актуальную информацию
            🤖 Проанализирую и структурирую её
            📊 Предоставлю понятный ответ
            
            *Примеры запросов:*
            • "Новости искусственного интеллекта"
            • "Рецепт пасты карбонара" 
            • "Курс доллара на сегодня"
            • "Лучшие фильмы 2024 года"
            
            *Начните с любого вопроса!*""";

        sendMessage(chatId, welcomeText);
    }

    private void processUserRequest(Long chatId, String query) {
        try {
            sendMessage(chatId, "🔍 *Ищу информацию...*");

            // Шаг 1: Поиск информации в интернете
            String searchResults = webSearchService.search(query);

            sendMessage(chatId, "🤖 *Анализирую и обрабатываю...*");

            // Шаг 2: Обработка и дополнение информации ИИ
            String enhancedResponse = aiService.enhanceInformation(query, searchResults);

            // Шаг 3: Отправка ответа пользователю
            sendMessage(chatId, enhancedResponse);

        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ Произошла ошибка при обработке запроса. Попробуйте позже.");
        }
    }

    private void sendMessage(Long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(chatId.toString());
        message.setText(truncateText(text, 4096));
        message.setParseMode("Markdown");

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