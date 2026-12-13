package top.itlaozai.tirafoime;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 字形表：由字体本身导出（assets/glyphs.json），
 * 一行记录一个造型 —— 对应的真实字符（可能有多个，比如 A 与 a 共用）、私用区码位、字宽。
 *
 * 两个方向都在这里做：
 *   toPua()     真实字符 → 私用区
 *   toMapping() 私用区 → 真实字符
 */
public final class GlyphTable {

    private static final String TAG = "TirafoGlyph";
    private static final String ASSET = "glyphs.json";

    public static final class Glyph {
        public final int idx;
        public final String name;
        public final String[] chars;
        public final int pua;
        public final float adv;

        Glyph(int idx, String name, String[] chars, int pua, float adv) {
            this.idx = idx;
            this.name = name;
            this.chars = chars;
            this.pua = pua;
            this.adv = adv;
        }

        /** 这个造型有没有真实字符（小猫、圆环这类只有私用区码位） */
        public boolean hasChar() {
            return chars != null && chars.length > 0;
        }

        public String charCode() {
            return pua >= 0 ? String.format("U+%04X", pua) : "";
        }
    }

    private static GlyphTable inst;

    private final List<Glyph> glyphs = new ArrayList<Glyph>();
    private final Map<Integer, Glyph> byChar = new HashMap<Integer, Glyph>();
    private final Map<Integer, Glyph> byPua = new HashMap<Integer, Glyph>();
    private final Set<Integer> supported = new HashSet<Integer>();

    public static synchronized GlyphTable get(Context c) {
        if (inst == null) {
            inst = new GlyphTable();
            inst.load(c);
        }
        return inst;
    }

    private void load(Context c) {
        InputStream in = null;
        try {
            in = c.getAssets().open(ASSET);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(32 * 1024);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            JSONObject root = new JSONObject(new String(bos.toByteArray(), "UTF-8"));
            JSONArray arr = root.optJSONArray("glyphs");
            if (arr == null) return;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                int idx = o.optInt("idx", i);
                String name = o.optString("name", "");
                int pua = o.optInt("pua", -1);
                double adv = o.optDouble("adv", 500);
                JSONArray ca = o.optJSONArray("chars");
                String[] chars = new String[ca == null ? 0 : ca.length()];
                for (int j = 0; j < chars.length; j++) chars[j] = ca.optString(j, "");
                Glyph g = new Glyph(idx, name, chars, pua, (float) adv);
                glyphs.add(g);
                if (pua >= 0) {
                    byPua.put(Integer.valueOf(pua), g);
                    supported.add(Integer.valueOf(pua));
                }
                for (String s : chars) {
                    if (s != null && s.length() > 0) {
                        byChar.put(Integer.valueOf(s.codePointAt(0)), g);
                        supported.add(Integer.valueOf(s.codePointAt(0)));
                    }
                }
            }
            Collections.sort(glyphs, new java.util.Comparator<Glyph>() {
                public int compare(Glyph a, Glyph b) {
                    return a.idx - b.idx;
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "load glyphs failed: " + t);
        } finally {
            FontStore.close(in);
        }
    }

    public List<Glyph> all() {
        return glyphs;
    }

    public int size() {
        return glyphs.size();
    }

    public Glyph byChar(int cp) {
        return byChar.get(Integer.valueOf(cp));
    }

    public Glyph byPua(int cp) {
        return byPua.get(Integer.valueOf(cp));
    }

    public boolean isSupported(int cp) {
        return supported.contains(Integer.valueOf(cp));
    }

    /** 该造型在指定模式下应该输出的那一个字符 */
    public static String outputOf(Glyph g, boolean puaMode) {
        if (puaMode) {
            if (g.pua >= 0) return new String(Character.toChars(g.pua));
            if (g.hasChar()) return g.chars[0];
            return "";
        }
        if (g.hasChar()) return g.chars[0];
        if (g.pua >= 0) return new String(Character.toChars(g.pua));
        return "";
    }

    /** 给面板显示用的标签（优先真实字符，其次私用区） */
    public static String labelOf(Glyph g) {
        if (g.hasChar()) return g.chars[0];
        if (g.pua >= 0) return new String(Character.toChars(g.pua));
        return "";
    }

    public String toPua(String s) {
        if (s == null || s.length() == 0) return s;
        StringBuilder sb = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            int step = Character.charCount(cp);
            Glyph g = byChar.get(Integer.valueOf(cp));
            if (g != null && g.pua >= 0) {
                sb.appendCodePoint(g.pua);
            } else {
                sb.appendCodePoint(cp);
            }
            i += step;
        }
        return sb.toString();
    }

    public String toMapping(String s) {
        if (s == null || s.length() == 0) return s;
        StringBuilder sb = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            int step = Character.charCount(cp);
            Glyph g = byPua.get(Integer.valueOf(cp));
            if (g != null && g.hasChar()) {
                sb.append(g.chars[0]);
            } else {
                sb.appendCodePoint(cp);
            }
            i += step;
        }
        return sb.toString();
    }

    /** 统一成「映射形式 + 小写」，用来做词典和用户词典的匹配 */
    public String normalize(String s) {
        if (s == null) return "";
        String m = toMapping(s);
        return m.toLowerCase(java.util.Locale.ROOT);
    }

    /** 判断一个字符是不是字母（用于决定要不要进 composing） */
    public static boolean isWordChar(int cp) {
        if (cp == '\'' || cp == '-') return true;
        return Character.isLetter(cp);
    }
}
