package org.example;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Service
public class ConversationAnalysisService {

    private final Path conversationsDirectory = Paths.get("conversations");

    @Autowired
    private AIService aiService;

    @Autowired
    private SpeechToTextService speechToTextService;

    public ConversationAnalysisService() {
        createConversationsDirectory();
    }

    private void createConversationsDirectory() {
        try {
            if (!Files.exists(conversationsDirectory)) {
                Files.createDirectories(conversationsDirectory);
                System.out.println("📁 Создана директория для разговоров: " + conversationsDirectory.toAbsolutePath());
            }
        } catch (Exception e) {
            System.err.println("❌ Ошибка создания директории разговоров: " + e.getMessage());
        }
    }

    public String analyzeConversationFile(String fileName) {
        try {
            Path filePath = conversationsDirectory.resolve(fileName);

            if (!Files.exists(filePath)) {
                return "❌ *Файл не найден*\n\nФайл `" + fileName + "` не существует в директории разговоров.";
            }

            String fileExtension = getFileExtension(fileName).toLowerCase();
            String transcribedText = "";

            // Обработка разных типов файлов
            switch (fileExtension) {
                case "txt":
                    transcribedText = Files.readString(filePath);
                    break;
                case "pdf":
                    transcribedText = extractTextFromPdf(filePath);
                    break;
                case "wav":
                case "mp3":
                case "ogg":
                    transcribedText = transcribeAudioFile(filePath);
                    break;
                default:
                    return "❌ *Неподдерживаемый формат*\n\nФормат `" + fileExtension + "` не поддерживается.\n" +
                            "Поддерживаемые форматы: TXT, PDF, WAV, MP3, OGG";
            }

            if (transcribedText == null || transcribedText.trim().isEmpty()) {
                return "❌ *Не удалось извлечь текст*\n\nНе удалось извлечь текст из файла `" + fileName + "`";
            }

            // Анализируем текст с помощью AI
            return analyzeConversationWithAI(transcribedText, fileName);

        } catch (Exception e) {
            e.printStackTrace();
            return "❌ *Ошибка анализа файла*\n\nПроизошла ошибка при анализе файла: " + e.getMessage();
        }
    }

    private String extractTextFromPdf(Path pdfPath) {
        try {
            // Используем тот же метод, что и в BookSearchService
            org.apache.pdfbox.pdmodel.PDDocument document = org.apache.pdfbox.pdmodel.PDDocument.load(pdfPath.toFile());
            org.apache.pdfbox.text.PDFTextStripper stripper = new org.apache.pdfbox.text.PDFTextStripper();
            String text = stripper.getText(document);
            document.close();
            return text;
        } catch (Exception e) {
            System.err.println("❌ Ошибка чтения PDF: " + e.getMessage());
            return null;
        }
    }

    private String transcribeAudioFile(Path audioPath) {
        try {
            // Временная реализация - в продакшене нужно интегрировать с сервисом транскрипции
            return "🎤 *Аудио файл обнаружен*\n\n" +
                    "Для транскрипции аудио файлов требуется настройка сервиса распознавания речи.\n" +
                    "Файл: " + audioPath.getFileName() + "\n" +
                    "Размер: " + Files.size(audioPath) + " байт\n\n" +
                    "*Временно:* Загрузите текстовую расшифровку разговора в формате TXT.";
        } catch (Exception e) {
            return "❌ Ошибка обработки аудио файла: " + e.getMessage();
        }
    }

    private String analyzeConversationWithAI(String conversationText, String fileName) {
        String prompt = createAnalysisPrompt(conversationText);

        try {
            String aiResponse = aiService.enhanceInformation(prompt, "");
            return formatAnalysisResponse(aiResponse, fileName);
        } catch (Exception e) {
            e.printStackTrace();
            return performBasicAnalysis(conversationText, fileName);
        }
    }

    private String createAnalysisPrompt(String conversationText) {
        return "Проанализируй следующий разговор менеджера с клиентом и предоставь детальный анализ:\n\n" +
                "РАЗГОВОР:\n" + conversationText + "\n\n" +
                "Пожалуйста, проанализируй и предоставь:\n\n" +
                "1. **Общая оценка разговора**\n" +
                "   - Общий тон и атмосфера разговора\n" +
                "   - Уровень удовлетворенности клиента\n" +
                "   - Профессионализм менеджера\n\n" +
                "2. **Ключевые моменты**\n" +
                "   - Основные вопросы/проблемы клиента\n" +
                "   - Предложенные решения\n" +
                "   - Реакция клиента на предложения\n\n" +
                "3. **Эффективность коммуникации**\n" +
                "   - Ясность и понятность объяснений\n" +
                "   - Активное слушание\n" +
                "   - Эмпатия и понимание\n\n" +
                "4. **Рекомендации для улучшения**\n" +
                "   - Что можно улучшить в коммуникации\n" +
                "   - Потенциальные риски\n" +
                "   - Возможности для развития\n\n" +
                "5. **Выводы и итоги**\n" +
                "   - Общая оценка эффективности разговора\n" +
                "   - Вероятность успешного исхода\n\n" +
                "Отвечай на русском языке, будь конкретным и конструктивным.";
    }

    private String formatAnalysisResponse(String aiResponse, String fileName) {
        return "📊 *Анализ разговора менеджера с клиентом*\n\n" +
                "*Файл:* " + fileName + "\n\n" +
                aiResponse + "\n\n" +
                "---\n" +
                "*Сгенерировано с помощью AI*";
    }

    private String performBasicAnalysis(String conversationText, String fileName) {
        // Базовый анализ если AI недоступен
        int wordCount = conversationText.split("\\s+").length;
        int sentenceCount = conversationText.split("[.!?]+").length;

        return "📊 *Базовый анализ разговора*\n\n" +
                "*Файл:* " + fileName + "\n" +
                "*Объем текста:* " + wordCount + " слов, " + sentenceCount + " предложений\n\n" +
                "*Примечание:* Полный AI анализ временно недоступен.\n" +
                "Рекомендуется провести анализ вручную.";
    }

    public String getConversationsList() {
        try {
            if (!Files.exists(conversationsDirectory)) {
                return "📁 *Директория разговоров*\n\nДиректория не существует.";
            }

            List<Path> files = Files.list(conversationsDirectory)
                    .filter(Files::isRegularFile)
                    .toList();

            if (files.isEmpty()) {
                return "📁 *Директория разговоров*\n\n" +
                        "Файлы разговоров не найдены.\n\n" +
                        "*Поддерживаемые форматы:* TXT, PDF, WAV, MP3, OGG\n" +
                        "*Директория:* `" + conversationsDirectory.toAbsolutePath() + "`";
            }

            StringBuilder result = new StringBuilder();
            result.append("📁 *Доступные файлы разговоров*\n\n");

            for (Path file : files) {
                String fileName = file.getFileName().toString();
                String fileSize = formatFileSize(Files.size(file));
                String fileExtension = getFileExtension(fileName);

                result.append("• `").append(fileName).append("`")
                        .append(" (").append(fileExtension).append(" - ").append(fileSize).append(")\n");
            }

            result.append("\n*Использование:* `/analyze_conversation имя_файла`");
            return result.toString();

        } catch (Exception e) {
            return "❌ *Ошибка получения списка файлов*\n\n" + e.getMessage();
        }
    }

    private String getFileExtension(String fileName) {
        int lastDot = fileName.lastIndexOf('.');
        return lastDot > 0 ? fileName.substring(lastDot + 1) : "unknown";
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }
}