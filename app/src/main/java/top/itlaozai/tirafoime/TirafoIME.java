package top.itlaozai.tirafoime;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 输入法服务本体。
 *
 * 负责：键盘界面的拼装、composing（正在输入的词）、候选栏、
 * 映射 / 私用区两种模式的切换、字符转换、字形面板、词典面板。
 */
public class TirafoIME extends android.inputmethodservice.InputMethodService
        implements KeyboardView.Callback {

    private static final int MAX_CANDIDATES = 12;

    private Prefs prefs;
    private GlyphTable glyphs;
    private UserDict userDict;
    private OnlineDict dict;
    private Typeface glyphFace;

    private LinearLayout root;
    private KeyboardView keyboard;
    private LinearLayout candidateBox;
    private TextView modeChip;
    private TextView dictChip;

    private final StringBuilder composing = new StringBuilder();
    private final List<String> candidates = new ArrayList<String>();

    private View panel;
    private ViewGroup.LayoutParams keyboardParams;

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = Prefs.of(this);
        glyphs = GlyphTable.get(this);
        userDict = new UserDict(this);
        dict = new OnlineDict(this);
        glyphFace = FontStore.get(this);
        dict.loadAsync(new Runnable() {
            @Override
            public void run() {
                refreshCandidates();
                updateDictChip();
            }
        });
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    @Override
    public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.panelColor(this));

        root.addView(buildToolbar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(buildCandidateBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        keyboard = new KeyboardView(this);
        keyboard.setCallback(this);
        keyboard.setGlyphFont(glyphFace, glyphs);
        keyboard.setOptions(prefs.fontLabels(), prefs.sound(), prefs.vibrate());
        keyboardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, keyboardHeightPx());
        root.addView(keyboard, keyboardParams);

        updateModeChip();
        updateDictChip();
        return root;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        composing.setLength(0);
        if (keyboard != null) {
            keyboard.setOptions(prefs.fontLabels(), prefs.sound(), prefs.vibrate());
            keyboard.setGlyphFont(glyphFace, glyphs);
        }
        updateModeChip();
        refreshCandidates();
    }

    @Override
    public void onFinishInput() {
        composing.setLength(0);
        super.onFinishInput();
    }

    private int keyboardHeightPx() {
        boolean portrait = getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        int target = (int) Ui.dp(this, portrait ? 250 : 186);
        int cap = (int) (getResources().getDisplayMetrics().heightPixels * 0.5f);
        return Math.min(target, cap);
    }

    private LinearLayout buildToolbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int h = (int) Ui.dp(this, 8);
        int v = (int) Ui.dp(this, 5);
        bar.setPadding(h, v, h, 0);

        modeChip = makeChip("映射");
        modeChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMode();
            }
        });
        bar.addView(modeChip);

        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(0, 1, 1f));

        dictChip = makeChip("词典");
        dictChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDict();
            }
        });
        bar.addView(dictChip);

        TextView gear = makeChip("⚙");
        gear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings();
            }
        });
        bar.addView(gear);

        TextView hide = makeChip("⌄");
        hide.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestHideSelf(0);
            }
        });
        bar.addView(hide);

        return bar;
    }

    private TextView makeChip(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setGravity(Gravity.CENTER);
        int ph = (int) Ui.dp(this, 10);
        int pv = (int) Ui.dp(this, 4);
        tv.setPadding(ph, pv, ph, pv);
        tv.setBackground(Ui.roundRect(chipColor(), Ui.dp(this, 13)));
        tv.setTextColor(Ui.subTextColor(this));
        tv.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = (int) Ui.dp(this, 4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private int chipColor() {
        return Ui.night(this) ? 0xFF2B2E36 : 0xFFFFFFFF;
    }

    private HorizontalScrollView buildCandidateBar() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        candidateBox = new LinearLayout(this);
        candidateBox.setOrientation(LinearLayout.HORIZONTAL);
        candidateBox.setGravity(Gravity.CENTER_VERTICAL);
        int ph = (int) Ui.dp(this, 6);
        int pv = (int) Ui.dp(this, 5);
        candidateBox.setPadding(ph, pv, ph, pv);
        scroll.addView(candidateBox, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private void refreshCandidates() {
        if (candidateBox == null) return;
        candidateBox.removeAllViews();
        candidates.clear();

        String q = composing.toString();
        if (q.length() == 0) {
            TextView hint = new TextView(this);
            hint.setText("映射/私用 · ⇄ 转码 · 字 选字形 · 长按 ⇧ 大写锁定");
            hint.setTextSize(12f);
            hint.setTextColor(Ui.subTextColor(this));
            int ph = (int) Ui.dp(this, 6);
            hint.setPadding(ph, 0, ph, 0);
            candidateBox.addView(hint);
            return;
        }

        candidates.add(q);
        List<String> mine = userDict.candidates(q, 6);
        for (String w : mine) {
            if (!candidates.contains(w)) candidates.add(w);
        }
        List<OnlineDict.Entry> hits = dict.query(q, MAX_CANDIDATES);
        for (OnlineDict.Entry e : hits) {
            if (e.word.length() > 0 && !candidates.contains(e.word) && candidates.size() < MAX_CANDIDATES) {
                candidates.add(e.word);
            }
        }

        for (int i = 0; i < candidates.size(); i++) {
            final String word = candidates.get(i);
            TextView tv = new TextView(this);
            tv.setText(word);
            tv.setTextSize(19f);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            if (glyphFace != null) tv.setTypeface(glyphFace);
            tv.setTextColor(i == 0 ? Ui.accentColor(this) : Ui.textColor(this));
            int ph = (int) Ui.dp(this, 11);
            int pv = (int) Ui.dp(this, 4);
            tv.setPadding(ph, pv, ph, pv);
            tv.setBackground(Ui.roundRect(chipColor(), Ui.dp(this, 12)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = (int) Ui.dp(this, 5);
            tv.setLayoutParams(lp);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pickCandidate(word);
                }
            });
            candidateBox.addView(tv);
        }
    }

    private void pickCandidate(String word) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        composing.setLength(0);
        ic.commitText(word, 1);
        if (prefs.learn()) userDict.learn(word);
        refreshCandidates();
    }

    @Override
    public void onKey(String key) {
        if ("space".equals(key)) {
            doSpace();
        } else if ("back".equals(key)) {
            doBackspace();
        } else if ("enter".equals(key)) {
            doEnter();
        } else if ("glyphs".equals(key)) {
            openGlyphPanel();
        } else if ("convert".equals(key)) {
            doConvert();
        } else {
            doChar(key);
        }
    }

    private void doChar(String key) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        String out = prefs.mode() == Prefs.MODE_PUA ? glyphs.toPua(key) : key;
        if (out.length() == 1 && GlyphTable.isWordChar(out.charAt(0))) {
            composing.append(out);
            ic.setComposingText(composing.toString(), 1);
            refreshCandidates();
        } else {
            if (composing.length() > 0) {
                ic.commitText(composing.toString(), 1);
                if (prefs.learn()) userDict.learn(composing.toString());
                composing.setLength(0);
            }
            ic.commitText(out, 1);
            refreshCandidates();
        }
    }

    private void doSpace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (composing.length() > 0) {
            String word = composing.toString();
            composing.setLength(0);
            ic.commitText(word, 1);
            if (prefs.learn()) userDict.learn(word);
        }
        ic.commitText(" ", 1);
        refreshCandidates();
    }

    private void doBackspace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (composing.length() > 0) {
            composing.deleteCharAt(composing.length() - 1);
            if (composing.length() == 0) {
                ic.finishComposingText();
            } else {
                ic.setComposingText(composing.toString(), 1);
            }
            refreshCandidates();
        } else {
            ic.deleteSurroundingText(1, 0);
        }
    }

    private void doEnter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (composing.length() > 0) {
            String word = composing.toString();
            composing.setLength(0);
            ic.commitText(word, 1);
            if (prefs.learn()) userDict.learn(word);
        }
        if (!sendDefaultEditorAction(true)) {
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER));
        }
        refreshCandidates();
    }

    private void toggleMode() {
        int next = prefs.mode() == Prefs.MODE_PUA ? Prefs.MODE_MAPPING : Prefs.MODE_PUA;
        prefs.setMode(next);
        InputConnection ic = getCurrentInputConnection();
        if (composing.length() > 0 && ic != null) {
            String conv = next == Prefs.MODE_PUA
                    ? glyphs.toPua(composing.toString())
                    : glyphs.toMapping(composing.toString());
            composing.setLength(0);
            composing.append(conv);
            ic.setComposingText(composing.toString(), 1);
        }
        updateModeChip();
        refreshCandidates();
        toast(next == Prefs.MODE_PUA ? "私用区模式" : "映射模式");
    }

    private void updateModeChip() {
        if (modeChip == null) return;
        boolean pua = prefs.mode() == Prefs.MODE_PUA;
        modeChip.setText(pua ? "私用" : "映射");
        modeChip.setTextColor(pua ? 0xFFFFFFFF : Ui.accentColor(this));
        modeChip.setBackground(Ui.roundRect(pua ? Ui.accentColor(this) : chipColor(), Ui.dp(this, 13)));
    }

    private void updateDictChip() {
        if (dictChip == null) return;
        int n = dict.total();
        dictChip.setText(n > 0 ? "词典 " + n : "词典");
    }

    /** ⇄：把光标前的词 / 选中文字 / 正在输入的词，整体转成当前模式的码位。 */
    private void doConvert() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        boolean toPua = prefs.mode() == Prefs.MODE_PUA;

        CharSequence sel = null;
        try {
            sel = ic.getSelectedText(0);
        } catch (Throwable ignored) {
        }
        if (sel != null && sel.length() > 0) {
            String src = sel.toString();
            String out = toPua ? glyphs.toPua(src) : glyphs.toMapping(src);
            ic.commitText(out, 1);
            if (prefs.learn()) userDict.learn(out);
            toast("已转为" + (toPua ? "私用区" : "映射字符") + " · " + out.length() + " 字");
            return;
        }

        if (composing.length() > 0) {
            String src = composing.toString();
            String out = toPua ? glyphs.toPua(src) : glyphs.toMapping(src);
            composing.setLength(0);
            composing.append(out);
            ic.setComposingText(composing.toString(), 1);
            refreshCandidates();
            toast("已转为" + (toPua ? "私用区" : "映射字符"));
            return;
        }

        CharSequence before = ic.getTextBeforeCursor(64, 0);
        String word = trailingWord(before);
        if (word.length() > 0) {
            String out = toPua ? glyphs.toPua(word) : glyphs.toMapping(word);
            ic.deleteSurroundingText(word.length(), 0);
            ic.commitText(out, 1);
            if (prefs.learn()) userDict.learn(out);
            toast("已转为" + (toPua ? "私用区" : "映射字符") + " · " + word.length() + " 字");
            return;
        }
        toast("把光标放在词后面，或先选中一段文字");
    }

    private static String trailingWord(CharSequence s) {
        if (s == null) return "";
        int end = s.length();
        int start = end;
        while (start > 0) {
            char ch = s.charAt(start - 1);
            if (Character.isLetter(ch) || ch == '\'' || ch == '-') {
                start--;
            } else {
                break;
            }
        }
        return s.subSequence(start, end).toString();
    }

    private void showPanel(View view) {
        if (root == null) return;
        if (panel != null) return;
        root.removeView(keyboard);
        panel = view;
        root.addView(view, keyboardParams);
    }

    private void hidePanel() {
        if (root == null || panel == null) return;
        root.removeView(panel);
        panel = null;
        root.addView(keyboard, keyboardParams);
    }

    private void openGlyphPanel() {
        if (root == null) return;
        if (panel != null) {
            hidePanel();
            return;
        }
        View v = GlyphPanel.create(this, glyphs, glyphFace,
                prefs.mode() == Prefs.MODE_PUA,
                new GlyphPanel.Listener() {
                    @Override
                    public void onPick(GlyphTable.Glyph g, boolean puaMode) {
                        String out = GlyphTable.outputOf(g, puaMode);
                        if (out.length() == 0) return;
                        InputConnection ic = getCurrentInputConnection();
                        if (ic != null) {
                            composing.setLength(0);
                            ic.commitText(out, 1);
                        }
                        if (prefs.learn()) userDict.learn(out);
                    }

                    @Override
                    public void onClose() {
                        hidePanel();
                    }
                });
        showPanel(v);
    }

    private void openDict() {
        if (root == null) return;
        if (panel != null) {
            hidePanel();
            return;
        }
        String q = composing.length() > 0 ? composing.toString() : "";
        View v = DictPanel.create(this, dict, userDict, glyphs, glyphFace, q,
                new DictPanel.Listener() {
                    @Override
                    public void onClose() {
                        hidePanel();
                    }

                    @Override
                    public void onPick(String word) {
                        InputConnection ic = getCurrentInputConnection();
                        if (ic != null && word != null && word.length() > 0) {
                            composing.setLength(0);
                            ic.commitText(word, 1);
                            if (prefs.learn()) userDict.learn(word);
                            refreshCandidates();
                        }
                    }
                });
        showPanel(v);
    }

    private void openSettings() {
        try {
            Intent i = new Intent(this, SettingsActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            toast("打不开设置页");
        }
    }

    private void toast(String msg) {
        Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
    }
}
