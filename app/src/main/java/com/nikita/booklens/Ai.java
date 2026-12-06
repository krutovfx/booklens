package com.nikita.booklens;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Запрос к любой модели с OpenAI-совместимым API: OpenRouter, DeepSeek и другие. */
public class Ai {
    static final String SYSTEM =
        "Ты встроенный помощник для чтения книг. Читатель выделил фрагмент текста в книге " +
        "и хочет понять его или узнать больше. Пиши по-русски, просто и интересно, обычным текстом без markdown. " +
        "Если это персонаж или событие сюжета, объясняй только по известному из фрагмента и не раскрывай, что будет дальше. " +
        "Если речь о реальном факте, давай точные даты, имена и контекст. Не выдумывай: если не уверен, так и скажи.";

    static final String EXPLAIN =
        "Объясни выделенное. Формат ответа:\n" +
        "первая строка: 1–2 предложения, суть простыми словами;\n" +
        "пустая строка;\n" +
        "3–6 предложений: исторический контекст, даты, интересные факты;\n" +
        "если утверждение во фрагменте расходится с историческими данными или это спорная версия, " +
        "добавь в конце строку, начинающуюся с «Проверка факта:».";

    public static String ask(Context ctx, JSONArray history) throws Exception {
        // бесплатный роутер выбирает модель случайно; если ответ пустой — пробуем ещё раз
        Exception last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                return once(ctx, history);
            } catch (EmptyAnswer e) {
                last = e;
            }
        }
        throw new Exception("модель трижды ответила пустотой. Попробуйте ещё раз или переключитесь на DeepSeek");
    }

    static class EmptyAnswer extends Exception {
        EmptyAnswer(String m) { super(m); }
    }

    private static String once(Context ctx, JSONArray history) throws Exception {
        String base = MainActivity.pref(ctx, "url", MainActivity.DEF_URL).replaceAll("/+$", "");
        String model = MainActivity.pref(ctx, "model", MainActivity.DEF_MODEL);
        String key = MainActivity.key(ctx);

        JSONArray msgs = new JSONArray();
        msgs.put(new JSONObject().put("role", "system").put("content", SYSTEM));
        for (int i = 0; i < history.length(); i++) msgs.put(history.get(i));

        HttpURLConnection c = (HttpURLConnection) new URL(base + "/chat/completions").openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(20000);
        c.setReadTimeout(180000);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("X-Title", "Knizhny AI");

        JSONObject body = new JSONObject()
            .put("model", model)
            .put("max_tokens", 4000)
            .put("messages", msgs);
        if (base.contains("openrouter")) {
            // просим «думающие» модели думать недолго и не присылать размышления
            body.put("reasoning", new JSONObject().put("effort", "low").put("exclude", true));
        }
        try (OutputStream os = c.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }

        int code = c.getResponseCode();
        InputStream is = code < 400 ? c.getInputStream() : c.getErrorStream();
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        if (is != null) while ((n = is.read(b)) > 0) buf.write(b, 0, n);
        String raw = buf.toString("UTF-8");

        if (code >= 400) {
            if (code == 401) throw new Exception("Неверный ключ. Откройте «Книжный ИИ» и проверьте ключ.");
            if (code == 402) throw new Exception("На балансе закончились деньги.");
            if (code == 429) throw new Exception("Слишком много запросов. У бесплатных моделей есть лимит, попробуйте через минуту.");
            String msg = raw;
            try {
                JSONObject err = new JSONObject(raw).optJSONObject("error");
                if (err != null) msg = err.optString("message", raw);
            } catch (Exception ignored) { }
            throw new Exception("ошибка " + code + ": " + msg);
        }

        JSONObject r = new JSONObject(raw);
        JSONObject topErr = r.optJSONObject("error");
        if (topErr != null) throw new EmptyAnswer(topErr.optString("message", "ошибка модели"));
        JSONArray choices = r.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new EmptyAnswer("пустой ответ");
        JSONObject m = choices.getJSONObject(0).optJSONObject("message");
        String text = m == null || m.isNull("content") ? "" : m.optString("content", "");
        // некоторые модели оборачивают размышления в <think>…</think> прямо в тексте
        text = text.replaceAll("(?s)<think>.*?</think>", "").trim();
        if (text.isEmpty()) throw new EmptyAnswer("пустой ответ");
        return text;
    }
}
