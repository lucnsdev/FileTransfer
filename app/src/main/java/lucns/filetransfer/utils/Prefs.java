package lucns.filetransfer.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.SharedPreferences.Editor;

import lucns.filetransfer.R;

public class Prefs {

    private static final Context context;

    static {
        context = App.getContext();
    }

    private static SharedPreferences getPrefs() {
        return context.getSharedPreferences(context.getString(R.string.app_name), Context.MODE_PRIVATE);
    }

    public static void setDouble(String k, double d) {
        Editor editor = getPrefs().edit();
        editor.putFloat(k, (float) d);
        editor.apply();
    }

    public static double getDouble(String k) {
        return (double) getPrefs().getFloat(k, 0.0F);
    }

    public static void setBoolean(String k, boolean b) {
        Editor editor = getPrefs().edit();
        editor.putBoolean(k, b);
        editor.apply();
    }

    public static boolean getBoolean(String k) {
        return getPrefs().getBoolean(k, false);
    }

    public static void setInt(String k, int i) {
        Editor editor = getPrefs().edit();
        editor.putInt(k, i);
        editor.apply();
    }

    public static int getInt(String k) {
        return getPrefs().getInt(k, -1);
    }

    public static void setString(String k, String s) {
        Editor editor = getPrefs().edit();
        editor.putString(k, s);
        editor.apply();
    }

    public static String getString(String k) {
        return getPrefs().getString(k, "");
    }

    public static boolean exist(String k) {
        return getPrefs().contains(k);
    }
}
