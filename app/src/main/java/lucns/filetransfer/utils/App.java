package lucns.filetransfer.utils;

import android.app.Application;
import android.content.Context;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.Writer;

public class App extends Application {

    private static Context context;
    //private Thread.UncaughtExceptionHandler uncaughtExceptionHandler;

    public static Context getContext() {
        return context;
    }

    public void onCreate() {
        /*
        uncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                Intent intent = new Intent(App.this, InfoActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
                intent.putExtra("exception", getStackTrace(e));
                ((AlarmManager) getSystemService(ALARM_SERVICE)).set(AlarmManager.ELAPSED_REALTIME_WAKEUP, 1000, PendingIntent.getActivity(App.this, 1234, intent, PendingIntent.FLAG_ONE_SHOT));
                Process.killProcess(Process.myPid());
                System.exit(2);
                uncaughtExceptionHandler.uncaughtException(t, e);
            }
        });
        */
        super.onCreate();
        context = getApplicationContext();
    }

    public String getStackTrace(Throwable t) {
        Writer stringWriter = new StringWriter();
        PrintWriter print = new PrintWriter(stringWriter);
        while (t != null) {
            t.printStackTrace(print);
            t = t.getCause();
        }
        String s = stringWriter.toString();
        print.close();

        if (s == null || s.isEmpty()) s = "Unknown";

        return s;
    }
}
