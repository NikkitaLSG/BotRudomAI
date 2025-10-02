package org.example;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.http.HttpEntity;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.ContentType;
import org.apache.http.entity.mime.MultipartEntityBuilder;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URL;

@Service
public class SpeechToTextService {

    @Value("${openai.api.key}")
    private String openaiApiKey;

    private static final String OPENAI_TRANSCRIPTION_URL = "https://api.openai.com/v1/audio/transcriptions";

    /**
     * Скачивает голосовое сообщение и преобразует в текст
     */
    public String transcribeVoiceMessage(String fileUrl, String fileId) {
        try {
            // Скачиваем файл
            File audioFile = downloadVoiceFile(fileUrl, fileId);
            if (audioFile == null) {
                return null;
            }

            // Отправляем на распознавание в OpenAI Whisper
            String transcribedText = sendToWhisperAPI(audioFile);

            // Удаляем временный файл
            audioFile.delete();

            return transcribedText;

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Скачивает голосовое сообщение из Telegram
     */
    private File downloadVoiceFile(String fileUrl, String fileId) {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            // Получаем путь к файлу
            String filePath = getFilePath(fileUrl);
            if (filePath == null) {
                return null;
            }

            // Скачиваем файл
            String downloadUrl = "https://api.telegram.org/file/bot" + getBotToken() + "/" + filePath;

            HttpGet request = new HttpGet(downloadUrl);
            HttpResponse response = httpClient.execute(request);
            HttpEntity entity = response.getEntity();

            if (entity != null) {
                // Создаем временный файл
                File tempFile = File.createTempFile("voice_" + fileId, ".ogg");
                try (InputStream inputStream = entity.getContent();
                     FileOutputStream outputStream = new FileOutputStream(tempFile)) {

                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = inputStream.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, bytesRead);
                    }
                }
                return tempFile;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Получает путь к файлу голосового сообщения
     */
    private String getFilePath(String fileUrl) {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            HttpGet request = new HttpGet(fileUrl);
            HttpResponse response = httpClient.execute(request);
            String jsonResponse = EntityUtils.toString(response.getEntity());

            JsonObject json = JsonParser.parseString(jsonResponse).getAsJsonObject();
            if (json.has("result")) {
                return json.getAsJsonObject("result").get("file_path").getAsString();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Отправляет аудио файл в OpenAI Whisper для распознавания
     */
    private String sendToWhisperAPI(File audioFile) {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            HttpPost post = new HttpPost(OPENAI_TRANSCRIPTION_URL);
            post.setHeader("Authorization", "Bearer " + openaiApiKey);

            // Создаем multipart запрос
            HttpEntity entity = MultipartEntityBuilder.create()
                    .addTextBody("model", "whisper-1")
                    .addBinaryBody("file", audioFile, ContentType.create("audio/ogg"), "voice.ogg")
                    .addTextBody("language", "ru")
                    .addTextBody("response_format", "json")
                    .build();

            post.setEntity(entity);

            HttpResponse response = httpClient.execute(post);
            String responseString = EntityUtils.toString(response.getEntity());

            JsonObject json = JsonParser.parseString(responseString).getAsJsonObject();
            if (json.has("text")) {
                return json.get("text").getAsString();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Получает токен бота (нужно будет добавить в application.properties)
     */
    private String getBotToken() {
        // Этот метод будет реализован в основном классе бота
        return "8315889067:AAHlX8OvhreoONcPDWCBsB6P7XmhI90wuvM";
    }
}