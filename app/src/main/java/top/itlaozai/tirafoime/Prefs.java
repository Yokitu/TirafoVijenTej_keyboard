package top.itlaozai.tirafoime;

import android.content.Context;
import android.content.SharedPreferences;

/** 全部设置项走这里，避免各处写死 key。 */
public final class Prefs {

    public static final int MODE_MAPPING = 0;
    public static final int MODE_PUA = 1;

    public static final String DEFAULT_DICT_BASE =
            "https://raw.githubusercontent.com/Yokitu/TiryWebsite/main/Tirvod/magicfont/";

    /** 默认启用的语言：tirafo 是本体，en/zh 是附带的两个词典 */
    public static final String DEFAULT_LANGS = "tirafo,en,zh";

    private static final String FILE = "tirafo_ime";

    private static final String K_MODE = "mode";
    private static final String K_FONT_LABELS = "font_labels";
    private static final String K_VIBRATE = "vibrate";
    private static final String K_SOUND = "sound";
    private static final String K_LEARN = "learn";
    private static final String K_DICT_BASE = "dict_base";
    private static final String K_LANGS = "langs";

    private final SharedPreferences sp;

    private Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static Prefs of(Context c) {
        return new Prefs(c);
    }

    public int mode() {
        return sp.getInt(K_MODE, MODE_MAPPING);
    }

    public void setMode(int mode) {
        sp.edit().putInt(K_MODE, mode).apply();
    }

    public boolean fontLabels() {
        return sp.getBoolean(K_FONT_LABELS, true);
    }

    public void setFontLabels(boolean v) {
        sp.edit().putBoolean(K_FONT_LABELS, v).apply();
    }

    public boolean vibrate() {
        return sp.getBoolean(K_VIBRATE, true);
    }

    public void setVibrate(boolean v) {
        sp.edit().putBoolean(K_VIBRATE, v).apply();
    }

    public boolean sound() {
        return sp.getBoolean(K_SOUND, true);
    }

    public void setSound(boolean v) {
        sp.edit().putBoolean(K_SOUND, v).apply();
    }

    public boolean learn() {
        return sp.getBoolean(K_LEARN, true);
    }

    public void setLearn(boolean v) {
        sp.edit().putBoolean(K_LEARN, v).apply();
    }

    public String dictBase() {
        String s = sp.getString(K_DICT_BASE, DEFAULT_DICT_BASE);
        if (s == null || s.trim().length() == 0) s = DEFAULT_DICT_BASE;
        if (!s.endsWith("/")) s = s + "/";
        return s;
    }

    public void setDictBase(String v) {
        sp.edit().putString(K_DICT_BASE, v == null ? DEFAULT_DICT_BASE : v.trim()).apply();
    }

    public String langs() {
        String s = sp.getString(K_LANGS, DEFAULT_LANGS);
        return (s == null || s.trim().length() == 0) ? DEFAULT_LANGS : s;
    }

    public void setLangs(String csv) {
        sp.edit().putString(K_LANGS, csv).apply();
    }

    public boolean langEnabled(String lang) {
        String[] parts = langs().split(",");
        for (String p : parts) {
            if (p.trim().equals(lang)) return true;
        }
        return false;
    }
}
