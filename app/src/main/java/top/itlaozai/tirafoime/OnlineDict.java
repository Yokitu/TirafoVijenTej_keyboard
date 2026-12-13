package top.itlaozai.tirafoime;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 网上词典。
 *
 * 每个语言一个文件，取「地址 + 语言-dictionary.json」：
 *   .../Tirvod/magicfont/tirafo-dictionary.json
 *   .../Tirvod/magicfont/en-dictionary.json
 *   .../Tirvod/magicfont/zh-dictionary.json
 *
 * 行为：先读本地缓存（没有就用内置 assets/dict），界面立刻可用；
 * 然后后台按需刷新，刷新失败就当无事发生，不打扰用户。
 */
public final class OnlineDict {

    private static final String TAG = "TirafoDict";
    private static final long STALE_MS = 6L * 60L * 60L * 1000L;

    public static final class Entry {
        public String lang = "";
        public String word = "";
        public String norm = "";
        public String reading = "";
        public String pos = "";
        public String zh = "";
        public String en = "";
        public String note = "";
        public String tags = "";
        public int freq = 0;

        /** 词典弹窗里的一行副标题 */
        public String subtitle() {
            StringBuilder sb = new StringBuilder();
            if (pos.length() > 0) sb.append(pos).append(' ');
            if (reading.length() > 0) sb.append('[').append(reading).append("] ");
            if (zh.length() > 0) sb.append(zh);
            if (en.length() > 0) {
                if (sb.length() > 0) sb.append("  ");
                sb.append(en);
            }
            if (note.length() > 0) {
                if (sb.length() > 0) sb.append("  ");
                sb.append('(').append(note).append(')');
            }
            return sb.toString();
        }
    }

    private final Context app;
    private final Prefs prefs;
    private final GlyphTable glyphs;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final Object lock = new Object();
    private final Map<String, TreeMap<String, Entry>> index = new LinkedHashMap<String, TreeMap<String, Entry>>();
    private final Map<String, TreeMap<String, Entry>> byReading = new LinkedHashMap<String, TreeMap<String, Entry>>();
    private final Map<String, Integer> counts = new LinkedHashMap<String, Integer>();

    private volatile boolean ready;
    private volatile boolean loading;
    private volatile String lastError = "";

    public OnlineDict(Context c) {
        this.app = c.getApplicationContext();
        this.prefs = Prefs.of(c);
        this.glyphs = GlyphTable.get(c);
    }

    public boolean isReady() {
        return ready;
    }

    public int total() {
        int n = 0;
        synchronized (lock) {
            for (Integer v : counts.values()) n += v.intValue();
        }
        return n;
    }

    public String status() {
        StringBuilder sb = new StringBuilder();
        synchronized (lock) {
            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                if (sb.length() > 0) sb.append("  ·  ");
                sb.append(e.getKey()).append(' ').append(e.getValue());
            }
        }
        if (sb.length() == 0) return lastError.length() > 0 ? lastError : "尚未加载";
        if (lastError.length() > 0) sb.append("\n").append(lastError);
        return sb.toString();
    }

    /** 先本地后网络；onDone 可为 null，回调在主线程。 */
    public void loadAsync(final Runnable onDone) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                loading = true;
                try {
                    String[] langs = prefs.langs().split(",");
                    for (String raw : langs) {
                        String lang = raw.trim();
                        if (lang.length() == 0) continue;
                        String json = readCache(lang);
                        if (json == null) json = readAsset(lang);
                        if (json != null) rebuild(lang, json);
                        if (needNetwork(lang)) {
                            String fresh = fetch(prefs.dictBase() + lang + "-dictionary.json", cacheFile(lang));
                            if (fresh != null) rebuild(lang, fresh);
                        }
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "load failed: " + t);
                } finally {
                    ready = true;
                    loading = false;
                }
                if (onDone != null) main.post(onDone);
            }
        }, "tirafo-dict-load").start();
    }

    /** 强制重下（设置页的「立即刷新」）。 */
    public void refreshAsync(final Runnable onDone) {
        if (loading) {
            if (onDone != null) main.post(onDone);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                loading = true;
                StringBuilder err = new StringBuilder();
                try {
                    String[] langs = prefs.langs().split(",");
                    for (String raw : langs) {
                        String lang = raw.trim();
                        if (lang.length() == 0) continue;
                        String fresh = fetch(prefs.dictBase() + lang + "-dictionary.json", cacheFile(lang));
                        if (fresh != null) {
                            rebuild(lang, fresh);
                        } else {
                            String cached = readCache(lang);
                            if (cached != null) {
                                rebuild(lang, cached);
                                if (err.length() > 0) err.append("；");
                                err.append(lang).append(" 用缓存");
                            } else if (err.length() > 0) {
                                err.append("；").append(lang).append(" 拿不到");
                            } else {
                                err.append(lang).append(" 拿不到");
                            }
                        }
                    }
                } catch (Throwable t) {
                    err.append("刷新失败");
                } finally {
                    lastError = err.toString();
                    ready = true;
                    loading = false;
                }
                if (onDone != null) main.post(onDone);
            }
        }, "tirafo-dict-refresh").start();
    }

    // ---------------------------------------------------------------- 查询

    /** 前缀 + 读音前缀，精确命中排最前，其次按频次和词长。 */
    public List<Entry> query(String q, int limit) {
        List<Entry> out = new ArrayList<Entry>();
        String norm = glyphs.normalize(q == null ? "" : q.trim());
        if (norm.length() == 0) return out;
        // 读音查询要忽略空格、连字符：打 "nihao" 也要能查到 "ni hao"
        String rn = squash(norm);

        HashSet<String> seen = new HashSet<String>();
        synchronized (lock) {
            for (Map.Entry<String, TreeMap<String, Entry>> e : index.entrySet()) {
                collect(e.getValue(), norm, limit, out, seen);
                TreeMap<String, Entry> r = byReading.get(e.getKey());
                if (r != null) collect(r, rn, limit, out, seen);
            }
        }
        final String normNow = norm;
        Collections.sort(out, new Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                boolean ea = a.norm.equals(normNow);
                boolean eb = b.norm.equals(normNow);
                if (ea != eb) return ea ? -1 : 1;
                if (a.freq != b.freq) return b.freq - a.freq;
                return a.word.length() - b.word.length();
            }
        });
        if (out.size() > limit) return new ArrayList<Entry>(out.subList(0, limit));
        return out;
    }

    /** 去掉空格、连字符、撑号等分隔符，专供读音索引使用。 */
    private static String squash(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '-' || c == '\'' || c == '\u00b7' || c == '\u2019') continue;
            sb.append(c);
        }
        return sb.toString();
    }

    private void collect(TreeMap<String, Entry> map, String prefix, int limit,
                         List<Entry> out, HashSet<String> seen) {
        if (map == null || map.isEmpty()) return;
        java.util.NavigableMap<String, Entry> tail = map.tailMap(prefix, true);
        int guard = 0;
        for (Map.Entry<String, Entry> e : tail.entrySet()) {
            if (!e.getKey().startsWith(prefix)) break;
            Entry v = e.getValue();
            String key = v.lang + "\u0001" + v.word;
            if (seen.add(key)) out.add(v);
            if (++guard > limit) break;
        }
    }

    // ---------------------------------------------------------------- 解析

    private void rebuild(String lang, String json) {
        TreeMap<String, Entry> map = new TreeMap<String, Entry>();
        TreeMap<String, Entry> rm = new TreeMap<String, Entry>();
        try {
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("entries");
            if (arr == null) {
                JSONObject obj = root.optJSONObject("entries");
                if (obj != null) arr = new JSONArray().put(obj);
            }
            int n = arr == null ? 0 : arr.length();
            for (int i = 0; i < n; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Entry e = parseEntry(o, lang);
                if (e.word.length() == 0) continue;
                if (!map.containsKey(e.norm)) map.put(e.norm, e);
                if (e.reading.length() > 0) {
                    String rn = squash(glyphs.normalize(e.reading));
                    if (rn.length() > 0 && !rm.containsKey(rn)) rm.put(rn, e);
                }
                JSONArray alias = o.optJSONArray("alias");
                for (int k = 0; alias != null && k < alias.length(); k++) {
                    String a = alias.optString(k, "").trim();
                    if (a.length() == 0) continue;
                    String an = glyphs.normalize(a);
                    if (an.length() > 0 && !map.containsKey(an)) {
                        Entry copy = e;
                        map.put(an, copy);
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "parse " + lang + " failed: " + t);
        }
        synchronized (lock) {
            if (map.isEmpty()) {
                counts.put(lang, Integer.valueOf(0));
            } else {
                index.put(lang, map);
                byReading.put(lang, rm);
                counts.put(lang, Integer.valueOf(map.size()));
            }
        }
    }

    private Entry parseEntry(JSONObject o, String lang) {
        Entry e = new Entry();
        e.lang = lang;
        e.word = o.optString("word", "").trim();
        e.norm = glyphs.normalize(e.word);
        e.reading = o.optString("reading", o.optString("ipa", "")).trim();
        e.pos = o.optString("pos", "").trim();
        e.freq = o.optInt("freq", 0);
        e.note = o.optString("note", "").trim();

        StringBuilder zh = new StringBuilder();
        StringBuilder en = new StringBuilder();

        JSONArray senses = o.optJSONArray("senses");
        if (senses == null) {
            JSONObject m = o.optJSONObject("meanings");
            if (m != null) {
                appendText(zh, m.opt("zh"));
                appendText(en, m.opt("en"));
            }
        } else {
            for (int i = 0; i < senses.length(); i++) {
                Object raw = senses.opt(i);
                if (raw instanceof JSONObject) {
                    JSONObject s = (JSONObject) raw;
                    appendText(zh, s.opt("zh"));
                    appendText(en, s.opt("en"));
                    if (e.note.length() == 0) e.note = s.optString("note", "").trim();
                } else if (raw != null) {
                    String s = String.valueOf(raw).trim();
                    if (isLatinLang(lang)) appendSeg(zh, s); else appendSeg(en, s);
                }
            }
        }
        e.zh = zh.toString();
        e.en = en.toString();

        JSONArray tags = o.optJSONArray("tags");
        if (tags != null) {
            StringBuilder tb = new StringBuilder();
            for (int i = 0; i < tags.length(); i++) {
                String t = tags.optString(i, "");
                if (t.length() == 0) continue;
                if (tb.length() > 0) tb.append(' ');
                tb.append(t);
            }
            e.tags = tb.toString();
        }
        return e;
    }

    private static boolean isLatinLang(String lang) {
        return !"zh".equalsIgnoreCase(lang);
    }

    private static void appendText(StringBuilder sb, Object v) {
        if (v == null) return;
        if (v instanceof JSONArray) {
            JSONArray a = (JSONArray) v;
            for (int i = 0; i < a.length(); i++) appendSeg(sb, a.optString(i, ""));
        } else {
            appendSeg(sb, String.valueOf(v));
        }
    }

    private static void appendSeg(StringBuilder sb, String s) {
        String t = s == null ? "" : s.trim();
        if (t.length() == 0) return;
        if (sb.length() > 0) sb.append('；');
        sb.append(t);
    }

    // ---------------------------------------------------------------- 存储

    public File cacheFile(String lang) {
        return new File(app.getFilesDir(), "dict-" + lang + ".json");
    }

    private boolean needNetwork(String lang) {
        File f = cacheFile(lang);
        if (!f.exists() || f.length() < 16) return true;
        return System.currentTimeMillis() - f.lastModified() > STALE_MS;
    }

    private String readCache(String lang) {
        File f = cacheFile(lang);
        if (!f.exists() || f.length() < 16) return null;
        return readFile(f);
    }

    private String readAsset(String lang) {
        InputStream in = null;
        try {
            in = app.getAssets().open("dict/" + lang + ".json");
            ByteArrayOutputStream bos = new ByteArrayOutputStream(64 * 1024);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), "UTF-8");
        } catch (IOException e) {
            return null;
        } finally {
            FontStore.close(in);
        }
    }

    private String readFile(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            InputStreamReader r = new InputStreamReader(in, "UTF-8");
            StringBuilder sb = new StringBuilder((int) Math.max(64, f.length()));
            char[] buf = new char[8192];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            FontStore.close(in);
        }
    }

    private String fetch(String url, File saveTo) {
        HttpURLConnection conn = null;
        try {
            URL u = new URL(url);
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "TirafoIME/1.0 (+https://tiry.itlaozai.top)");
            int code = conn.getResponseCode();
            if (code != 200) return null;
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream(256 * 1024);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            byte[] data = bos.toByteArray();
            if (data.length < 16) return null;
            String text = new String(data, "UTF-8");
            if (text.trim().length() == 0) return null;
            writeFile(saveTo, data);
            return text;
        } catch (Throwable t) {
            Log.w(TAG, "fetch failed: " + url + " / " + t);
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void writeFile(File f, byte[] data) {
        OutputStream os = null;
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            os = new FileOutputStream(f);
            os.write(data);
            os.flush();
        } catch (Throwable ignored) {
        } finally {
            FontStore.close(os);
        }
    }
}
