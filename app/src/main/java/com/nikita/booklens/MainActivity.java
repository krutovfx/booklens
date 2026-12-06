package com.nikita.booklens;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Настройки: сервис, ключ, модель, инструкция и тестовая кнопка. */
public class MainActivity extends Activity {
    static final String DEF_URL = "https://openrouter.ai/api/v1";
    static final String DEF_MODEL = "openrouter/free";

    static String pref(Context c, String k, String def) {
        String v = c.getSharedPreferences("s", MODE_PRIVATE).getString(k, "").trim();
        return v.isEmpty() ? def : v;
    }

    static String key(Context c) { return pref(c, "key", ""); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(40), dp(22), dp(40));
        sv.addView(root);

        TextView h = new TextView(this);
        h.setText("Книжный ИИ");
        h.setTextSize(30);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(Color.parseColor("#17181D"));
        root.addView(h);

        root.addView(text(
            "Как пользоваться:\n" +
            "1. Вставьте ниже ключ и нажмите «Сохранить».\n" +
            "2. Откройте любую читалку и выделите слово или фразу.\n" +
            "3. В меню выделения нажмите «Объяснить» (иногда он спрятан под «⋮»).\n" +
            "4. Если такого пункта нет, нажмите «Поделиться» → «Книжный ИИ».\n\n" +
            "Можно сразу получить объяснение или написать свой вопрос."));

        root.addView(label("Ключ"));
        EditText keyField = new EditText(this);
        keyField.setHint("sk-or-… или sk-…");
        keyField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyField.setText(key(this));
        root.addView(keyField);

        root.addView(label("Адрес сервиса"));
        EditText urlField = new EditText(this);
        urlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlField.setText(pref(this, "url", DEF_URL));
        root.addView(urlField);

        root.addView(label("Модель"));
        EditText modelField = new EditText(this);
        modelField.setInputType(InputType.TYPE_CLASS_TEXT);
        modelField.setText(pref(this, "model", DEF_MODEL));
        root.addView(modelField);

        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        Button or = small("OpenRouter бесплатно");
        or.setOnClickListener(v -> { urlField.setText(DEF_URL); modelField.setText(DEF_MODEL); hint("Нажмите «Сохранить». Нужен ключ с openrouter.ai"); });
        Button ds = small("DeepSeek");
        ds.setOnClickListener(v -> { urlField.setText("https://api.deepseek.com"); modelField.setText("deepseek-flash"); hint("Нажмите «Сохранить». Нужен ключ с platform.deepseek.com"); });
        presets.addView(or, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        presets.addView(ds, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(presets);

        Button save = new Button(this);
        save.setText("Сохранить");
        save.setAllCaps(false);
        save.setOnClickListener(v -> {
            getSharedPreferences("s", MODE_PRIVATE).edit()
                .putString("key", keyField.getText().toString().trim())
                .putString("url", urlField.getText().toString().trim())
                .putString("model", modelField.getText().toString().trim())
                .apply();
            hint("Сохранено");
        });
        root.addView(save);

        root.addView(text("\nПроверка без читалки:"));
        EditText sample = new EditText(this);
        sample.setText("Утром седьмого сентября 1812 года у деревни Бородино началось сражение.");
        root.addView(sample);
        Button test = new Button(this);
        test.setText("Попробовать");
        test.setAllCaps(false);
        test.setOnClickListener(v -> {
            Intent i = new Intent(this, ExplainActivity.class);
            i.putExtra(Intent.EXTRA_PROCESS_TEXT, sample.getText().toString());
            startActivity(i);
        });
        root.addView(test);

        setContentView(sv);
    }

    private void hint(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private Button small(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(13);
        return b;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.parseColor("#686A72"));
        t.setPadding(0, dp(12), 0, 0);
        return t;
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setLineSpacing(0, 1.2f);
        t.setTextColor(Color.parseColor("#33343A"));
        t.setPadding(0, dp(14), 0, dp(10));
        return t;
    }
}
