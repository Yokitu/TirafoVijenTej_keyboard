package top.itlaozai.tirafoime;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

/** 一些到处都用得到的小工具：dp、日夜配色、圆角背景。 */
public final class Ui {

    private Ui() {
    }

    public static float dp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static int sp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                c.getResources().getDisplayMetrics());
    }

    public static boolean night(Context c) {
        Configuration cfg = c.getResources().getConfiguration();
        return (cfg.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** 键盘面板底色 */
    public static int panelColor(Context c) {
        return night(c) ? 0xFF1B1D22 : 0xFFE9ECF2;
    }

    /** 主要文字色 */
    public static int textColor(Context c) {
        return night(c) ? 0xFFF1F3F7 : 0xFF15171C;
    }

    /** 次要文字色 */
    public static int subTextColor(Context c) {
        return night(c) ? 0xFF9AA3B2 : 0xFF5B6472;
    }

    public static int accentColor(Context c) {
        return night(c) ? 0xFF7FB0FF : 0xFF2F6FE0;
    }

    public static GradientDrawable roundRect(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    public static GradientDrawable roundRect(int color, float radius, int strokeWidth, int strokeColor) {
        GradientDrawable d = roundRect(color, radius);
        d.setStroke(strokeWidth, strokeColor);
        return d;
    }

    /** 把颜色按比例调暗，用于按下态 */
    public static int darken(int color, float factor) {
        int r = (int) (Color.red(color) * factor);
        int g = (int) (Color.green(color) * factor);
        int b = (int) (Color.blue(color) * factor);
        return Color.rgb(Math.min(255, r), Math.min(255, g), Math.min(255, b));
    }
}
