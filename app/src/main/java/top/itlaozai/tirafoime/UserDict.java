package top.itlaozai.tirafoime;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户词典：本机 SQLite，一个词一行，记使用频次。
 * 打过的词会被自动记住（可在设置里关掉），候选栏据此排序。
 * 匹配一律用 GlyphTable.normalize()，所以映射模式和私用区模式混着打也能命中同一个词。
 */
public final class UserDict {

    private static final String DB_NAME = "userdict.db";
    private static final int DB_VERSION = 1;

    public static final class Row {
        public final long id;
        public final String word;
        public final int freq;

        Row(long id, String word, int freq) {
            this.id = id;
            this.word = word;
            this.freq = freq;
        }
    }

    private final Helper helper;
    private final GlyphTable glyphs;

    public UserDict(Context c) {
        this.helper = new Helper(c.getApplicationContext());
        this.glyphs = GlyphTable.get(c);
    }

    private static final class Helper extends SQLiteOpenHelper {
        Helper(Context c) {
            super(c, DB_NAME, null, DB_VERSION);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE words ("
                    + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "word TEXT NOT NULL,"
                    + "norm TEXT NOT NULL,"
                    + "freq INTEGER NOT NULL DEFAULT 1,"
                    + "updated INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE UNIQUE INDEX idx_words_norm ON words(norm)");
            db.execSQL("CREATE INDEX idx_words_freq ON words(freq)");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            // 目前只有 v1，后续升级在这里做迁移
        }
    }

    /** 记一次使用：有则 +1，无则插入。word 存原样，匹配用 norm。 */
    public void learn(String word) {
        if (word == null) return;
        String w = word.trim();
        if (w.length() == 0 || w.length() > 48) return;
        String norm = glyphs.normalize(w);
        if (norm.length() == 0) return;
        long now = System.currentTimeMillis();
        SQLiteDatabase db = helper.getWritableDatabase();
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT _id FROM words WHERE norm = ? LIMIT 1", new String[]{norm});
            if (c != null && c.moveToFirst()) {
                long id = c.getLong(0);
                db.execSQL("UPDATE words SET freq = freq + 1, updated = ?, word = ? WHERE _id = ?",
                        new Object[]{now, w, id});
            } else {
                ContentValues cv = new ContentValues();
                cv.put("word", w);
                cv.put("norm", norm);
                cv.put("freq", 1);
                cv.put("updated", now);
                db.insert("words", null, cv);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
    }

    /** 前缀候选：按频次优先，最多 limit 条 */
    public List<String> candidates(String prefix, int limit) {
        List<String> out = new ArrayList<String>();
        String norm = glyphs.normalize(prefix);
        if (norm.length() == 0) return out;
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT word FROM words WHERE norm LIKE ? ESCAPE '\\' "
                            + "ORDER BY freq DESC, updated DESC LIMIT " + Math.max(1, limit),
                    new String[]{likePrefix(norm)});
            while (c != null && c.moveToNext()) {
                String w = c.getString(0);
                if (w != null && w.length() > 0) out.add(w);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    public List<Row> rows(String filter) {
        List<Row> out = new ArrayList<Row>();
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = null;
        try {
            String sql = "SELECT _id, word, freq FROM words";
            String[] args = null;
            if (filter != null && filter.trim().length() > 0) {
                sql += " WHERE word LIKE ? ESCAPE '\\'";
                args = new String[]{likePrefix(filter.trim())};
            }
            sql += " ORDER BY freq DESC, updated DESC LIMIT 500";
            c = db.rawQuery(sql, args);
            while (c != null && c.moveToNext()) {
                out.add(new Row(c.getLong(0), c.getString(1), c.getInt(2)));
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    public void add(String word) {
        learn(word);
    }

    public void remove(long id) {
        try {
            helper.getWritableDatabase().delete("words", "_id = ?", new String[]{String.valueOf(id)});
        } catch (Throwable ignored) {
        }
    }

    public void clear() {
        try {
            helper.getWritableDatabase().delete("words", null, null);
        } catch (Throwable ignored) {
        }
    }

    public int count() {
        SQLiteDatabase db = helper.getReadableDatabase();
        Cursor c = null;
        try {
            c = db.rawQuery("SELECT COUNT(*) FROM words", null);
            if (c != null && c.moveToFirst()) return c.getInt(0);
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return 0;
    }

    /** 导出成 [{word, freq}] 的 JSON 文本，便于备份 / 迁移 */
    public String exportJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"format\":\"tirafo-userdict/1\",\"entries\":[");
        List<Row> list = rows(null);
        for (int i = 0; i < list.size(); i++) {
            Row r = list.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"word\":").append(quote(r.word)).append(",\"freq\":").append(r.freq).append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private static String likePrefix(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 4);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '%' || ch == '_' || ch == '\\') sb.append('\\');
            sb.append(ch);
        }
        sb.append('%');
        return sb.toString();
    }
}
