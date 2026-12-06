package com.nikita.booklens;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Окно, которое всплывает поверх любой читалки после «Объяснить» в меню выделения. */
public class ExplainActivity extends Activity {
    static final int ACCENT = Color.parseColor("#2236E0");
    static final int MARK = Color.parseColor("#FFE15A");

    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final JSONArray history = new JSONArray();

    private String selected = "";
    private String ctx = "";
    private String bookTitle = "";
    private TextView answer;
    private EditText input;
    private Button explainBtn, askBtn;
    private ProgressBar progress;
    private ScrollView scroll;
    private boolean busy = false;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        Intent in = getIntent();
        CharSequence t = in.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        if (t == null) t = in.getCharSequenceExtra(Intent.EXTRA_TEXT);
        selected = t == null ? "" : t.toString().trim();
        String c0 = in.getStringExtra("ctx"), t0 = in.getStringExtra("title");
        ctx = c0 == null ? "" : c0.trim();
        bookTitle = t0 == null ? "" : t0.trim();

        Window w = getWindow();
        w.setGravity(Gravity.BOTTOM);
        w.setBackgroundDrawable(new GradientDrawable());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(20));
        GradientDrawable bgShape = new GradientDrawable();
        bgShape.setColor(Color.WHITE);
        float r = dp(22);
        bgShape.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(bgShape);

        // выделенный фрагмент
        TextView quote = new TextView(this);
        quote.setText(selected.isEmpty() ? "Текст не получен" : "«" + selected + "»");
        quote.setTextSize(16);
        quote.setTextColor(Color.parseColor("#17181D"));
        quote.setTypeface(Typeface.SERIF);
        quote.setMaxLines(4);
        quote.setEllipsize(TextUtils.TruncateAt.END);
        GradientDrawable qbg = new GradientDrawable();
        qbg.setColor(Color.argb(90, 255, 225, 90));
        qbg.setCornerRadius(dp(10));
        quote.setBackground(qbg);
        quote.setPadding(dp(12), dp(10), dp(12), dp(10));
        root.addView(quote);

        // кнопка «Объяснить»
        explainBtn = pill("Объяснить", true);
        explainBtn.setOnClickListener(v -> send(Ai.EXPLAIN, null));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        lp.topMargin = dp(14);
        root.addView(explainBtn, lp);

        // своё вопрос
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this);
        input.setHint("Или задайте свой вопрос…");
        input.setTextSize(16);
        input.setSingleLine(false);
        input.setMaxLines(3);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setRawInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setOnEditorActionListener((v, id, e) -> { if (id == EditorInfo.IME_ACTION_SEND) { submitQuestion(); return true; } return false; });
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        askBtn = pill("Спросить", false);
        askBtn.setOnClickListener(v -> submitQuestion());
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(46));
        ap.leftMargin = dp(8);
        row.addView(askBtn, ap);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(8);
        root.addView(row, rp);

        progress = new ProgressBar(this);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(36), dp(36));
        pp.gravity = Gravity.CENTER_HORIZONTAL;
        pp.topMargin = dp(12);
        root.addView(progress, pp);

        // ответ
        scroll = new ScrollView(this);
        answer = new TextView(this);
        answer.setTextSize(17);
        answer.setLineSpacing(0, 1.25f);
        answer.setTextColor(Color.parseColor("#17181D"));
        answer.setTextIsSelectable(true);
        answer.setPadding(0, dp(12), 0, 0);
        scroll.addView(answer);
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.5);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            if (scroll.getHeight() > maxH) {
                ViewGroup.LayoutParams p = scroll.getLayoutParams();
                p.height = maxH;
                scroll.setLayoutParams(p);
            }
        });

        setContentView(root);
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);

        if (MainActivity.key(this).isEmpty()) {
            answer.setText("Сначала откройте приложение «Книжный ИИ» и вставьте ключ. Нажмите здесь, чтобы открыть.");
            answer.setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class)));
            explainBtn.setEnabled(false);
            askBtn.setEnabled(false);
        } else if (selected.isEmpty()) {
            explainBtn.setEnabled(false);
        } else if ("ask".equals(in.getStringExtra("mode"))) {
            input.setHint("Что вы хотите узнать об этом?");
            input.requestFocus();
            w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    private Button pill(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? Color.WHITE : ACCENT);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(25));
        if (primary) g.setColor(ACCENT); else { g.setColor(Color.WHITE); g.setStroke(dp(1), ACCENT); }
        b.setBackground(g);
        b.setPadding(dp(18), 0, dp(18), 0);
        b.setStateListAnimator(null);
        return b;
    }

    private void submitQuestion() {
        String q = input.getText().toString().trim();
        if (q.isEmpty() || busy) return;
        input.setText("");
        send(q, q);
    }

    /** Первый запрос несёт фрагмент, следующие продолжают разговор. */
    private void send(String instruction, String shownQuestion) {
        if (busy) return;
        busy = true;
        explainBtn.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        askBtn.setEnabled(false);
        try {
            String content = history.length() == 0
                ? (bookTitle.isEmpty() ? "" : "Книга: «" + bookTitle + "»\n") +
                  (ctx.isEmpty() ? "" : "Текст вокруг выделенного (для понимания контекста):\n\"\"\"" + ctx + "\"\"\"\n\n") +
                  "Выделенный фрагмент:\n«" + selected + "»\n\n" +
                  (shownQuestion == null ? instruction : "Вопрос читателя: " + instruction +
                   "\nОтветь по делу, 2–6 предложений.")
                : instruction + "\n\nОтветь коротко, 2–5 предложений.";
            history.put(new JSONObject().put("role", "user").put("content", content));
        } catch (Exception ignored) { }
        if (shownQuestion != null) append("\n\n— " + shownQuestion + "\n");

        bg.execute(() -> {
            String text;
            boolean ok;
            try {
                text = Ai.ask(this, history);
                history.put(new JSONObject().put("role", "assistant").put("content", text));
                ok = true;
            } catch (Exception e) {
                text = "Не получилось: " + e.getMessage();
                history.remove(history.length() - 1);
                ok = false;
            }
            final String out = text;
            final boolean success = ok;
            ui.post(() -> {
                busy = false;
                progress.setVisibility(View.GONE);
                askBtn.setEnabled(true);
                if (!success && history.length() == 0 && shownQuestion == null) explainBtn.setVisibility(View.VISIBLE);
                append((answer.length() == 0 ? "" : "\n") + out);
                input.setHint("Уточнить…");
                scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
            });
        });
    }

    private void append(String s) {
        String cur = answer.getText().toString();
        answer.setText((cur + s).replaceAll("^\\s+", ""));
    }

    @Override
    protected void onDestroy() {
        bg.shutdownNow();
        super.onDestroy();
    }
}
