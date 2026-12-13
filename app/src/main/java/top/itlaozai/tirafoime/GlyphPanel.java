package top.itlaozai.tirafoime;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 字形面板：95 个造型全铺出来，点一下就上屏。
 * 面板会顶掉键盘的位置（高度不变），所以不会把 App 界面推上去。
 */
public final class GlyphPanel {

    public interface Listener {
        void onPick(GlyphTable.Glyph g, boolean puaMode);

        void onClose();
    }

    private GlyphPanel() {
    }

    public static View create(final Context c, final GlyphTable table, final Typeface face,
                              boolean puaMode, final Listener listener) {
        final int pad = (int) Ui.dp(c, 6);

        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.panelColor(c));
        root.setPadding(pad, pad, pad, 0);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(c);
        title.setText("字形 · " + table.size() + " 个");
        title.setTextSize(13f);
        title.setTextColor(Ui.subTextColor(c));
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final boolean[] puaRef = new boolean[]{puaMode};
        final TextView modeBtn = chip(c, puaRef[0] ? "插入 私用" : "插入 映射",
                puaRef[0] ? Ui.accentColor(c) : Ui.textColor(c));
        head.addView(modeBtn, marginRight(c, 6));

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

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(true);
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, (int) Ui.dp(c, 4), 0, (int) Ui.dp(c, 4));

        List<GlyphTable.Glyph> all = table.all();
        final List<TextView> mains = new ArrayList<TextView>();

        final int cols = 8;
        LinearLayout row = null;
        int inRow = 0;
        for (int i = 0; i < all.size(); i++) {
            GlyphTable.Glyph g = all.get(i);
            if (row == null || inRow == cols) {
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(0, 0, 0, 0);
                grid.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, (int) Ui.dp(c, 54)));
                inRow = 0;
            }

            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(Ui.roundRect(cellColor(c), Ui.dp(c, 9)));
            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            cellLp.setMargins(2, 2, 2, 2);
            cell.setLayoutParams(cellLp);

            TextView main = new TextView(c);
            main.setGravity(Gravity.CENTER);
            main.setTextSize(21f);
            main.setTextColor(Ui.textColor(c));
            if (face != null) main.setTypeface(face);
            main.setText(GlyphTable.labelOf(g));

            TextView sub = new TextView(c);
            sub.setGravity(Gravity.CENTER);
            sub.setTextSize(8f);
            sub.setTextColor(Ui.subTextColor(c));
            sub.setText(g.pua >= 0 ? String.format("%04X", g.pua) : "·");
            sub.setSingleLine(true);

            cell.addView(main);
            cell.addView(sub);

            final GlyphTable.Glyph gg = g;
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    listener.onPick(gg, puaRef[0]);
                }
            });

            mains.add(main);
            row.addView(cell);
            inRow++;
        }

        if (row != null && inRow > 0 && inRow < cols) {
            for (int i = inRow; i < cols; i++) {
                View blank = new View(c);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                lp.setMargins(2, 2, 2, 2);
                row.addView(blank, lp);
            }
        }

        scroll.addView(grid, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        modeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                puaRef[0] = !puaRef[0];
                modeBtn.setText(puaRef[0] ? "插入 私用" : "插入 映射");
                modeBtn.setTextColor(puaRef[0] ? Ui.accentColor(c) : Ui.textColor(c));
            }
        });

        return root;
    }

    private static int cellColor(Context c) {
        return Ui.night(c) ? 0xFF2B2E36 : 0xFFFFFFFF;
    }

    private static LinearLayout.LayoutParams marginRight(Context c, float dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = (int) Ui.dp(c, dp);
        return lp;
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
