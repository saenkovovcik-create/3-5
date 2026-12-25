package pl.dobry.sasiad;

import android.app.*;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import android.content.*;
import org.json.*;
import java.util.*;

public class MainActivity extends Activity {
    LinearLayout root, list;
    ArrayList<JSONObject> tasks = new ArrayList<>();
    final String KEY = "neighbor_tasks";
    int green = Color.rgb(35, 115, 82);

    public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(green);
        getWindow().setNavigationBarColor(Color.BLACK);
        load();
        render();
    }
    int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    TextView text(String s, int size, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(dp(12), dp(8), dp(12), dp(8)); return t;
    }
    void render() {
        root = new LinearLayout(this); root.setOrientation(1); root.setBackgroundColor(Color.rgb(246,248,246));
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this); page.setPadding(dp(16),dp(12),dp(16),dp(20)); page.setOrientation(1);
        TextView title = text("Добрый сосед", 27, green); title.setTypeface(null, Typeface.BOLD); page.addView(title);
        page.addView(text("Помогаем друг другу рядом с домом", 15, Color.DKGRAY));
        Button add = new Button(this); add.setText("＋  Попросить о помощи"); add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green)); add.setTextColor(Color.WHITE);
        add.setOnClickListener(v -> addTask()); page.addView(add);
        page.addView(text("Просьбы соседей", 20, Color.BLACK));
        list = new LinearLayout(this); list.setOrientation(1); page.addView(list);
        if(tasks.isEmpty()) list.addView(text("Пока объявлений нет. Создайте первое!",16,Color.GRAY));
        for(int i=0;i<tasks.size();i++) {
            final int ix=i; JSONObject o=tasks.get(i);
            LinearLayout card = new LinearLayout(this); card.setOrientation(1); card.setPadding(dp(8),dp(8),dp(8),dp(8));
            card.setBackgroundColor(Color.WHITE);
            TextView h=text(o.optString("title"),18,Color.BLACK); h.setTypeface(null,Typeface.BOLD); card.addView(h);
            card.addView(text(o.optString("category")+"  •  "+o.optString("reward")+" zł",14,green));
            card.addView(text(o.optString("description"),15,Color.DKGRAY));
            Button reply=new Button(this); reply.setText(o.optBoolean("replied") ? "Вы откликнулись" : "Откликнуться");
            reply.setEnabled(!o.optBoolean("replied")); reply.setOnClickListener(v->{try{o.put("replied",true);}catch(Exception ignored){} save();render();});
            card.addView(reply);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(12); list.addView(card,lp);
        }
        page.addView(text("Мои добрые дела: "+getSharedPreferences("gn",0).getInt("good",0),14,green));
        scroll.addView(page); root.addView(scroll); setContentView(root);
    }
    void addTask() {
        LinearLayout box=new LinearLayout(this); box.setPadding(dp(8),0,dp(8),0); box.setOrientation(1);
        EditText title=new EditText(this); title.setHint("Что нужно сделать?"); box.addView(title);
        EditText desc=new EditText(this); desc.setHint("Подробности и адрес (необязательно)"); box.addView(desc);
        EditText category=new EditText(this); category.setHint("Категория: покупки, ремонт, другое"); box.addView(category);
        EditText reward=new EditText(this); reward.setHint("Вознаграждение, zł (0 если бесплатно)"); reward.setInputType(2); box.addView(reward);
        new AlertDialog.Builder(this).setTitle("Новая просьба").setView(box)
          .setNegativeButton("Отмена",null).setPositiveButton("Опубликовать",(d,w)->{
             String t=title.getText().toString().trim(); if(t.isEmpty()){Toast.makeText(this,"Напишите, какая помощь нужна",Toast.LENGTH_SHORT).show();return;}
             JSONObject o=new JSONObject(); try{o.put("title",t);o.put("description",desc.getText().toString());o.put("category",category.getText().toString().isEmpty()?"Другое":category.getText().toString());o.put("reward",reward.getText().toString().isEmpty()?"0":reward.getText().toString());o.put("replied",false);}catch(Exception e){}
             tasks.add(0,o); save(); render();
          }).show();
    }
    void load(){ try { JSONArray a=new JSONArray(getSharedPreferences("gn",0).getString(KEY,"[]")); for(int i=0;i<a.length();i++)tasks.add(a.getJSONObject(i)); }catch(Exception e){} }
    void save(){ JSONArray a=new JSONArray(); for(JSONObject o:tasks)a.put(o); getSharedPreferences("gn",0).edit().putString(KEY,a.toString()).apply(); }
}
