package lucns.filetransfer.services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.TaskStackBuilder;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.widget.RemoteViews;

import lucns.filetransfer.MainActivity;
import lucns.filetransfer.R;

public class MainNotification {

    public interface OnNotificationClick {
        void onButtonClick();
    }

    public static final int CODE = 1234;
    private final String BUTTON_CLICK = "button_click";

    private final Context context;
    private final OnNotificationClick callback;
    private final NotificationManager notificationManager;
    private Notification notification;
    private boolean isShowing;

    public MainNotification(Context context, OnNotificationClick callback) {
        this.context = context;
        this.callback = callback;

        notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        createChannels();
    }

    private void createChannels() {
        NotificationChannel builderChannel = new NotificationChannel(context.getString(R.string.app_name), context.getString(R.string.app_name), NotificationManager.IMPORTANCE_DEFAULT);
        builderChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        builderChannel.enableLights(false);
        builderChannel.enableVibration(false);
        builderChannel.setSound(null, null);
        notificationManager.createNotificationChannel(builderChannel);
    }

    public Notification getNotification() {
        return notification;
    }

    public void show(String title, String detail) {
        isShowing = true;
        Intent resultIntent = new Intent(context, MainActivity.class);
        TaskStackBuilder stackBuilder = TaskStackBuilder.create(context);
        stackBuilder.addNextIntentWithParentStack(resultIntent);

        Notification.Builder builder;
        builder = new Notification.Builder(context, context.getString(R.string.app_name));
        builder.setAutoCancel(false);
        builder.setOngoing(true);
        builder.setShowWhen(true);
        builder.setColorized(false);
        builder.setTicker(detail == null ? context.getString(R.string.app_name) : detail);
        builder.setContentTitle(title);
        if (detail != null) builder.setContentText(detail);
        builder.setSmallIcon(R.drawable.icon_file);
        builder.setCategory(Notification.CATEGORY_SERVICE);
        builder.setContentIntent(stackBuilder.getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        PendingIntent pendingIntent;
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.TIRAMISU) {
            pendingIntent = PendingIntent.getBroadcast(context, CODE, new Intent(BUTTON_CLICK), PendingIntent.FLAG_IMMUTABLE);
        } else {
            pendingIntent = PendingIntent.getBroadcast(context, CODE, new Intent(BUTTON_CLICK), PendingIntent.FLAG_UPDATE_CURRENT);
        }
        builder.addAction(new Notification.Action.Builder(Icon.createWithResource(context, R.drawable.icon_close_18), context.getString(R.string.close), pendingIntent).build());
        /*
        RemoteViews root = new RemoteViews(context.getPackageName(), R.layout.notification);
        root.setTextViewText(R.id.textTitle, title);
        root.setImageViewBitmap(R.id.appIcon, tintBitmap(R.drawable.icon_file, Color.valueOf(context.getColor(R.color.main_normal))));
        if (detail != null) root.setTextViewText(R.id.textDetail, detail);
        builder.setCustomContentView(root);
        */

        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(BUTTON_CLICK);
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        } catch (Exception ignore) {
        }

        notification = builder.build();
        notificationManager.notify(CODE, notification);
    }

    public void hide() {
        isShowing = false;
        notificationManager.cancel(CODE);
        try {
            context.unregisterReceiver(receiver);
        } catch (Exception ignore) {
        }
    }

    public void cancelAll() {
        isShowing = false;
        hide();
        notificationManager.cancelAll();
    }

    public Bitmap tintBitmap(int id, Color target) {
        Drawable drawable = context.getDrawable(id);
        Bitmap bitmap = Bitmap.createBitmap(drawable.getIntrinsicWidth(),drawable.getIntrinsicHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);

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

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent == null || intent.getAction() == null ? "" : intent.getAction();
            hide();
            if (action.equals(BUTTON_CLICK)) callback.onButtonClick();
        }
    };
}
