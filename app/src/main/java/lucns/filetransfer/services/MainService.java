package lucns.filetransfer.services;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

import lucns.filetransfer.R;
import lucns.filetransfer.Server;
import lucns.filetransfer.utils.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainService extends TileService {

    public class LocalBinder extends Binder {
        public MainService getServiceInstance() {
            return MainService.this;
        }
    }

    public static final String START_FOREGROUND = "foreground";

    private LocalBinder iBinder;
    private MainNotification notification;
    private Server server;
    private boolean isForeground;
    private Tile tile;
    private Server.Callback callback;
    private PowerManager.WakeLock wakeLock;

    private ClipboardManager clipboard;

    public boolean isRunning() {
        return server.isRunning();
    }

    public void startServer() {
        Intent intent = new Intent(this, MainService.class);
        intent.putExtra(MainService.START_FOREGROUND, true);
        startForegroundService(intent);

        wakeLock.acquire(10 * 60 * 1000);
        server.start();
        updateTile();

        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.addPrimaryClipChangedListener(clipBoardListener);
        clipBoardListener.onPrimaryClipChanged();
    }

    public void stopServer() {

        clipboard.removePrimaryClipChangedListener(clipBoardListener);
        updateTile();
        if (wakeLock.isHeld()) wakeLock.release();
        server.stop();
        updateTile();
        stopForeground(true);
        notification.cancelAll();
    }

    private final ClipboardManager.OnPrimaryClipChangedListener clipBoardListener = new ClipboardManager.OnPrimaryClipChangedListener() {
        @Override
        public void onPrimaryClipChanged() {
            /*
            *  NOT WORKING
            * Android 10 security privacy prevents read clipboard on background!
            **/
            ClipData clipData = clipboard.getPrimaryClip();
            if (clipData == null || clipData.getItemCount() == 0) return;
            String text = clipData.getItemAt(0).getText().toString();
            if (text.isEmpty()) return;
            server.setClipboard(text);
        }
    };

    public void setCallback(Server.Callback callback) {
        this.callback = callback;
        if (callback != null && server.isRunning()) callback.onAvailable(server.getHost());
    }

    public void setClipboard(String text) {
        server.setClipboard(text);
    }

    public boolean isForeground() {
        return isForeground;
    }

    @Override
    public IBinder onBind(Intent intent) {
        if (intent.hasExtra("get_instance")) {
            Log.d("Lucas", "bind from app");
            return iBinder;
        }
        Log.d("Lucas", "bind from system");
        return super.onBind(intent);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d("lucas", "onCreate");
        iBinder = new LocalBinder();
        notification = new MainNotification(this, new MainNotification.OnNotificationClick() {
            @Override
            public void onButtonClick() {
                stopServer();
                if (callback != null) callback.onClosed();
            }
        });
        server = new Server();
        server.setCallback(new Server.Callback() {
            @Override
            public void onAvailable(String host) {
                notification.show(String.format(Locale.getDefault(), getString(R.string.server_running_at), " " + server.getHost()), null);
                if (callback != null) callback.onAvailable(host);
            }

            @Override
            public void onReceive(String data) {
                if (callback != null) callback.onReceive(data);
            }

            @Override
            public void onClosed() {
                stopServer();
                if (callback != null) callback.onClosed();
            }
        });

        clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (tile == null) tile = getQsTile();

        PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Service:SyncService");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        iBinder = null;
        isForeground = false;
        stopServer();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra(START_FOREGROUND) && intent.getBooleanExtra(START_FOREGROUND, false)) {
            isForeground = true;
            //notification.show(getString(R.string.server_starting), getString(R.string.touch_stop));
            notification.show(String.format(Locale.getDefault(), getString(R.string.server_running_at), " " + server.getHost()), null);
            startForeground(MainNotification.CODE, notification.getNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        }
        return super.onStartCommand(intent, flags, startId);
    }

    private void updateTile() {
        if (tile == null) tile = getQsTile();
        if (tile == null) return;
        tile.setState(isRunning() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }

    @Override
    public void onTileAdded() {
        Log.d("lucas", "onTileAdded");
        if (tile == null) tile = getQsTile();
        updateTile();
    }

    @Override
    public void onTileRemoved() {
        Log.d("lucas", "onTileRemoved");
    }

    @Override
    public void onStartListening() {
        if (tile == null) tile = getQsTile();
        Log.d("lucas", "onStartListening");
        updateTile();
    }

    @Override
    public void onStopListening() {
        if (tile == null) tile = getQsTile();
        Log.d("lucas", "onStopListening");
        updateTile();
    }

    @Override
    public void onClick() {
        if (server.isRunning()) {
            stopServer();
            if (callback != null) callback.onClosed();
        }
        else startServer();
    }
}
