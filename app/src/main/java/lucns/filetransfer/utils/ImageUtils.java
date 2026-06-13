package lucns.filetransfer.utils;

import android.content.Context;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;

import java.io.IOException;

public class ImageUtils {

    public static final int WIDTH = Resources.getSystem().getDisplayMetrics().widthPixels;
    public static final int HEIGHT = Resources.getSystem().getDisplayMetrics().heightPixels;

    private static Context context;

    static {
        init();
    }

    private static void init() {
        context = App.getContext();
    }

    public static StateListDrawable getStatePressed(int size, int normal, int pressed) {
        return getStatePressed(size, size, normal, pressed);
    }

    public static StateListDrawable getStatePressed(int w, int h, int normal, int pressed) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, getDrawable(w, h, pressed));
        states.addState(new int[0], getDrawable(w, h, normal));
        return states;
    }

    public static StateListDrawable getStateActivated(int size, int normal, int pressed, int activated_normal, int activated_pressed) {
        return getStateActivated(size, size, normal, pressed, activated_normal, activated_pressed);
    }

    public static StateListDrawable getStateActivated(int w, int h, int normal, int pressed, int activated_normal, int activated_pressed) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_activated, android.R.attr.state_pressed}, getDrawable(w, h, activated_pressed));
        states.addState(new int[]{android.R.attr.state_activated}, getDrawable(w, h, activated_normal));
        states.addState(new int[]{-android.R.attr.state_activated, android.R.attr.state_pressed}, getDrawable(w, h, pressed));
        states.addState(new int[]{-android.R.attr.state_activated}, getDrawable(w, h, normal));
        states.addState(new int[]{android.R.attr.state_pressed}, getDrawable(w, h, pressed));
        states.addState(new int[0], getDrawable(w, h, normal));
        return states;
    }

    public static StateListDrawable getStateActivatedSelected(int w, int h, int normal, int pressed, int activated_normal, int activated_pressed, int selected_normal, int selected_pressed) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_activated, android.R.attr.state_pressed}, getDrawable(w, h, activated_pressed));
        states.addState(new int[]{android.R.attr.state_activated}, getDrawable(w, h, activated_normal));
        states.addState(new int[]{android.R.attr.state_selected, android.R.attr.state_pressed}, getDrawable(w, h, selected_pressed));
        states.addState(new int[]{android.R.attr.state_selected}, getDrawable(w, h, selected_normal));
        states.addState(new int[]{-android.R.attr.state_activated, android.R.attr.state_pressed}, getDrawable(w, h, pressed));
        states.addState(new int[]{-android.R.attr.state_activated}, getDrawable(w, h, normal));
        states.addState(new int[]{android.R.attr.state_pressed}, getDrawable(w, h, pressed));
        states.addState(new int[0], getDrawable(w, h, normal));
        return states;
    }

    public static StateListDrawable getDisabledState(int size, int disabled, int normal) {
        return getDisabledState(size, size, disabled, normal);
    }

    public static StateListDrawable getDisabledState(int w, int h, int disabled, int normal) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_activated, android.R.attr.state_pressed}, getDrawable(w, h, normal));
        states.addState(new int[]{android.R.attr.state_activated}, getDrawable(w, h, normal));
        states.addState(new int[]{-android.R.attr.state_activated}, getDrawable(w, h, disabled));
        states.addState(new int[0], getDrawable(w, h, normal));
        return states;
    }

    public static Drawable getDrawable(int s, String p) {
        try {
            Bitmap image = Bitmap.createScaledBitmap(BitmapFactory.decodeStream(context.getAssets().open(p)), s, s, false);
            return new BitmapDrawable(context.getResources(), image);
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static Drawable getDrawable(int s, int id) {
        return getDrawable(s, s, id);
    }

    public static Drawable getDrawable(int w, int h, int id) {
        return new BitmapDrawable(context.getResources(), getBitmap(w, h, id));
    }

    public static Bitmap getBitmap(int w, int h, int id) {
        return Bitmap.createScaledBitmap(BitmapFactory.decodeResource(context.getResources(), id), w, h, false);
    }

    public static Bitmap resizeBitmap(int w, int h, Bitmap b) {
        return Bitmap.createScaledBitmap(b, w, h, false);
    }

    public static Bitmap getBitmap(int s, int id) {
        return getBitmap(s, s, id);
    }

    public static Bitmap cropCenter(Bitmap srcBmp) {
        if (srcBmp.getWidth() >= srcBmp.getHeight()) {
            srcBmp = Bitmap.createBitmap(srcBmp, srcBmp.getWidth() / 2 - srcBmp.getHeight() / 2, 0, srcBmp.getHeight(), srcBmp.getHeight());
        } else {
            srcBmp = Bitmap.createBitmap(srcBmp, 0, srcBmp.getHeight() / 2 - srcBmp.getWidth() / 2, srcBmp.getWidth(), srcBmp.getWidth());
        }
        return srcBmp;
    }

    public static Bitmap tintBitmap(Bitmap bitmap, int color) {
        return tintBitmap(bitmap, Color.valueOf(context.getColor(color)));
    }

    public static Bitmap tintBitmap(Bitmap bitmap, Color target) {
        Bitmap bitmap2 = bitmap.copy(Bitmap.Config.ARGB_8888, true);
        for (int y = 0; y < bitmap.getHeight(); y++) {
            for (int x = 0; x < bitmap.getWidth(); x++) {
                int color = Color.argb(bitmap2.getColor(x, y).alpha(), target.red(), target.green(), target.blue());
                bitmap2.setPixel(x, y, color);
            }
        }
        bitmap.recycle();
        return bitmap2;
    }

    public static Bitmap blur(Bitmap sentBitmap, float scale, int radius) {
        int width = Math.round(sentBitmap.getWidth() * scale);
        int height = Math.round(sentBitmap.getHeight() * scale);
        sentBitmap = Bitmap.createScaledBitmap(sentBitmap, width, height, false);

        Bitmap bitmap = sentBitmap.copy(sentBitmap.getConfig(), true);

        if (radius < 1) {
            return (null);
        }

        int w = bitmap.getWidth();
        int h = bitmap.getHeight();

        int[] pix = new int[w * h];
        bitmap.getPixels(pix, 0, w, 0, 0, w, h);

        int wm = w - 1;
        int hm = h - 1;
        int wh = w * h;
        int div = radius + radius + 1;

        int r[] = new int[wh];
        int g[] = new int[wh];
        int b[] = new int[wh];
        int rsum, gsum, bsum, x, y, i, p, yp, yi, yw;
        int vmin[] = new int[Math.max(w, h)];

        int divsum = (div + 1) >> 1;
        divsum *= divsum;
        int dv[] = new int[256 * divsum];
        for (i = 0; i < 256 * divsum; i++) {
            dv[i] = (i / divsum);
        }

        yw = yi = 0;

        int[][] stack = new int[div][3];
        int stackpointer;
        int stackstart;
        int[] sir;
        int rbs;
        int r1 = radius + 1;
        int routsum, goutsum, boutsum;
        int rinsum, ginsum, binsum;

        for (y = 0; y < h; y++) {
            rinsum = ginsum = binsum = routsum = goutsum = boutsum = rsum = gsum = bsum = 0;
            for (i = -radius; i <= radius; i++) {
                p = pix[yi + Math.min(wm, Math.max(i, 0))];
                sir = stack[i + radius];
                sir[0] = (p & 0xff0000) >> 16;
                sir[1] = (p & 0x00ff00) >> 8;
                sir[2] = (p & 0x0000ff);
                rbs = r1 - Math.abs(i);
                rsum += sir[0] * rbs;
                gsum += sir[1] * rbs;
                bsum += sir[2] * rbs;
                if (i > 0) {
                    rinsum += sir[0];
                    ginsum += sir[1];
                    binsum += sir[2];
                } else {
                    routsum += sir[0];
                    goutsum += sir[1];
                    boutsum += sir[2];
                }
            }
            stackpointer = radius;

            for (x = 0; x < w; x++) {

                r[yi] = dv[rsum];
                g[yi] = dv[gsum];
                b[yi] = dv[bsum];

                rsum -= routsum;
                gsum -= goutsum;
                bsum -= boutsum;

                stackstart = stackpointer - radius + div;
                sir = stack[stackstart % div];

                routsum -= sir[0];
                goutsum -= sir[1];
                boutsum -= sir[2];

                if (y == 0) {
                    vmin[x] = Math.min(x + radius + 1, wm);
                }
                p = pix[yw + vmin[x]];

                sir[0] = (p & 0xff0000) >> 16;
                sir[1] = (p & 0x00ff00) >> 8;
                sir[2] = (p & 0x0000ff);

                rinsum += sir[0];
                ginsum += sir[1];
                binsum += sir[2];

                rsum += rinsum;
                gsum += ginsum;
                bsum += binsum;

                stackpointer = (stackpointer + 1) % div;
                sir = stack[(stackpointer) % div];

                routsum += sir[0];
                goutsum += sir[1];
                boutsum += sir[2];

                rinsum -= sir[0];
                ginsum -= sir[1];
                binsum -= sir[2];

                yi++;
            }
            yw += w;
        }
        for (x = 0; x < w; x++) {
            rinsum = ginsum = binsum = routsum = goutsum = boutsum = rsum = gsum = bsum = 0;
            yp = -radius * w;
            for (i = -radius; i <= radius; i++) {
                yi = Math.max(0, yp) + x;

                sir = stack[i + radius];

                sir[0] = r[yi];
                sir[1] = g[yi];
                sir[2] = b[yi];

                rbs = r1 - Math.abs(i);

                rsum += r[yi] * rbs;
                gsum += g[yi] * rbs;
                bsum += b[yi] * rbs;

                if (i > 0) {
                    rinsum += sir[0];
                    ginsum += sir[1];
                    binsum += sir[2];
                } else {
                    routsum += sir[0];
                    goutsum += sir[1];
                    boutsum += sir[2];
                }

                if (i < hm) {
                    yp += w;
                }
            }
            yi = x;
            stackpointer = radius;
            for (y = 0; y < h; y++) {
                // Preserve alpha channel: ( 0xff000000 & pix[yi] )
                pix[yi] = (0xff000000 & pix[yi]) | (dv[rsum] << 16) | (dv[gsum] << 8) | dv[bsum];

                rsum -= routsum;
                gsum -= goutsum;
                bsum -= boutsum;

                stackstart = stackpointer - radius + div;
                sir = stack[stackstart % div];

                routsum -= sir[0];
                goutsum -= sir[1];
                boutsum -= sir[2];

                if (x == 0) {
                    vmin[y] = Math.min(y + r1, hm) * w;
                }
                p = x + vmin[y];

                sir[0] = r[p];
                sir[1] = g[p];
                sir[2] = b[p];

                rinsum += sir[0];
                ginsum += sir[1];
                binsum += sir[2];

                rsum += rinsum;
                gsum += ginsum;
                bsum += binsum;

                stackpointer = (stackpointer + 1) % div;
                sir = stack[stackpointer];

                routsum += sir[0];
                goutsum += sir[1];
                boutsum += sir[2];

                rinsum -= sir[0];
                ginsum -= sir[1];
                binsum -= sir[2];

                yi += w;
            }
        }

        bitmap.setPixels(pix, 0, w, 0, 0, w, h);
        return (bitmap);
    }
}
