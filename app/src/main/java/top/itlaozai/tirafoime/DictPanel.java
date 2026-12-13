package top.itlaozai.tirafoime;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 词典面板：查正在输入的词，没有输入就列常用词。
 * 数据来自「用户词典 + 网上词典」，一行一个词，点一下上屏。
 */
public final class DictPanel {

    public interface Listener {
        void onClose();

        void onPick(String word);
    }

    private DictPanel() {
    }

    private static final class Item {
        String word;
        String sub;
        int freq;
    }

    public static View create(final Context c, final OnlineDict dict, final UserDict userDict,
                              final GlyphTable glyphs, final Typeface face, String query,
                              final Listener listener) {
        final int pad = (int) Ui.dp(c, 6);

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.panelColor(c));
        root.setPadding(pad, pad, pad, 0);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        final String q = query == null ? "" : query.trim();
        TextView title = new TextView(c);
        title.setText(q.length() > 0 ? "查「" + q + "」" : "词典 · 常用词");
        title.setTextSize(13f);
        title.setTextColor(Ui.subTextColor(c));
        title.setSingleLine(true);
        if (face != null && q.length() > 0) title.setTypeface(face);
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = chip(c, "✕", Ui.subTextColor(c));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onClose();
            }
        });
        head.addView(closeBtn);

        root.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView status = new TextView(c);
        status.setTextSize(10f);
        status.setTextColor(Ui.subTextColor(c));
        String st = dict.status();
        status.setText(st.length() > 0 ? st : "词典尚未加载");
        status.setSingleLine(true);
        status.setPadding((int) Ui.dp(c, 2), (int) Ui.dp(c, 2), 0, (int) Ui.dp(c, 4));
        root.addView(status);

        final List<Item> items = build(dict, userDict, q);

        ListView list = new ListView(c);
        list.setDividerHeight(0);
        list.setVerticalScrollBarEnabled(true);
        list.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return items.size();
            }

            @Override
            public Object getItem(int position) {
                return items.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.VERTICAL);
                int ph = (int) Ui.dp(c, 10);
                int pv = (int) Ui.dp(c, 7);
                row.setPadding(ph, pv, ph, pv);
                row.setBackground(Ui.roundRect(cellColor(c), Ui.dp(c, 10)));

                Item it = items.get(position);

                TextView word = new TextView(c);
                word.setTextSize(18f);
                word.setTextColor(Ui.textColor(c));
                word.setSingleLine(true);
                if (face != null) word.setTypeface(face);
                word.setText(it.word);
                row.addView(word);

                if (it.sub != null && it.sub.length() > 0) {
                    TextView sub = new TextView(c);
                    sub.setTextSize(12f);
                    sub.setTextColor(Ui.subTextColor(c));
                    sub.setText(it.sub);
                    row.addView(sub);
                }

                LinearLayout wrap = new LinearLayout(c);
                wrap.setOrientation(LinearLayout.VERTICAL);
                int m = (int) Ui.dp(c, 2);
                wrap.setPadding(0, m, 0, m);
                wrap.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                return wrap;
            }
        });
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < items.size()) {
                    listener.onPick(items.get(position).word);
                }
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView foot = new TextView(c);
        foot.setTextSize(10f);
        foot.setTextColor(Ui.subTextColor(c));
        foot.setPadding((int) Ui.dp(c, 2), (int) Ui.dp(c, 4), 0, (int) Ui.dp(c, 4));
        foot.setText(q.length() > 0
                ? "点一行上屏 · 数据来自用户词典与网上词典"
                : "先打一个词再点「词典」，就能查它 · 点一行可上屏");
        root.addView(foot);

        return root;
    }

    private static List<Item> build(OnlineDict dict, UserDict userDict, String q) {
        List<Item> items = new ArrayList<Item>();
        if (q.length() > 0) {
            for (String w : userDict.candidates(q, 8)) {
                Item it = new Item();
                it.word = w;
                it.sub = "用户词典";
                items.add(it);
            }
            List<OnlineDict.Entry> hits = dict.query(q, 40);
            for (OnlineDict.Entry e : hits) {
                boolean dup = false;
                for (Item it : items) {
                    if (it.word.equals(e.word)) {
                        dup = true;
                        break;
                    }
                }
                if (dup) continue;
                Item it = new Item();
                it.word = e.word;
                String sub = e.subtitle();
                it.sub = sub.length() > 0 ? sub : (e.lang + " 词典");
                items.add(it);
            }
        } else {
            for (UserDict.Row r : userDict.rows(null)) {
                Item it = new Item();
                it.word = r.word;
                it.sub = "常用 · " + r.freq + " 次";
                it.freq = r.freq;
                items.add(it);
            }
            if (items.isEmpty()) {
                Item it = new Item();
                it.word = "还没有常用词";
                it.sub = "打几个词，它们会自动记进用户词典";
                items.add(it);
            }
        }
        return items;
    }

    private static int cellColor(Context c) {
        return Ui.night(c) ? 0xFF2B2E36 : 0xFFFFFFFF;
    }

    private static TextView chip(Context c, String text, int color) {
        TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextSize(12f);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER);
        int ph = (int) Ui.dp(c, 9);
        int pv = (int) Ui.dp(c, 4);
        tv.setPadding(ph, pv, ph, pv);
        tv.setBackground(Ui.roundRect(cellColor(c), Ui.dp(c, 12)));
        tv.setClickable(true);
        return tv;
    }
}
