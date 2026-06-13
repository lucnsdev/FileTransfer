package lucns.filetransfer;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.TextView;

import lucns.filetransfer.services.MainService;
import lucns.filetransfer.services.ServiceController;
import lucns.filetransfer.utils.Notify;
import lucns.filetransfer.utils.Prefs;
import lucns.filetransfer.utils.Utils;

import java.io.File;

public class MainActivity extends Activity {

    private MainService mainService;

    private TextView textView;
    private Button buttonServer, button;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

        View.OnClickListener onClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Utils.vibrate();
                if (v.getId() == R.id.buttonServer) {
                    if (mainService.isRunning()) {
                        buttonServer.setText(R.string.start);
                        mainService.stopServer();
                    } else {
                        buttonServer.setText(R.string.stop);
                        mainService.startServer();
                    }
                }
            }
        };

        textView = findViewById(R.id.textView);
        buttonServer = findViewById(R.id.buttonServer);
        buttonServer.setOnClickListener(onClickListener);
        button = findViewById(R.id.button);
        button.setOnClickListener(onClickListener);

        CheckBox checkBox = findViewById(R.id.checkBox);
        checkBox.setChecked(Prefs.getBoolean("auto_start"));
        checkBox.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                Prefs.setBoolean("auto_start", isChecked);
                if (isChecked && !mainService.isRunning()) {
                    Utils.vibrate();
                    buttonServer.setText(R.string.stop);
                    mainService.startServer();
                }
            }
        });

        ServiceController.getInstance(this, new ServiceController.OnServiceAvailableListener() {
            @Override
            public void onAvailable(MainService mainService) {
                MainActivity.this.mainService = mainService;
                mainService.setCallback(callback);
                if (Prefs.getBoolean("auto_start") && !mainService.isRunning())
                    mainService.startServer();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mainService != null) mainService.setCallback(null);
    }

    private final Server.Callback callback = new Server.Callback() {

        @Override
        public void onAvailable(String host) {
            textView.setText(host);
            buttonServer.setText(mainService.isRunning() ? R.string.stop : R.string.start);
        }

        @Override
        public void onReceive(String data) {
            Notify.showLongToast("Received: " + data);
        }

        @Override
        public void onClosed() {
            textView.setText("");
            buttonServer.setText(R.string.start);
        }
    };
}
