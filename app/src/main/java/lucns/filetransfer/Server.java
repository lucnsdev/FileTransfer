package lucns.filetransfer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.MediaMetadataRetriever;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.URLConnection;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import lucns.filetransfer.utils.Annotator;
import lucns.filetransfer.utils.App;
import lucns.filetransfer.utils.AssetExtractor;

public class Server {

    public interface Callback {
        void onAvailable(String host);

        void onReceive(String data);

        void onClosed();
    }

    public static final int LOCAL_PORT = 1234;
    private final int THUMB_SIZE = 64;
    private Callback callback;
    private Thread thread;
    private final Handler handler;
    private ServerSocket serverSocket;
    private String clipboard;
    private boolean isRunning, isClosing;
    private final Map<String, byte[]> map;

    public Server() {
        handler = new Handler(Looper.getMainLooper());
        map = new HashMap<>();
    }

    public void setCallback(Callback callback) {
        this.callback = callback;
    }

    public void setClipboard(String text) {
        clipboard = text;
    }

    public boolean isRunning() {
        return isRunning;
    }

    public void start() {
        if (isRunning) return;
        isRunning = true;
        isClosing = false;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                new AssetExtractor().extractAll();
                File[] images = new File(App.getContext().getExternalFilesDir(null).getPath() + "/page/images").listFiles();
                if (images != null) {
                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    for (File image : images) {
                        try {
                            FileInputStream inputStream = new FileInputStream(image);
                            byte[] bytes = new byte[8192];
                            int i;
                            while ((i = inputStream.read(bytes)) > 0) {
                                outputStream.write(bytes, 0, i);
                            }
                            map.put(image.getName(), outputStream.toByteArray());
                            outputStream.reset();
                            inputStream.close();
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }
                }

                try {
                    serverSocket = new ServerSocket(LOCAL_PORT);
                } catch (IOException e) {
                    e.printStackTrace();
                    isRunning = false;
                    return;
                }

                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) callback.onAvailable(getHost());
                    }
                });

                while (isRunning && !isClosing) {
                    try {
                        Socket socket = serverSocket.accept();
                        new ServerHandler(socket);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
                stop();
                if (isClosing) callback.onClosed();
            }
        });
        thread.start();
    }

    public void stop() {
        isRunning = false;
        if (thread != null && !thread.isInterrupted()) thread.interrupt();
        if (serverSocket == null) return;
        try {
            serverSocket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        thread = null;
    }

    private String getConnectedHost() {
        try {
            Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
            while (networkInterfaces.hasMoreElements()) {
                NetworkInterface networkInterface = networkInterfaces.nextElement();
                Enumeration<InetAddress> inetAddresses = networkInterface.getInetAddresses();
                while (inetAddresses.hasMoreElements()) {
                    InetAddress inetAddress = inetAddresses.nextElement();
                    if (inetAddress.isSiteLocalAddress()) {
                        return inetAddress.getHostAddress();
                    }
                }
            }
        } catch (SocketException e) {
            e.printStackTrace();
        }
        return null;
    }

    public String getHost() {
        return getConnectedHost() + ":" + LOCAL_PORT;
    }

    private class ServerHandler {

        private final Socket socket;
        private StringBuilder page;
        private String pageStart, pageEnd;

        public ServerHandler(Socket socket) {
            this.socket = socket;
            pageStart = new Annotator("page/page_start.html").getContent();
            pageEnd = new Annotator("page/page_end.html").getContent();
            run();
        }

        private void run() {
            String path = null;
            Map<String, String> map = readHeader();
            if (map.containsKey("method")) {
                if (map.get("method").equals("GET")) {
                    path = map.get("path");
                } else if (map.get("method").equals("POST")) {
                    String filePath = map.get("path");
                    String fileName = map.get("X-File-Name");
                    String fileLength = map.get("X-File-Length");
                    Log.d("lucas", "file path " + filePath);

                    File file;
                    if (filePath == null || filePath.isEmpty() || filePath.equals("/")) {
                        file = new File(Environment.getExternalStorageDirectory(), fileName);
                    } else  {
                        String relative = filePath.substring(filePath.indexOf("/") + 1);
                        file = new File(Environment.getExternalStorageDirectory(), relative + "/" + fileName);
                    }
                    receiveFile(file, Long.parseLong(fileLength));
                    try {
                        socket.close();
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                    return;
                }
            }
            if (path != null) { // send code files
                if (!path.startsWith("content") || !path.contains("?")) {
                    writePage("");
                    return;
                }
                path = path.substring(path.indexOf("?") + 1);
                Map<String, String> filters = retrieveFilters(path);
                if (!filters.containsKey("action")) {
                    writeEmpty();
                    return;
                }

                String action = filters.get("action");
                switch (action) {
                    case "style":
                    case "script":
                        if (!filters.containsKey("name")) {
                            writeEmpty();
                            return;
                        }
                        writeInternalFile(filters.get("name"));
                        break;
                    case "clipboard":
                        writeClipboard();
                        break;
                    case "icons":
                        if (!filters.containsKey("name")) {
                            writeEmpty();
                            return;
                        }
                        writeInternalIcon(filters.get("name"));
                        break;
                    case "close":
                        isClosing = true;
                        writeEmpty();
                        callback.onClosed();
                        break;
                    case "thumbnail":
                        if (!filters.containsKey("path")) {
                            writeEmpty();
                            return;
                        }
                        String dir = URLDecoder.decode(filters.get("path"), StandardCharsets.UTF_8);
                        writeThumbnail(new File(Environment.getExternalStorageDirectory(), dir));
                        break;
                    case "delete":
                        Log.d("lucas", "delete");
                        if (!filters.containsKey("path")) {
                            writeEmpty();
                            return;
                        }
                        File file = new File(Environment.getExternalStorageDirectory(), filters.get("path"));
                        if (file.isFile()) file.delete();
                        else deleteDirectory(file);
                        writeEmpty();
                        break;
                    case "open":
                        if (!filters.containsKey("path")) {
                            writeEmpty();
                            return;
                        }
                        sendFile(new File(Environment.getExternalStorageDirectory(), filters.get("path")));
                        break;
                    case "list":
                        if (!filters.containsKey("path")) {
                            writeEmpty();
                            return;
                        }
                        writePage(filters.get("path"));
                        break;
                    default:
                        writeEmpty();
                        break;
                }
            }
            try {
                socket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private Map<String, String> retrieveFilters(String filters) {
            Map<String, String> map = new HashMap<>();
            char[] characters = filters.toCharArray();
            char waitFor = '=';
            String key = null;
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < characters.length; i++) {
                char c = characters[i];
                if (i + 1 == characters.length) {
                    builder.append(c);
                    map.put(key, builder.toString());
                    builder.delete(0, builder.length());
                    continue;
                }
                switch (c) {
                    case '=':
                        if (waitFor == '=') {
                            waitFor = '&';
                            key = builder.toString();
                            builder.delete(0, builder.length());
                            break;
                        }
                        builder.append(c);
                        break;
                    case '&':
                        if (waitFor == '&') {
                            waitFor = '=';
                            map.put(key, builder.toString());
                            builder.delete(0, builder.length());
                            break;
                        }
                        builder.append(c);
                        break;
                    default:
                        builder.append(c);
                        break;
                }
            }
            return map;
        }

        private void deleteDirectory(File dir) {
            File[] files = dir.listFiles();
            if (files != null && files.length > 0) {
                for (File f : files) {
                    if (f.isFile()) f.delete();
                    else deleteDirectory(f);
                }
            }
            dir.delete();
        }

        private Map<String, String> readHeader() {
            Map<String, String> map = new HashMap<>();
            try {
                InputStream inputStream = socket.getInputStream();
                if (inputStream.available() > 0) {
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    long bytesRead = 0;
                    while (inputStream.available() > 0) {
                        bytesRead++;
                        int read = inputStream.read();
                        baos.write(read);
                        if (read == '\n') {
                            String s = baos.toString();
                            baos.reset();
                            if (s.contains("\n")) s = s.replaceAll("\n", "").replaceAll("\r", "");
                            if (s.startsWith("GET")) {
                                String path = encode(s.substring(5, s.indexOf(" HTTP/")).replaceAll("[/]+", "/"));
                                Log.d("lucas", path);
                                map.put("method", "GET");
                                map.put("path", path);
                            } else if (s.startsWith("POST")) {
                                String path = encode(s.substring(6, s.indexOf(" HTTP/")).replaceAll("[/]+", "/"));
                                map.put("method", "POST");
                                map.put("path", path);
                            }

                            if (s.contains("WebKitFormBoundary")) {
                                map.put("WebKitFormBoundary", s.substring(s.indexOf("Boundary") + 8));
                            }
                            if (s.contains(":")) {
                                if (s.contains("multipart/form-data")) continue;
                                map.put(s.substring(0, s.indexOf(":")), URLDecoder.decode(s.substring(s.indexOf(":") + 2), StandardCharsets.UTF_8.name()));
                            }

                            if (map.containsKey("Content-Type") && map.containsKey("Content-Disposition") && map.containsKey("WebKitFormBoundary")) {
                                map.put("Header-Length", String.valueOf(bytesRead));
                                inputStream.read(); // read \n
                                inputStream.read(); // read \r
                                break;
                            }
                        }
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
            return map;
        }

        private void writeEmpty() {
            try {
                String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nConnection: close\n\n";
                OutputStream outputStream = socket.getOutputStream();
                outputStream.write(header.getBytes());
                outputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private void writeClipboard() {
            int length = clipboard == null ? 0 : clipboard.length();
            try {
                String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nContent-Length: " + length + "\nConnection: close\nContent-Type: text/plain; charset=utf-8\n\n";
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                out.write(header);
                if (clipboard != null) out.write(clipboard);
                out.flush();
                out.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private void writeInternalFile(String name) {
            File file = new File(App.getContext().getExternalFilesDir(null).getPath() + "/page/internal", name);
            try {
                BufferedReader reader = new BufferedReader(new FileReader(file));
                StringBuilder builder = new StringBuilder();
                if (name.endsWith("js")) {
                    builder.append("var clipboardText");
                    if (clipboard == null) {
                        builder.append(" = ''");
                    } else {
                        builder.append(" = \"");
                        builder.append(clipboard);
                        builder.append("\"");
                    }
                    builder.append(";");
                }
                String line;
                while ((line = reader.readLine()) != null) {
                    if (builder.length() > 0) builder.append("\n");
                    builder.append(line);
                }
                reader.close();

                String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nContent-Length: " + builder.toString().length() + "\nConnection: close\nContent-Type: " + URLConnection.guessContentTypeFromName(name) + "; charset=utf-8\n\n";

                PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                out.write(header);
                out.write(builder.toString());
                out.flush();
                out.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private void writeInternalIcon(String name) {
            if (!map.containsKey(name)) {
                writeEmpty();
                return;
            }
            try {
                byte[] file = map.get(name);
                OutputStream outputStream = socket.getOutputStream();
                String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nContent-Length: " + file.length + "\nConnection: close\nContent-Type: " + URLConnection.guessContentTypeFromName(name) + "; charset=utf-8\n\n";
                outputStream.write(header.getBytes());
                outputStream.write(file);
                outputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private void writeThumbnail(File file) {
            byte[] byteArray = getThumbnail(file);
            if (byteArray == null) return;

            try {
                OutputStream outputStream = socket.getOutputStream();
                String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nContent-Length: " + byteArray.length + "\nConnection: close\nContent-Type: image/png; charset=utf-8\n\n";
                outputStream.write(header.getBytes());
                outputStream.write(byteArray);
                outputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private byte[] getThumbnail(File file) {
            String extension;
            if (file.getName().contains(".")) extension = file.getName().substring(file.getName().lastIndexOf(".") + 1).toLowerCase();
            else return map.get("icon_file.png");

            byte[] b;
            switch (extension) {
                case "png":
                case "jpg":
                case "jpeg":
                case "gif":
                case "webp":
                case "btp":
                    if (file.length() == 0) return map.get("icon_image.png");
                    b = getImageThumbnail(file);
                    if (b == null) return map.get("icon_video.png");
                    return b;
                case "mpeg4":
                case "mp4":
                case "3gp":
                case "wmv":
                case "avi":
                case "mkv":
                case "flv":
                case "mov":
                case "webm":
                    if (file.length() == 0) return map.get("icon_video.png");
                    b = getVideoThumbnail(file);
                    if (b == null) return map.get("icon_video.png");
                    return b;
                case "mpeg3":
                case "mp3":
                case "wav":
                case "aac":
                case "ogg":
                    return map.get("icon_audio.png");
                case "pdf":
                    return map.get("icon_pdf.png");
                case "rar":
                case "zip":
                case "gzip":
                case "tar":
                    return map.get("icon_rar.png");
                case "apk":
                    return map.get("icon_apk.png");
                default:
                    return map.get("icon_file.png");
            }
        }

        private byte[] getVideoThumbnail(File file) {
            Bitmap bitmap = null;
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(file.getPath());
                String time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                bitmap = retriever.getFrameAtTime(Long.parseLong(time) / 2, MediaMetadataRetriever.OPTION_CLOSEST);
                retriever.release();
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            if (bitmap == null) return null;
            int width, height;
            if (bitmap.getWidth() > bitmap.getHeight()) {
                float scale = (float) THUMB_SIZE / bitmap.getHeight();
                height = THUMB_SIZE;
                width = (int) (bitmap.getWidth() * scale);
            } else {
                float scale = (float) THUMB_SIZE / bitmap.getWidth();
                height = (int) (bitmap.getHeight() * scale);
                width = THUMB_SIZE;
            }

            bitmap = round(cropCenter(Bitmap.createScaledBitmap(bitmap, width, height, false)));
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG, 90, stream);
            byte[] byteArray = stream.toByteArray();
            bitmap.recycle();
            return byteArray;
        }

        private byte[] getImageThumbnail(File file) {
            Bitmap bitmap = BitmapFactory.decodeFile(file.getPath());
            if (bitmap == null) return null;
            int width, height;
            if (bitmap.getWidth() > bitmap.getHeight()) {
                float scale = (float) THUMB_SIZE / bitmap.getHeight();
                height = THUMB_SIZE;
                width = (int) (bitmap.getWidth() * scale);
            } else {
                float scale = (float) THUMB_SIZE / bitmap.getWidth();
                height = (int) (bitmap.getHeight() * scale);
                width = THUMB_SIZE;
            }

            bitmap = round(cropCenter(Bitmap.createScaledBitmap(bitmap, width, height, false)));
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG, 90, stream);
            byte[] byteArray = stream.toByteArray();
            bitmap.recycle();
            return byteArray;
        }

        private Bitmap round(Bitmap bitmap) {
            Bitmap output = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(output);

            Paint paint = new Paint();
            paint.setAntiAlias(true);

            BitmapShader shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            paint.setShader(shader);

            RectF rectF = new RectF(0, 0, bitmap.getWidth(), bitmap.getHeight());
            int pixels = 8;
            canvas.drawRoundRect(rectF, pixels, pixels, paint);

            return output;
        }

        private Bitmap cropCenter(Bitmap bitmap) {
            if (bitmap.getWidth() >= bitmap.getHeight()) {
                return Bitmap.createBitmap(bitmap, bitmap.getWidth() / 2 - bitmap.getHeight() / 2, 0, bitmap.getHeight(), bitmap.getHeight());
            } else {
                return Bitmap.createBitmap(bitmap, 0, bitmap.getHeight() / 2 - bitmap.getWidth() / 2, bitmap.getWidth(), bitmap.getWidth());
            }
        }

        private void open() {
            page = new StringBuilder();
            page.append(pageStart);
        }

        public void add(String name, String path, String icon, String length, String extension, boolean isFile) {
            //String code = "<a href=\"" + path + "\"><div class=\"div_item_root\" id=\"item\">\n";
            String hidden = path.equals("@InternalStorage") ? "hidden" : "";
            String code = "<div class=\"div_item_root\" id=\"item\" onClick=\"redirectTo('" + path + "')\">\n";
            code += "<div class=\"div_item_secondary\">\n";
            code += "<div class=\"div_item_delete\" id=\"item_delete\" onClick=\"onDeleteClick(event, '" + name + "')\">\n";
            code += "<img src=\"/content?action=icons&name=icon_delete.png\" " + hidden + ">\n";
            code += "</div>\n";
            code += "<div class=\"div_item\">\n";
            code += "<div>\n";
            code += "<div class=\"div_center_horizontal\">\n";
            code += "<img src=\"" + icon + "\">\n";
            code += "</div>\n";
            code += "<span class=\"span_file_name\">" + name + "</span>\n";
            code += "</div>\n";
            code += "<div class=\"div_vertical_space_between\">\n";
            code += "<span class=\"span_length\">" + length + "</span>\n";
            if (isFile) {
                code += "<span class=\"span_extension\">" + extension + "</span>\n";
            }
            code += "</div>\n";
            code += "</div>\n";
            code += "</div>\n";
            code += "</div>\n";
            page.append(code);
        }

        public String close() {
            page.append(pageEnd);
            return page.toString();
        }

        private String getPage(String relativePath) {
            open();
            File f2;
            if (relativePath.isEmpty()) f2 = Environment.getExternalStorageDirectory();
            else f2 = new File(Environment.getExternalStorageDirectory(), relativePath);
            if (!f2.exists()) return close();
            if (f2.isFile()) {
                sendFile(f2);
            } else {
                File[] f = f2.listFiles();
                if (f != null) {
                    List<File> folders = new ArrayList<>();
                    List<File> files = new ArrayList<>();
                    for (File file : f) {
                        if (file.isDirectory()) folders.add(file);
                        else files.add(file);
                    }
                    Collections.sort(folders, new Comparator<File>() {
                        @Override
                        public int compare(File o1, File o2) {
                            return o1.getName().compareTo(o2.getName());
                        }
                    });
                    Collections.sort(files, new Comparator<File>() {
                        @Override
                        public int compare(File o1, File o2) {
                            return Long.compare(o2.lastModified(), o1.lastModified());
                        }
                    });
                    for (File file : folders) {
                        File[] fs = file.listFiles();
                        int length;
                        if (fs == null) length = 0;
                        else length = fs.length;
                        String href = "/content?action=list&path=" + encode(relativePath + "/" + file.getName());
                        add(file.getName(), href, "/content?action=icons&name=icon_folder.png", length == 0 ? "Empty" : length + " files", "folder", false);
                    }
                    for (File file : files) {String name = file.getName();
                        String extension;
                        if (name.contains(".")) {
                            if (name.startsWith(".") && !name.substring(1).contains(".")) {
                                extension = "file";
                            } else {
                                extension = name.substring(name.lastIndexOf(".") + 1);
                                name = name.substring(0, name.lastIndexOf("."));
                            }
                        } else {
                            extension = "file";
                        }
                        String href = "/content?action=open&path=" + encode(relativePath + "/" + file.getName());
                        String img = "/content?action=thumbnail&path=" + encode(relativePath + "/" + file.getName());
                        add(name, href, img, getFileLength(file.length()), extension, true);
                    }
                }
            }
            return close();
        }

        private String getSrc(String name) {
            String extension;
            if (name.contains("."))
                extension = name.substring(name.lastIndexOf(".") + 1).toLowerCase();
            else return "@images/icon_file.png";
            switch (extension) {
                case "png":
                case "jpg":
                case "jpeg":
                case "btp":
                case "gif":
                case "webp":
                    //return "@images/icon_image.png";
                case "mpeg4":
                case "mp4":
                case "3gp":
                case "wmv":
                case "avi":
                case "mkv":
                case "flv":
                case "mov":
                case "webm":
                    return "@images/icon_video.png";
                case "mpeg3":
                case "mp3":
                case "wav":
                case "aac":
                case "ogg":
                    return "@images/icon_audio.png";
                case "pdf":
                    return "@images/icon_pdf.png";
                case "rar":
                case "zip":
                case "gzip":
                case "tar":
                    return "@images/icon_rar.png";
                case "apk":
                    return "@images/icon_apk.png";
                default:
                    return "@images/icon_file.png";
            }
        }

        private String getFileLength(long size) {
            DecimalFormat df = new DecimalFormat("0.0");

            float sizeKb = 1024.0f;
            float sizeMb = sizeKb * sizeKb;
            float sizeGb = sizeMb * sizeKb;
            float sizeTerra = sizeGb * sizeKb;

            if (size < sizeMb) return df.format(size / sizeKb) + " Kb";
            else if (size < sizeGb) return df.format(size / sizeMb) + " Mb";
            else if (size < sizeTerra) return df.format(size / sizeGb) + " Gb";

            return "";
        }

        private void receiveFile(File file, long fileLength) {
            try {
                InputStream inputStream = socket.getInputStream();
                OutputStream outputStream = Files.newOutputStream(file.toPath());

                long readBytes = 0;
                byte[] buffer = new byte[32768];
                int read;
                while (readBytes < fileLength) {
                    while (inputStream.available() > 0) {
                        read = inputStream.read(buffer);
                        int len;
                        if (readBytes + read > fileLength) len = (int) (fileLength - readBytes);
                        else len = read;
                        outputStream.write(buffer, 0, len);
                        readBytes += len;
                        if (readBytes == fileLength) break;
                    }
                }
                outputStream.close();

                outputStream = socket.getOutputStream();
                String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nConnection: close\n\n";
                outputStream.write(header.getBytes());
                outputStream.close();

                inputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private void sendFile(File file) {
            String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nContent-Length: " + file.length() + "\nConnection: close\nContent-Type: " + URLConnection.guessContentTypeFromName(file.getName()) + "; charset=utf-8\n\n";
            try {
                BufferedInputStream inputStream = new BufferedInputStream(Files.newInputStream(file.toPath()));
                BufferedOutputStream outputStream = new BufferedOutputStream(socket.getOutputStream());
                outputStream.write(header.getBytes());

                byte[] fileBuffer = new byte[32768];
                while (inputStream.read(fileBuffer) != -1) outputStream.write(fileBuffer);
                inputStream.close();
                outputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private void writePage(String relativePath) {
            String page = getPage(relativePath);
            String header = "HTTP/1.1 200 OK\nServer: FileTransfer/1.0\nContent-Length: " + page.length() + "\nConnection: close\nContent-Type: text/html; charset=utf-8\n\n";

            try {
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                out.write(header);
                out.write(page);
                out.flush();
                out.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public String getPathLastSegments(String a) {
        String[] split = a.split("/");
        if (split.length == 0) {
            return "";
        } else if (split.length > 1) {
            return split[split.length - 2] + "/" + split[split.length - 1];
        } else {
            return a;
        }
    }

    public String encode(String data) {
        return URLDecoder.decode(data.replaceAll("%(?![0-9a-fA-F]{2})", "%25").replaceAll("\\+", "%2B"), StandardCharsets.UTF_8);

    }
}
