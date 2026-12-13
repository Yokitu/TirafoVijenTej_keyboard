package top.itlaozai.tirafoime;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 26 键键盘本体（自绘）。
 *
 * 行 1  q w e r t y u i o p
 * 行 2   a s d f g h j k l
 * 行 3  Shift z x c v b n m 退格
 * 行 4  123 字 空格 转换 回车
 *
 * 键帽默认用 Tirafo 字体绘制，右上角小字是真实拉丁字符，
 * 免得关上字体后就认不出键位。
 */
public class KeyboardView extends View {

    public interface Callback {
        /** key 可能是：a-z 的字母、单个符号、space/back/enter/glyphs/convert */
        void onKey(String key);
    }

    public static final int LAYOUT_LETTERS = 0;
    public static final int LAYOUT_SYMBOLS = 1;

    private static final int SHIFT_OFF = 0;
    private static final int SHIFT_ONCE = 1;
    private static final int SHIFT_LOCK = 2;

    private static final class Key {
        String label;
        String code;
        float units;
        boolean func;
        final RectF cell = new RectF();
    }

    private final List<Key> keys = new ArrayList<Key>();
    private final List<List<Key>> rows = new ArrayList<List<Key>>();
    private List<Key> cur;

    private final Paint paintKey = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paintHint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmp = new RectF();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Callback cb;
    private GlyphTable glyphs;
    private Typeface glyphFace;

    private boolean useFontLabels = true;
    private boolean sound = true;
    private boolean vibrate = true;

    private int layout = LAYOUT_LETTERS;
    private int shift = SHIFT_OFF;
    private int pressed = -1;
    private boolean longFired;
    private float downX;
    private float downY;
    private int touchSlop;

    private Runnable longPressRunnable;
    private Runnable repeatRunnable;

    private int colorKey;
    private int colorKeyFunc;
    private int colorKeyPressed;
    private int colorLabel;
    private int colorHint;

    public KeyboardView(Context context) {
        super(context);
        init(context);
    }

    public KeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context c) {
        setFocusable(false);
        setClickable(true);
        setHapticFeedbackEnabled(true);
        setSoundEffectsEnabled(true);
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();

        boolean night = Ui.night(c);
        colorKey = night ? 0xFF33363E : 0xFFFBFCFE;
        colorKeyFunc = night ? 0xFF24262C : 0xFFDCE1EA;
        colorKeyPressed = Ui.accentColor(c);
        colorLabel = night ? 0xFFF3F5F9 : 0xFF14161A;
        colorHint = night ? 0xFF8A93A3 : 0xFF8B95A5;

        paintKey.setStyle(Paint.Style.FILL);
        paintLabel.setTextAlign(Paint.Align.CENTER);
        paintLabel.setFakeBoldText(false);
        paintHint.setTextAlign(Paint.Align.LEFT);

        longPressRunnable = new Runnable() {
            @Override
            public void run() {
                onLongPressKey();
            }
        };
        repeatRunnable = new Runnable() {
            @Override
            public void run() {
                if (pressed >= 0 && "back".equals(keys.get(pressed).code)) {
                    if (cb != null) cb.onKey("back");
                    handler.postDelayed(repeatRunnable, 55);
                }
            }
        };
        rebuild();
    }

    public void setCallback(Callback cb) {
        this.cb = cb;
    }

    public void setGlyphFont(Typeface face, GlyphTable table) {
        this.glyphFace = face;
        this.glyphs = table;
        invalidate();
    }

    public void setOptions(boolean fontLabels, boolean soundOn, boolean vibrateOn) {
        this.useFontLabels = fontLabels;
        this.sound = soundOn;
        this.vibrate = vibrateOn;
        invalidate();
    }

    public int getLayout() {
        return layout;
    }

    public void setLayout(int l) {
        if (layout == l) return;
        layout = l;
        pressed = -1;
        rebuild();
        layoutKeys(getWidth(), getHeight());
        invalidate();
    }

    public boolean isShiftLocked() {
        return shift == SHIFT_LOCK;
    }

    private void newRow() {
        cur = new ArrayList<Key>();
        rows.add(cur);
    }

    private void add(String label, String code, float units, boolean func) {
        Key k = new Key();
        k.label = label;
        k.code = code;
        k.units = units;
        k.func = func;
        cur.add(k);
        keys.add(k);
    }

    private void addLetters(String letters) {
        for (int i = 0; i < letters.length(); i++) {
            String s = String.valueOf(letters.charAt(i));
            add(s, s, 1f, false);
        }
    }

    private void rebuild() {
        keys.clear();
        rows.clear();
        if (layout == LAYOUT_LETTERS) {
            newRow();
            addLetters("qwertyuiop");
            newRow();
            addLetters("asdfghjkl");
            newRow();
            add("\u21e7", "shift", 1.5f, true);
            addLetters("zxcvbnm");
            add("\u232b", "back", 1.5f, true);
            newRow();
            add("123", "layout", 1.3f, true);
            add("\u5b57", "glyphs", 1.3f, true);
            add("\u7a7a\u683c", "space", 4.0f, true);
            add("\u21c4", "convert", 1.3f, true);
            add("\u21b5", "enter", 2.1f, true);
        } else {
            newRow();
            addLetters("1234567890");
            newRow();
            add("!", "!", 1f, false);
            add("?", "?", 1f, false);
            add(",", ",", 1f, false);
            add(".", ".", 1f, false);
            add(";", ";", 1f, false);
            add(":", ":", 1f, false);
            add("'", "'", 1f, false);
            add("\"", "\"", 1f, false);
            add("(", "(", 1f, false);
            add(")", ")", 1f, false);
            newRow();
            add("@", "@", 1f, false);
            add("#", "#", 1f, false);
            add("%", "%", 1f, false);
            add("&", "&", 1f, false);
            add("*", "*", 1f, false);
            add("-", "-", 1f, false);
            add("+", "+", 1f, false);
            add("=", "=", 1f, false);
            add("/", "/", 1f, false);
            add("\\", "\\", 1f, false);
            newRow();
            add("ABC", "layout", 1.5f, true);
            add("\u5b57", "glyphs", 1.5f, true);
            add("\u7a7a\u683c", "space", 3.0f, true);
            add("\u232b", "back", 1.5f, true);
            add("\u21b5", "enter", 2.5f, true);
        }
        refreshShiftLabel();
    }

    private void refreshShiftLabel() {
        for (Key k : keys) {
            if ("shift".equals(k.code)) {
                k.label = shift == SHIFT_LOCK ? "\u21ea" : "\u21e7";
            }
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        layoutKeys(w, h);
    }

    private void layoutKeys(int w, int h) {
        if (w <= 0 || h <= 0 || rows.isEmpty()) return;
        Context c = getContext();
        float pad = Ui.dp(c, 4);
        float gap = Ui.dp(c, 3);
        int n = rows.size();
        float availW = w - pad * 2;
        if (availW <= 0) return;
        float unit = availW / 10f;
        float rowH = (h - pad * 2 - gap * (n - 1)) / n;
        if (rowH <= 0) return;

        float y = pad;
        for (List<Key> row : rows) {
            float sum = 0;
            for (Key k : row) sum += k.units;
            float x = pad + (availW - sum * unit) / 2f;
            for (Key k : row) {
                k.cell.set(x, y, x + k.units * unit, y + rowH);
                x += k.units * unit;
            }
            y += rowH + gap;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (keys.isEmpty()) return;
        Context c = getContext();
        float padX = Ui.dp(c, 4) * 0.6f;
        float padY = Ui.dp(c, 3) * 0.5f;
        float radius = Ui.dp(c, 9);

        for (int i = 0; i < keys.size(); i++) {
            Key k = keys.get(i);
            tmp.set(k.cell);
            tmp.inset(padX, padY);
            if (tmp.width() <= 0 || tmp.height() <= 0) continue;

            paintKey.setColor(i == pressed ? colorKeyPressed : (k.func ? colorKeyFunc : colorKey));
            canvas.drawRoundRect(tmp, radius, radius, paintKey);

            drawLabel(canvas, k, i == pressed);
        }
    }

    private void drawLabel(Canvas canvas, Key k, boolean isPressed) {
        boolean single = k.label.length() == 1;
        float cellW = tmp.width();
        float cellH = tmp.height();

        boolean glyphLabel = useFontLabels && glyphFace != null && single
                && isGlyphChar(k.label.charAt(0));

        paintLabel.setTypeface(glyphLabel ? glyphFace : Typeface.DEFAULT);
        paintLabel.setColor(isPressed ? 0xFFFFFFFF : colorLabel);
        float size = single ? Math.min(cellW * 0.62f, cellH * 0.46f)
                : Math.min(cellW * 0.34f, cellH * 0.34f);
        if (!single) size = Math.min(size, Ui.sp(getContext(), 15));
        paintLabel.setTextSize(Math.max(Ui.dp(getContext(), 9), size));

        Paint.FontMetrics fm = paintLabel.getFontMetrics();
        float baseline = tmp.centerY() - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(k.label, tmp.centerX(), baseline, paintLabel);

        if (glyphLabel && k.code.length() == 1) {
            paintHint.setTypeface(Typeface.DEFAULT);
            paintHint.setColor(isPressed ? 0xCCFFFFFF : colorHint);
            paintHint.setTextSize(Math.max(Ui.dp(getContext(), 7), cellW * 0.20f));
            canvas.drawText(k.code, tmp.left + Ui.dp(getContext(), 4),
                    tmp.top + Ui.sp(getContext(), 12), paintHint);
        }
    }

    private boolean isGlyphChar(char ch) {
        if (glyphs == null) return false;
        return glyphs.isSupported(ch);
    }

    private int hit(float x, float y) {
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).cell.contains(x, y)) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                pressed = hit(downX, downY);
                longFired = false;
                if (pressed >= 0) handler.postDelayed(longPressRunnable, 380);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pressed >= 0) {
                    float dx = e.getX() - downX;
                    float dy = e.getY() - downY;
                    if (dx * dx + dy * dy > touchSlop * touchSlop) {
                        int now = hit(e.getX(), e.getY());
                        if (now != pressed) {
                            handler.removeCallbacks(longPressRunnable);
                            stopRepeat();
                            pressed = now;
                            if (pressed >= 0) handler.postDelayed(longPressRunnable, 380);
                            invalidate();
                        }
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(longPressRunnable);
                stopRepeat();
                int idx = pressed;
                pressed = -1;
                invalidate();
                if (idx >= 0 && !longFired) {
                    if (hit(e.getX(), e.getY()) == idx) fire(keys.get(idx));
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPressRunnable);
                stopRepeat();
                pressed = -1;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private void stopRepeat() {
        handler.removeCallbacks(repeatRunnable);
    }

    private void onLongPressKey() {
        if (pressed < 0) return;
        Key k = keys.get(pressed);
        if ("back".equals(k.code)) {
            longFired = true;
            if (cb != null) cb.onKey("back");
            handler.postDelayed(repeatRunnable, 70);
            return;
        }
        if ("shift".equals(k.code)) {
            longFired = true;
            shift = SHIFT_LOCK;
            refreshShiftLabel();
            feedback();
            invalidate();
        }
    }

    private void fire(Key k) {
        feedback();
        String code = k.code;

        if (code.length() == 1 && Character.isLetter(code.charAt(0))) {
            String out = (shift == SHIFT_OFF) ? code : code.toUpperCase(Locale.ROOT);
            if (shift == SHIFT_ONCE) {
                shift = SHIFT_OFF;
                refreshShiftLabel();
                invalidate();
            }
            if (cb != null) cb.onKey(out);
            return;
        }

        if ("shift".equals(code)) {
            shift = (shift == SHIFT_OFF) ? SHIFT_ONCE : (shift == SHIFT_ONCE ? SHIFT_LOCK : SHIFT_OFF);
            refreshShiftLabel();
            invalidate();
            return;
        }

        if ("layout".equals(code)) {
            setLayout(layout == LAYOUT_LETTERS ? LAYOUT_SYMBOLS : LAYOUT_LETTERS);
            return;
        }

        if (cb != null) cb.onKey(code);
    }

    private void feedback() {
        if (vibrate) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
        if (sound) {
            try {
                AudioManager am = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
                if (am != null) am.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, 0.7f);
            } catch (Throwable ignored) {
            }
        }
    }
}
