package pl.dobry.sasiad;

import android.app.*;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import android.content.*;
import org.json.*;
import java.util.*;

/**
 * «Добрый сосед» — просьбы о помощи рядом с домом.
 * Интерфейс рассчитан на пожилых людей: крупный шрифт (SP — уважает системный
 * масштаб шрифта), большие кнопки, высокий контраст, минимум шагов.
 * Данные пока хранятся локально в SharedPreferences (JSON), формат совместим
 * с версией 0.1.0: добавлены только необязательные поля contact и done.
 */
public class MainActivity extends Activity {
    LinearLayout list;
    ArrayList<JSONObject> tasks = new ArrayList<>();
    final String KEY = "neighbor_tasks";
    static final String[] CATEGORIES = {"Покупки", "Аптека", "Ремонт", "Уборка", "Прогулка/компания", "Другое"};
    String filter = "Все";

    // Высокий контраст: тёмно-зелёный на белом, почти чёрный текст на светлом фоне.
    final int green = Color.rgb(27, 94, 63);
    final int ink = Color.rgb(20, 20, 20);
    final int gray = Color.rgb(55, 55, 55);
    final int bg = Color.rgb(250, 250, 247);
    final int danger = Color.rgb(160, 35, 35);

    public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(green);
        getWindow().setNavigationBarColor(Color.BLACK);
        filter = getSharedPreferences("gn", 0).getString("filter", "Все");
        load();
        render();
    }

    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size); // SP: шрифт растёт вместе с системной настройкой размера
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(dp(4), dp(6), dp(4), dp(6));
        return t;
    }

    GradientDrawable rounded(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(14));
        if (stroke != 0) d.setStroke(dp(2), stroke);
        return d;
    }

    /** Большая кнопка на всю ширину — легко попасть пальцем. */
    Button bigButton(String label, int fill, int fg) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(20);
        b.setTypeface(null, Typeface.BOLD);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setMinHeight(dp(64));
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        b.setBackground(rounded(fill, fill == Color.WHITE ? green : 0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    void styleChip(Button b, boolean selected) {
        b.setBackground(rounded(selected ? green : Color.WHITE, selected ? 0 : green));
        b.setTextColor(selected ? Color.WHITE : ink);
    }

    Button chip(String label, boolean selected) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(18);
        b.setAllCaps(false);
        b.setMinHeight(dp(56));
        b.setPadding(dp(18), dp(8), dp(18), dp(8));
        styleChip(b, selected);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = dp(10);
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    /** Горизонтально прокручиваемый ряд чипов категорий. */
    HorizontalScrollView chipRow(String[] labels, String selected, java.util.function.Consumer<String> onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        ArrayList<Button> btns = new ArrayList<>();
        for (String label : labels) {
            Button b = chip(label, label.equals(selected));
            btns.add(b);
            b.setOnClickListener(v -> {
                for (int i = 0; i < btns.size(); i++) styleChip(btns.get(i), labels[i].equals(label));
                onPick.accept(label);
            });
            row.addView(b);
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        return hs;
    }

    void render() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(24));

        TextView title = text("Добрый сосед", 32, green);
        title.setTypeface(null, Typeface.BOLD);
        page.addView(title);
        page.addView(text("Помогаем друг другу рядом с домом", 19, gray));

        Button add = bigButton("＋  Попросить о помощи", green, Color.WHITE);
        add.setOnClickListener(v -> addTask());
        page.addView(add);

        TextView section = text("Просьбы соседей", 24, ink);
        section.setTypeface(null, Typeface.BOLD);
        page.addView(section);

        String[] filterLabels = new String[CATEGORIES.length + 1];
        filterLabels[0] = "Все";
        System.arraycopy(CATEGORIES, 0, filterLabels, 1, CATEGORIES.length);
        page.addView(chipRow(filterLabels, filter, picked -> {
            filter = picked;
            getSharedPreferences("gn", 0).edit().putString("filter", filter).apply();
            render();
        }));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        page.addView(list);

        int shown = 0;
        for (JSONObject o : tasks) {
            String cat = o.optString("category", "Другое");
            if (!filter.equals("Все") && !cat.equalsIgnoreCase(filter)) continue;
            shown++;
            list.addView(card(o));
        }
        if (shown == 0) {
            list.addView(text(tasks.isEmpty()
                    ? "Пока объявлений нет. Нажмите большую зелёную кнопку выше и создайте первое!"
                    : "В этой категории пока пусто.", 19, gray));
        }

        TextView counter = text("Мои добрые дела: " + getSharedPreferences("gn", 0).getInt("good", 0), 19, green);
        counter.setTypeface(null, Typeface.BOLD);
        page.addView(counter);

        scroll.addView(page);
        root.addView(scroll);
        setContentView(root);
    }

    View card(final JSONObject o) {
        boolean done = o.optBoolean("done");
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(12), dp(16), dp(16));
        card.setBackground(rounded(Color.WHITE, Color.rgb(200, 210, 200)));

        TextView h = text(o.optString("title"), 22, ink);
        h.setTypeface(null, Typeface.BOLD);
        card.addView(h);

        String reward = o.optString("reward", "0").trim();
        String rewardText = (reward.isEmpty() || reward.equals("0")) ? "бесплатно" : reward + " zł";
        TextView meta = text(o.optString("category", "Другое") + "  •  " + rewardText, 18, green);
        meta.setTypeface(null, Typeface.BOLD);
        card.addView(meta);

        String desc = o.optString("description").trim();
        if (!desc.isEmpty()) card.addView(text(desc, 19, gray));

        final String contact = o.optString("contact").trim();
        if (!contact.isEmpty()) card.addView(text("☎  " + contact, 19, ink));

        if (done) {
            TextView badge = text("✓  Выполнено. Спасибо!", 19, green);
            badge.setTypeface(null, Typeface.BOLD);
            card.addView(badge);
        } else {
            if (!contact.isEmpty()) {
                Button call = bigButton("☎  Позвонить", green, Color.WHITE);
                call.setOnClickListener(v -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_DIAL,
                                Uri.parse("tel:" + contact.replaceAll("[\\s\\-()]", ""))));
                    } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, "На этом устройстве нельзя звонить", Toast.LENGTH_LONG).show();
                    }
                });
                card.addView(call);
            }
            Button reply = bigButton(o.optBoolean("replied") ? "✓  Вы откликнулись" : "Откликнуться",
                    o.optBoolean("replied") ? Color.WHITE : green,
                    o.optBoolean("replied") ? green : Color.WHITE);
            reply.setEnabled(!o.optBoolean("replied"));
            reply.setOnClickListener(v -> {
                try { o.put("replied", true); } catch (Exception ignored) {}
                save(); render();
                Toast.makeText(this, "Вы откликнулись. Позвоните соседу, если указан телефон.", Toast.LENGTH_LONG).show();
            });
            card.addView(reply);

            Button doneBtn = bigButton("✓  Выполнено", Color.WHITE, green);
            doneBtn.setOnClickListener(v -> {
                if (o.optBoolean("done")) return;
                try { o.put("done", true); } catch (Exception ignored) {}
                SharedPreferences p = getSharedPreferences("gn", 0);
                p.edit().putInt("good", p.getInt("good", 0) + 1).apply();
                save(); render();
                Toast.makeText(this, "Доброе дело засчитано. Спасибо!", Toast.LENGTH_LONG).show();
            });
            card.addView(doneBtn);
        }

        Button del = bigButton("Удалить объявление", Color.WHITE, danger);
        del.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Удалить объявление?")
                .setMessage("«" + o.optString("title") + "» исчезнет из списка.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (d, w) -> { tasks.remove(o); save(); render(); })
                .show());
        card.addView(del);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(14);
        card.setLayoutParams(lp);
        return card;
    }

    EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(20);
        e.setTextColor(ink);
        e.setHintTextColor(Color.rgb(110, 110, 110));
        e.setMinHeight(dp(60));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(rounded(Color.WHITE, Color.rgb(170, 180, 170)));
        if (inputType != 0) e.setInputType(inputType);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(12);
        e.setLayoutParams(lp);
        return e;
    }

    TextView label(String s) {
        TextView t = text(s, 19, ink);
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    void addTask() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), dp(10));

        box.addView(label("Что нужно сделать?"));
        EditText title = field("Например: купить продукты", 0);
        box.addView(title);

        box.addView(label("Категория"));
        final String[] category = {CATEGORIES[0]};
        box.addView(chipRow(CATEGORIES, category[0], picked -> category[0] = picked));

        box.addView(label("Подробности (необязательно)"));
        EditText desc = field("Что именно, когда, адрес", 0);
        box.addView(desc);

        box.addView(label("Ваш телефон (необязательно)"));
        EditText phone = field("+48 ...", InputType.TYPE_CLASS_PHONE);
        box.addView(phone);

        box.addView(label("Вознаграждение, zł (0 — бесплатно)"));
        EditText reward = field("0", InputType.TYPE_CLASS_NUMBER);
        box.addView(reward);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Новая просьба")
                .setView(scroll)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Опубликовать", null) // обработчик ниже: не закрывать при пустом названии
                .create();
        dialog.setOnShowListener(d -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setTextSize(19);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextSize(19);
            ok.setOnClickListener(v -> {
                String t = title.getText().toString().trim();
                if (t.isEmpty()) {
                    Toast.makeText(this, "Напишите, какая помощь нужна", Toast.LENGTH_LONG).show();
                    return;
                }
                JSONObject o = new JSONObject();
                try {
                    o.put("title", t);
                    o.put("description", desc.getText().toString().trim());
                    o.put("category", category[0]);
                    o.put("contact", phone.getText().toString().trim());
                    String r = reward.getText().toString().trim();
                    o.put("reward", r.isEmpty() ? "0" : r);
                    o.put("replied", false);
                    o.put("done", false);
                } catch (Exception ignored) {}
                tasks.add(0, o);
                save();
                dialog.dismiss();
                render();
            });
        });
        dialog.show();
    }

    void load() {
        try {
            JSONArray a = new JSONArray(getSharedPreferences("gn", 0).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) tasks.add(a.getJSONObject(i));
        } catch (Exception ignored) {}
    }

    void save() {
        JSONArray a = new JSONArray();
        for (JSONObject o : tasks) a.put(o);
        getSharedPreferences("gn", 0).edit().putString(KEY, a.toString()).apply();
    }
}
