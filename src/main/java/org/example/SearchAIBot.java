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
    private final BookSearchService bookSearchService;
    private final ConversationAnalysisService conversationAnalysisService;

    @Value("${telegram.bot.token}")
    private String botToken;

    @Autowired
    public SearchAIBot(@Value("${telegram.bot.token}") String botToken,
                       WebSearchService webSearchService,
                       AIService aiService,
                       SpeechToTextService speechToTextService,
                       BookSearchService bookSearchService,
                       ConversationAnalysisService conversationAnalysisService) {
        super(botToken);
        this.webSearchService = webSearchService;
        this.aiService = aiService;
        this.speechToTextService = speechToTextService;
        this.bookSearchService = bookSearchService;
        this.conversationAnalysisService = conversationAnalysisService;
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
        } else if (text.equals("/books")) {
            showBooksInfo(chatId);
            return;
        } else if (text.startsWith("/search_books ")) {
            String query = text.substring("/search_books ".length()).trim();
            searchInBooks(chatId, query);
            return;
        } else if (text.equals("/reload_books")) {
            reloadBooks(chatId);
            return;
        } else if (text.equals("/conversations")) {
            showConversationsList(chatId);
            return;
        } else if (text.startsWith("/analyze_conversation ")) {
            String fileName = text.substring("/analyze_conversation ".length()).trim();
            analyzeConversation(chatId, fileName);
            return;
        } else if (text.equals("/help")) {
            sendHelpMessage(chatId);
            return;
        }

        processUserRequest(chatId, text);
    }

    private void handleVoiceMessage(Long chatId, Voice voice) {
        try {
            sendMessage(chatId, "🎤 *Распознаю голосовое сообщение...*");

            String fileId = voice.getFileId();
            GetFile getFile = new GetFile();
            getFile.setFileId(fileId);

            String filePath = execute(getFile).getFilePath();
            String fileUrl = "https://api.telegram.org/file/bot" + botToken + "/" + filePath;

            String transcribedText = speechToTextService.transcribeVoiceMessage(
                    "https://api.telegram.org/bot" + botToken + "/getFile?file_id=" + fileId,
                    fileId
            );

            if (transcribedText != null && !transcribedText.trim().isEmpty()) {
                sendMessage(chatId, "📝 *Распознанный текст:* " + transcribedText);

                // Обработка голосовых команд
                if (transcribedText.trim().equalsIgnoreCase("книги")) {
                    showBooksInfo(chatId);
                } else if (transcribedText.trim().toLowerCase().startsWith("поиск в книгах")) {
                    String query = transcribedText.substring("поиск в книгах".length()).trim();
                    searchInBooks(chatId, query);
                } else if (transcribedText.trim().equalsIgnoreCase("перезагрузить книги")) {
                    reloadBooks(chatId);
                } else if (transcribedText.trim().equalsIgnoreCase("разговоры")) {
                    showConversationsList(chatId);
                } else if (transcribedText.trim().toLowerCase().startsWith("анализ разговора")) {
                    String fileName = transcribedText.substring("анализ разговора".length()).trim();
                    analyzeConversation(chatId, fileName);
                } else {
                    processUserRequest(chatId, transcribedText);
                }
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
            *Добро пожаловать в RUDOM Assistant Bot!*
            
            *Доступные команды:*
            🔍 *Поиск в интернете + ИИ-анализ*
            • Просто напишите любой вопрос
            • Или отправьте голосовое сообщение

            📚 *Работа с книгами*
            • `/books` - показать загруженные книги
            • `/search_books [запрос]` - поиск по локальным книгам
            • `/reload_books` - перезагрузить книги из папки

            📊 *Анализ разговоров*
            • `/conversations` - список файлов разговоров
            • `/analyze_conversation [имя_файла]` - анализ разговора менеджера

            ℹ️ *Справка*
            • `/help` - показать справку по командам

            🎤 *Голосовые команды*
            • "книги" - показать книги
            • "поиск в книгах [запрос]" - поиск по книгам
            • "разговоры" - список разговоров
            • "анализ разговора [файл]" - анализ разговора

            *Начните с любого вопроса или команды!*""";

        sendMessage(chatId, welcomeText);
    }

    private void sendHelpMessage(Long chatId) {
        String helpText = """
            *📋 Справка по командам*
            
            *Основные команды:*
            `/start` - начать работу с ботом
            `/help` - показать эту справку

            *Поиск в интернете:*
            Просто отправьте текстовое или голосовое сообщение с вопросом

            *Работа с книгами:*
            `/books` - список загруженных книг
            `/search_books [текст]` - поиск по книгам
            `/reload_books` - обновить список книг

            *Анализ разговоров:*
            `/conversations` - список файлов разговоров
            `/analyze_conversation имя_файла` - анализ разговора менеджера

            *Примеры:*
            `/search_books Java программирование`
            `/analyze_conversation разговор1.txt`
            `Как работает искусственный интеллект?`

            *Директории:*
            • Книги: `./books/` (PDF, TXT)
            • Разговоры: `./conversations/` (TXT, PDF, WAV, MP3, OGG)""";

        sendMessage(chatId, helpText);
    }

    private void showBooksInfo(Long chatId) {
        try {
            String booksInfo = bookSearchService.getBooksInfo();
            sendMessage(chatId, booksInfo);
        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ *Ошибка при получении информации о книгах*");
        }
    }

    private void searchInBooks(Long chatId, String query) {
        if (query.isEmpty()) {
            sendMessage(chatId, "❌ *Использование:* `/search_books [запрос]`\n\nПример: `/search_books программирование`");
            return;
        }

        try {
            sendMessage(chatId, "📚 *Ищу в книгах...*");
            String bookResults = bookSearchService.searchInBooks(query);
            sendMessage(chatId, bookResults);
        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ *Ошибка поиска по книгам*");
        }
    }

    private void reloadBooks(Long chatId) {
        try {
            sendMessage(chatId, "🔄 *Перезагружаю книги...*");
            bookSearchService.loadBooks();
            String booksInfo = bookSearchService.getBooksInfo();
            sendMessage(chatId, "✅ *Книги перезагружены*\n\n" + booksInfo);
        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ *Ошибка при перезагрузке книг*");
        }
    }

    private void showConversationsList(Long chatId) {
        try {
            sendMessage(chatId, "📁 *Получаю список разговоров...*");
            String conversationsList = conversationAnalysisService.getConversationsList();
            sendMessage(chatId, conversationsList);
        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ *Ошибка при получении списка разговоров*");
        }
    }

    private void analyzeConversation(Long chatId, String fileName) {
        if (fileName.isEmpty()) {
            sendMessage(chatId, "❌ *Использование:* `/analyze_conversation [имя_файла]`\n\nПример: `/analyze_conversation разговор1.txt`");
            return;
        }

        try {
            sendMessage(chatId, "📊 *Анализирую разговор...*");
            String analysisResult = conversationAnalysisService.analyzeConversationFile(fileName);
            sendMessage(chatId, analysisResult);
        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ *Ошибка анализа разговора*");
        }
    }

    private void processUserRequest(Long chatId, String query) {
        try {
            sendMessage(chatId, "🔍 *Ищу информацию в интернете...*");
            String searchResults = webSearchService.search(query);

            sendMessage(chatId, "🤖 *Анализирую и обрабатываю...*");
            String enhancedResponse = aiService.enhanceInformation(query, searchResults);

            sendMessage(chatId, enhancedResponse);

        } catch (Exception e) {
            e.printStackTrace();
            sendMessage(chatId, "❌ *Произошла ошибка при обработке запроса. Попробуйте позже.*");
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