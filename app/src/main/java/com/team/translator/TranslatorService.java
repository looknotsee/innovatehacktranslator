package com.team.translator;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Simple client for a local LibreTranslate server.
 * Expected endpoint: POST http://127.0.0.1:5000/translate
 *
 * JSON request:
 * {
 *   "q": "text",
 *   "source": "auto",
 *   "target": "en",
 *   "format": "text"
 * }
 *
 * JSON response:
 * { "translatedText": "..." }
 */

public class TranslatorService {

    private final String apiUrl;

    public TranslatorService(String apiUrl) {
        this.apiUrl = apiUrl;
    }

    /**
     * Translate text using LibreTranslate.
     *
     * @param text       the text to translate
     * @param sourceLang source language (e.g. "auto", "ja")
     * @param targetLang target language (e.g. "en", "ja", "es")
     * @return translated text, or an error string if something failed
     */
    public String translate(String text, String sourceLang, String targetLang) {
        if (text == null || text.isBlank()) {
            return "";
        }

        try {
            String body = buildJsonBody(text, sourceLang, targetLang);

            HttpURLConnection conn = null;
            try {
                URL url = new URL(apiUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setDoOutput(true);

                // Send JSON body
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }

                int status = conn.getResponseCode();
                InputStream is = (status >= 200 && status < 300)
                        ? conn.getInputStream()
                        : conn.getErrorStream();

                String response = readAll(is);

                if (status < 200 || status >= 300) {
                    return "[HTTP " + status + "] " + response;
                }

                return extractTranslatedText(response);

            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
            return "[Translation error: " + e.getMessage() + "]";
        }
    }

    //json payload
    private String buildJsonBody(String text, String sourceLang, String targetLang) {
        String escaped = jsonEscape(text);

        return "{"
                + "\"q\":\"" + escaped + "\","
                + "\"source\":\"" + sourceLang + "\","
                + "\"target\":\"" + targetLang + "\","
                + "\"format\":\"text\""
                + "}";
    }

    private String jsonEscape(String s) {
        return s
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    //reads entire response into a string
    private String readAll(InputStream is) throws IOException {
        if (is == null) return "";
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(is, StandardCharsets.UTF_8))) {

            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

        private String extractTranslatedText(String json) {
    String key = "\"translatedText\"";
    int keyIndex = json.indexOf(key);
    if (keyIndex < 0) return json; //fallback

    // find the first quote after the colon
    int colonIndex = json.indexOf(':', keyIndex);
    if (colonIndex < 0) return json;

    int firstQuote = json.indexOf('"', colonIndex);
    if (firstQuote < 0) return json;

    // use the *last* quote in the string as the closing quote
    int lastQuote = json.lastIndexOf('"');
    if (lastQuote <= firstQuote) return json;

    String raw = json.substring(firstQuote + 1, lastQuote);

    //unescape common sequences
    raw = raw.replace("\\\"", "\"")
             .replace("\\n", "\n")
             .replace("\\r", "")
             .replace("\\\\", "\\");

    return raw;
}
}