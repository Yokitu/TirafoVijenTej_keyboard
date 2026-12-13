package top.itlaozai.tirafoime;

import android.content.Context;
import android.graphics.Typeface;
import android.util.Base64;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * 字体以 base64 文本随包发布（assets/fonts/tirafo.ttf.b64），
 * 首次使用时解码到 cacheDir 再交给 Typeface，避免把二进制塞进 git。
 */
public final class FontStore {

    private static final String TAG = "TirafoFont";
    private static final String ASSET = "fonts/tirafo.ttf.b64";
    private static final String CACHE_NAME = "tirafo-mappingpua.ttf";

    private static Typeface cached;
    private static boolean tried;

    private FontStore() {
    }

    /** 拿不到就返回 null，调用方自己回退到系统字体。 */
    public static synchronized Typeface get(Context c) {
        if (tried) return cached;
        tried = true;
        try {
            File out = new File(c.getCacheDir(), CACHE_NAME);
            if (!out.exists() || out.length() < 1000) {
                byte[] raw = readAsset(c);
                if (raw == null || raw.length == 0) return null;
                byte[] ttf = Base64.decode(raw, Base64.DEFAULT);
                if (ttf == null || ttf.length < 1000) return null;
                writeFile(out, ttf);
            }
            cached = Typeface.createFromFile(out);
        } catch (Throwable t) {
            Log.w(TAG, "load font failed: " + t);
            cached = null;
        }
        return cached;
    }

    private static byte[] readAsset(Context c) {
        InputStream in = null;
        try {
            in = c.getAssets().open(ASSET);
            ByteArrayOutputStream bos = new ByteArrayOutputStream(64 * 1024);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (IOException e) {
            Log.w(TAG, "asset missing: " + ASSET);
            return null;
        } finally {
            close(in);
        }
    }

    private static void writeFile(File f, byte[] data) throws IOException {
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        OutputStream os = null;
        try {
            os = new FileOutputStream(f);
            os.write(data);
            os.flush();
        } finally {
            close(os);
        }
    }

    static void close(java.io.Closeable c) {
        if (c != null) {
            try {
                c.close();
            } catch (IOException ignored) {
            }
        }
    }
}
