package lucns.filetransfer.utils;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class AssetExtractor {

    private final AssetManager assets;
    private final String appData;

    public AssetExtractor() {
        Context context = App.getContext();
        assets = context.getAssets();
        appData = context.getExternalFilesDir(null).getPath();
    }

    public void extractAll() {
        try {
            String[] items = assets.list("");
            if (items.length > 0) {
                for (String item : items) copyDirectory(item);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void copyDirectory(String path) {
        try {
            String[] items = assets.list(path);
            if (items.length > 0) {
                for (String item : items) copyFileOrDir(path + "/" + item);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void copyFile(String path) {
        try {
            InputStream in = assets.open(path);
            copyFile(in, path);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void copyFileOrDir(String path) {
        try {
            InputStream in = assets.open(path);
            copyFile(in, path);
        } catch (IOException e) {
            copyDirectory(path);
        }
    }

    private void copyFile(InputStream in, String path) {
        try {
            File nomedia = new File(appData + "/.nomedia");
            if (!nomedia.exists() || nomedia.isDirectory()) nomedia.createNewFile();
            File file = new File(appData + "/" + path);
            // if (file.exists() && file.isFile()) return;

            File folder = file.getParentFile();
            if (!folder.exists() || folder.isFile()) folder.mkdirs();
            if (!file.exists() || file.isDirectory()) file.createNewFile();
            OutputStream out = new FileOutputStream(file);

            byte[] buffer = new byte[1024];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);

            in.close();
            out.flush();
            out.close();
        } catch (IOException e) {
            copyDirectory(path);
        }
    }
}
