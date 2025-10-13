package org.example;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Service
public class BookSearchService {

    private final Path booksDirectory = Paths.get("books");
    private List<Book> loadedBooks = new ArrayList<>();

    @Autowired
    private AIService aiService;

    public BookSearchService() {
        loadBooks();
    }

    public void loadBooks() {
        try {
            if (!Files.exists(booksDirectory)) {
                Files.createDirectories(booksDirectory);
                System.out.println("📁 Создана директория для книг: " + booksDirectory.toAbsolutePath());
                return;
            }

            loadedBooks.clear();
            Files.list(booksDirectory)
                    .filter(path -> {
                        String fileName = path.getFileName().toString().toLowerCase();
                        return fileName.endsWith(".pdf") || fileName.endsWith(".txt");
                    })
                    .forEach(this::loadBook);

            System.out.println("✅ Загружено книг: " + loadedBooks.size());

        } catch (IOException e) {
            System.err.println("❌ Ошибка загрузки книг: " + e.getMessage());
        }
    }

    private void loadBook(Path bookPath) {
        try {
            String content = extractTextFromFile(bookPath);
            if (content == null || content.trim().isEmpty()) {
                System.err.println("⚠️ Не удалось извлечь текст из: " + bookPath);
                return;
            }

            String title = bookPath.getFileName().toString();
            Book book = new Book(title, content, bookPath.toString());
            loadedBooks.add(book);

            System.out.println("📖 Загружена: " + title + " (" + content.length() + " символов)");

        } catch (Exception e) {
            System.err.println("❌ Ошибка загрузки книги " + bookPath + ": " + e.getMessage());
        }
    }

    private String extractTextFromFile(Path filePath) throws IOException {
        String fileName = filePath.getFileName().toString().toLowerCase();

        if (fileName.endsWith(".pdf")) {
            return extractTextFromPdf(filePath);
        } else if (fileName.endsWith(".txt")) {
            return Files.readString(filePath);
        } else if (fileName.endsWith(".doc") || fileName.endsWith(".docx")) {
            return "❌ Файлы Word (DOC/DOCX) временно не поддерживаются.\n" +
                    "Пожалуйста, сконвертируйте файл в PDF или TXT формат.\n" +
                    "Файл: " + fileName;
        }

        return null;
    }

    private String extractTextFromPdf(Path pdfPath) {
        try (PDDocument document = PDDocument.load(pdfPath.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        } catch (IOException e) {
            System.err.println("❌ Ошибка чтения PDF: " + pdfPath + " - " + e.getMessage());
            return "❌ Ошибка чтения PDF файла: " + e.getMessage();
        }
    }

    public String searchInBooks(String query) {
        if (loadedBooks.isEmpty()) {
            return "📚 *База книг пуста*\n\n" +
                    "Загрузите книги в формате PDF или TXT в директорию: \n`" +
                    booksDirectory.toAbsolutePath() + "`\n\n" +
                    "*Поддерживаемые форматы:* PDF, TXT";
        }

        try {
            // Используем нейросеть для интеллектуального поиска
            return intelligentBookSearch(query);

        } catch (Exception e) {
            e.printStackTrace();
            // Fallback на обычный поиск если нейросеть недоступна
            return fallbackBookSearch(query);
        }
    }

    private String intelligentBookSearch(String query) {
        // Подготавливаем контекст из всех книг для нейросети
        String booksContext = prepareBooksContext();

        // Создаем промпт для нейросети
        String prompt = createIntelligentSearchPrompt(query, booksContext);

        // Используем существующий AIService для поиска
        String aiResponse = aiService.enhanceInformation(prompt, "");

        return formatIntelligentSearchResponse(aiResponse, query);
    }

    private String prepareBooksContext() {
        StringBuilder context = new StringBuilder();
        context.append("Доступные книги:\n");

        for (Book book : loadedBooks) {
            // Пропускаем файлы с ошибками
            if (book.getContent().startsWith("❌")) {
                continue;
            }

            // Берем первые 2000 символов из каждой книги для контекста
            String preview = book.getContent().length() > 2000
                    ? book.getContent().substring(0, 2000) + "..."
                    : book.getContent();

            context.append("\n--- Книга: ").append(book.getTitle()).append(" ---\n");
            context.append(preview).append("\n");
        }

        return context.toString();
    }

    private String createIntelligentSearchPrompt(String query, String booksContext) {
        return "Пользователь ищет информацию в книгах по запросу: \"" + query + "\"\n\n" +
                "Вот содержание доступных книг (первые части для контекста):\n" + booksContext + "\n\n" +
                "Проанализируй книги и предоставь:\n" +
                "1. Самую релевантную информацию по запросу\n" +
                "2. В каких книгах нашлась информация\n" +
                "3. Конкретные факты и цитаты из книг\n" +
                "4. Если информация в разных книгах противоречива - укажи это\n\n" +
                "Отвечай на русском языке, будь точным и информативным.";
    }

    private String formatIntelligentSearchResponse(String aiResponse, String query) {
        return "🤖 *Интеллектуальный поиск по книгам*\n\n" +
                "*Запрос:* " + query + "\n\n" +
                aiResponse + "\n\n" +
                "*Источник:* анализ " + getValidBooksCount() + " книг с помощью нейросети";
    }

    private int getValidBooksCount() {
        return (int) loadedBooks.stream()
                .filter(book -> !book.getContent().startsWith("❌"))
                .count();
    }

    private String fallbackBookSearch(String query) {
        List<BookMatch> matches = new ArrayList<>();
        String lowercaseQuery = query.toLowerCase();

        for (Book book : loadedBooks) {
            // Пропускаем книги с ошибками
            if (book.getContent().startsWith("❌")) {
                continue;
            }

            List<String> relevantPassages = findRelevantPassages(book.getContent(), lowercaseQuery);
            if (!relevantPassages.isEmpty()) {
                matches.add(new BookMatch(book.getTitle(), relevantPassages));
            }
        }

        return formatFallbackSearchResults(matches, query);
    }

    private List<String> findRelevantPassages(String content, String lowercaseQuery) {
        List<String> passages = new ArrayList<>();
        String[] paragraphs = content.split("\n\n|\\.\\s+");

        for (String paragraph : paragraphs) {
            if (paragraph.toLowerCase().contains(lowercaseQuery)) {
                String trimmed = paragraph.trim();
                if (trimmed.length() > 50 && trimmed.length() < 500) {
                    passages.add(trimmed);
                    if (passages.size() >= 5) break;
                }
            }
        }
        return passages;
    }

    private String formatFallbackSearchResults(List<BookMatch> matches, String query) {
        if (matches.isEmpty()) {
            return "🔍 *Поиск по книгам*\n\n" +
                    "По запросу: `" + query + "`\n\n" +
                    "В загруженных книгах ничего не найдено.\n" +
                    "*Доступно книг:* " + getValidBooksCount() + " из " + loadedBooks.size();
        }

        StringBuilder result = new StringBuilder();
        result.append("🔍 *Результаты поиска по книгам*\n\n");
        result.append("Запрос: `").append(query).append("`\n\n");

        for (int i = 0; i < matches.size() && i < 3; i++) {
            BookMatch match = matches.get(i);
            result.append("📖 **").append(match.getBookTitle()).append("**\n");

            for (int j = 0; j < match.getPassages().size() && j < 2; j++) {
                result.append("• ").append(match.getPassages().get(j)).append("\n");
            }
            result.append("\n");
        }

        result.append("_Найдено в ").append(matches.size())
                .append(" книгах из ").append(getValidBooksCount()).append("_");

        return result.toString();
    }

    public String getBooksInfo() {
        if (loadedBooks.isEmpty()) {
            return "📚 *База книг*\n\nВ настоящее время книги не загружены.\n\n" +
                    "Поддерживаемые форматы: PDF, TXT\n" +
                    "Директория: `" + booksDirectory.toAbsolutePath() + "`";
        }

        StringBuilder info = new StringBuilder();
        info.append("📚 *Загруженные книги*\n\n");

        Map<String, Integer> formatStats = new HashMap<>();
        int validBooks = 0;

        for (Book book : loadedBooks) {
            String format = getFileFormat(book.getFilePath());
            formatStats.put(format, formatStats.getOrDefault(format, 0) + 1);

            String status = book.getContent().startsWith("❌") ? " ❌ (ошибка)" : " ✅";
            info.append("• ").append(book.getTitle())
                    .append(" (").append(format).append(")").append(status).append("\n");

            if (!book.getContent().startsWith("❌")) {
                validBooks++;
            }
        }

        info.append("\n*Статистика:*\n");
        info.append("• Всего файлов: ").append(loadedBooks.size()).append("\n");
        info.append("• Рабочих книг: ").append(validBooks).append("\n");

        for (Map.Entry<String, Integer> entry : formatStats.entrySet()) {
            info.append("• ").append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
        }

        if (validBooks < loadedBooks.size()) {
            info.append("\n⚠️ *Некоторые файлы не загружены корректно.*\n");
            info.append("Убедитесь, что PDF файлы не защищены паролем.");
        }

        return info.toString();
    }

    private String getFileFormat(String filePath) {
        if (filePath.toLowerCase().endsWith(".pdf")) return "PDF";
        if (filePath.toLowerCase().endsWith(".docx")) return "DOCX";
        if (filePath.toLowerCase().endsWith(".doc")) return "DOC";
        if (filePath.toLowerCase().endsWith(".txt")) return "TXT";
        return "UNKNOWN";
    }

    // Вспомогательные классы
    private static class Book {
        private final String title;
        private final String content;
        private final String filePath;

        public Book(String title, String content, String filePath) {
            this.title = title;
            this.content = content;
            this.filePath = filePath;
        }

        public String getTitle() { return title; }
        public String getContent() { return content; }
        public String getFilePath() { return filePath; }
    }

    private static class BookMatch {
        private final String bookTitle;
        private final List<String> passages;

        public BookMatch(String bookTitle, List<String> passages) {
            this.bookTitle = bookTitle;
            this.passages = passages;
        }

        public String getBookTitle() { return bookTitle; }
        public List<String> getPassages() { return passages; }
    }
}