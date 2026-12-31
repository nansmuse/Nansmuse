package id.nansmuse.affiliate;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.DownloadManager;
import android.content.pm.PackageManager;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebViewClient;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import android.util.Base64;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web;
    private WebView execWeb;
    private WebView flowWeb;
    private WebView activeExec;
    private Button gptTab;
    private Button flowTab;
    private Button saveVideoButton;
    private final java.util.Map<WebView, java.util.List<String>> mediaCandidates =
        java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private final java.util.Map<WebView, MediaCapture> mediaCaptures =
        java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private volatile boolean captureArmed = false;
    private volatile boolean capturePublishing = false;
    private final java.util.concurrent.atomic.AtomicBoolean saveJobRunning =
        new java.util.concurrent.atomic.AtomicBoolean(false);
    private volatile String cachedUserAgent = "";
    private final java.util.Map<WebView, String> pageHosts =
        java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private FrameLayout execFrame;
    private FrameLayout root;
    private LinearLayout execBox;
    private TextView execTitle;
    private TextView execStatus;
    private ProgressBar execProgress;
    private String execPrompt = "";
    private String gptPrompt = "";
    private String flowPrompt = "";
    private ValueCallback<Uri[]> fileCallback;
    private static final int REQ_FILE = 42;
    private String pendingAction = null;
    private boolean pageReady = false;


    private void setExecStatus(String msg) {
        runOnUiThread(() -> { if (execStatus != null) execStatus.setText(msg); });
    }
    private void setExecStatusToast(String msg) {
        setExecStatus(msg);
        runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show());
    }
    private void notifyVideoSaved(boolean ok, String name, String where) {
        runOnUiThread(() -> {
            if (web != null) web.evaluateJavascript(
                "window.onVideoSaved&&onVideoSaved(" + ok + ","
                + org.json.JSONObject.quote(name == null ? "" : name) + ","
                + org.json.JSONObject.quote(where == null ? "" : where) + ")", null);
        });
    }

    public class Bridge {
        @JavascriptInterface
        public void copyText(final String text) {
            runOnUiThread(() -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Affiliate Prompt Studio", text));
            });
        }

        @JavascriptInterface
        public void openExecution(final String url, final String prompt) {
            runOnUiThread(() -> showExecution(url, prompt));
        }



        @JavascriptInterface
        public void openEmail(final String email) {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + email));
                    i.putExtra(Intent.EXTRA_SUBJECT, "Affiliate Prompt Studio");
                    startActivity(Intent.createChooser(i, "Kirim email ke developer"));
                } catch (Exception e) {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("Email developer", email));
                    Toast.makeText(MainActivity.this, "Aplikasi email tidak ditemukan. Email tersalin: " + email, Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void shareText(final String title, final String text) {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_SUBJECT, title);
                    i.putExtra(Intent.EXTRA_TEXT, text);
                    startActivity(Intent.createChooser(i, "Bagikan hasil"));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Bagikan tidak tersedia", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void openTikTok() {
            runOnUiThread(() -> {
                try {
                    Intent i = getPackageManager().getLaunchIntentForPackage("com.zhiliaoapp.musically");
                    if (i == null) i = getPackageManager().getLaunchIntentForPackage("com.ss.android.ugc.trill");
                    if (i != null) { startActivity(i); return; }
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tiktok.com/upload")));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "TikTok tidak bisa dibuka", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void scheduleReminder(final String epochMillis, final String title, final String text) {
            runOnUiThread(() -> {
                try {
                    long when = Long.parseLong(epochMillis);
                    if (when <= System.currentTimeMillis()) return;
                    if (Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 77);
                    }
                    Intent i = new Intent(MainActivity.this, ReminderReceiver.class);
                    i.putExtra("title", title == null ? "Konten affiliate" : title);
                    i.putExtra("text", text == null ? "Waktunya posting konten affiliate." : text);
                    int id = (int) (when / 1000L % Integer.MAX_VALUE);
                    PendingIntent pi = PendingIntent.getBroadcast(MainActivity.this, id, i,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    getSharedPreferences("reminders", Context.MODE_PRIVATE).edit()
                        .putString(String.valueOf(when),
                            (title == null ? "Konten affiliate" : title) + "\n" +
                            (text == null ? "Waktunya posting konten affiliate." : text)).apply();
                    AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                    if (am != null) {
                        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                            am.setWindow(AlarmManager.RTC_WAKEUP, when, 10 * 60 * 1000L, pi);
                        } else {
                            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
                        }
                    }
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public void openExternal(final String url) {
            runOnUiThread(() -> {
                if (url == null || !url.startsWith("https://")) return;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                catch (Exception e) { Toast.makeText(MainActivity.this, "Link tidak bisa dibuka", Toast.LENGTH_LONG).show(); }
            });
        }

        @JavascriptInterface
        public void cancelReminder(final String epochMillis) {
            runOnUiThread(() -> {
                try {
                    long when = Long.parseLong(epochMillis);
                    getSharedPreferences("reminders", Context.MODE_PRIVATE).edit()
                        .remove(String.valueOf(when)).apply();
                    Intent i = new Intent(MainActivity.this, ReminderReceiver.class);
                    int id = (int) (when / 1000L % Integer.MAX_VALUE);
                    PendingIntent pi = PendingIntent.getBroadcast(MainActivity.this, id, i,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                    if (am != null) am.cancel(pi);
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public void cancelAllReminders() {
            runOnUiThread(() -> {
                try {
                    android.content.SharedPreferences sp =
                        getSharedPreferences("reminders", Context.MODE_PRIVATE);
                    AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                    for (String key : sp.getAll().keySet()) {
                        try {
                            long when = Long.parseLong(key);
                            Intent i = new Intent(MainActivity.this, ReminderReceiver.class);
                            int id = (int) (when / 1000L % Integer.MAX_VALUE);
                            PendingIntent pi = PendingIntent.getBroadcast(MainActivity.this, id, i,
                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                            if (am != null) am.cancel(pi);
                        } catch (Exception ignored) {}
                    }
                    sp.edit().clear().apply();
                } catch (Exception ignored) {}
            });
        }

        @JavascriptInterface
        public void saveVideo(final String name, final String base64) {
            new Thread(() -> {
                boolean ok = false;
                String safeName = (name == null ? "Hasil-Video-Flow.mp4" : name)
                    .replaceAll("[^A-Za-z0-9._-]", "_");
                if (!safeName.toLowerCase().endsWith(".mp4")) safeName += ".mp4";
                try {
                    byte[] data = Base64.decode(base64, Base64.DEFAULT);
                    if (data.length == 0 || data.length > 200L * 1024 * 1024)
                        throw new Exception("ukuran video tidak valid");
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Video.Media.DISPLAY_NAME, safeName);
                        v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                        v.put(MediaStore.Video.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_MOVIES + "/Affiliate Prompt Studio");
                        v.put(MediaStore.Video.Media.IS_PENDING, 1);
                        Uri uri = getContentResolver().insert(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
                        if (uri == null) throw new Exception("Galeri menolak file");
                        try {
                            OutputStream os = getContentResolver().openOutputStream(uri);
                            if (os == null) throw new Exception("Galeri tidak bisa ditulis");
                            os.write(data); os.flush(); os.close();
                            ContentValues done = new ContentValues();
                            done.put(MediaStore.Video.Media.IS_PENDING, 0);
                            if (getContentResolver().update(uri, done, null, null) != 1) throw new Exception("Galeri belum menerbitkan file");
                            ok = true;
                        } catch (Exception e) {
                            getContentResolver().delete(uri, null, null);
                            throw e;
                        }
                    } else {
                        File dir = new File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_MOVIES), "Affiliate Prompt Studio");
                        if (!dir.exists() && !dir.mkdirs()) throw new Exception("folder gagal");
                        File f = new File(dir, safeName);
                        FileOutputStream fos = new FileOutputStream(f);
                        fos.write(data); fos.flush(); fos.close();
                        android.media.MediaScannerConnection.scanFile(MainActivity.this,
                            new String[]{f.getAbsolutePath()}, new String[]{"video/mp4"}, null);
                        ok = true;
                    }
                } catch (Exception ignored) { ok = false; }
                final boolean done = ok;
                setExecStatus(done
                    ? "✅ Tersimpan: Galeri > Movies > Affiliate Prompt Studio > " + safeName
                    : "❌ Video gagal disimpan ke Galeri. Coba tombol Simpan Video Manual.");
                notifyVideoSaved(done, safeName, "Galeri > Movies > Affiliate Prompt Studio");
            }).start();
        }

        @JavascriptInterface
        public void downloadUpdate(final String url) {
            runOnUiThread(() -> {
                try {
                    if (url == null || !url.startsWith("https://")) throw new Exception("url");
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                    req.setTitle("Update Affiliate Prompt Studio");
                    req.setDescription("Mengunduh versi baru untuk dipasang");
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                        "Affiliate-Prompt-Studio-update.apk");
                    req.setMimeType("application/vnd.android.package-archive");
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    if (dm != null) dm.enqueue(req);
                    Toast.makeText(MainActivity.this,
                        "Update diunduh. Setelah selesai, ketuk notifikasi Download untuk memasang.",
                        Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Download update gagal", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void saveImage(final String name, final String source) {
            new Thread(() -> {
                boolean ok = false;
                String base = name == null ? "Referensi-GPT-produk" : name;
                base = base.replaceAll("\\.(?i)(jpg|jpeg|png|webp)$", "")
                           .replaceAll("[^A-Za-z0-9._-]", "_");
                if (base.isEmpty()) base = "Referensi-GPT-produk";
                String safeName = base + ".jpg";
                try {
                    byte[] data;
                    if (source != null && source.startsWith("data:")) {
                        int comma = source.indexOf(',');
                        if (comma < 0) throw new Exception("data foto tidak valid");
                        data = Base64.decode(source.substring(comma + 1), Base64.DEFAULT);
                    } else if (source != null && source.startsWith("https://")) {
                        String host = new URL(source).getHost().toLowerCase();
                        if (host.equals("localhost") || host.endsWith(".local") ||
                            host.startsWith("127.") || host.startsWith("10.") ||
                            host.startsWith("192.168.") || host.startsWith("169.254.") ||
                            host.matches("172\\.(1[6-9]|2[0-9]|3[01])\\..*"))
                            throw new Exception("alamat foto tidak diizinkan");
                        HttpURLConnection c = (HttpURLConnection) new URL(source).openConnection();
                        c.setConnectTimeout(15000); c.setReadTimeout(25000);
                        c.setInstanceFollowRedirects(true);
                        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36");
                        c.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/jpeg,*/*");
                        int code = c.getResponseCode();
                        if (code < 200 || code >= 300) throw new Exception("server foto " + code);
                        InputStream in = c.getInputStream();
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192]; int n;
                        while ((n = in.read(buf)) > 0) {
                            bos.write(buf, 0, n);
                            if (bos.size() > 15 * 1024 * 1024) throw new Exception("foto terlalu besar");
                        }
                        in.close(); data = bos.toByteArray();
                    } else {
                        throw new Exception("sumber foto tidak didukung");
                    }
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    int sample = 1;
                    while (bounds.outWidth / (sample * 2) >= 1024 || bounds.outHeight / (sample * 2) >= 1024) sample *= 2;
                    opts.inSampleSize = sample;
                    Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
                    if (bmp == null) throw new Exception("file bukan foto yang bisa dibaca");
                    ByteArrayOutputStream jpg = new ByteArrayOutputStream();
                    if (!bmp.compress(Bitmap.CompressFormat.JPEG, 95, jpg))
                        throw new Exception("foto gagal disiapkan");
                    data = jpg.toByteArray();
                    long nowMs = System.currentTimeMillis();
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Images.Media.DISPLAY_NAME, safeName);
                        v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                        v.put(MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES + "/Affiliate Prompt Studio");
                        v.put(MediaStore.Images.Media.DATE_TAKEN, nowMs);
                        v.put(MediaStore.Images.Media.DATE_ADDED, nowMs / 1000);
                        v.put(MediaStore.Images.Media.DATE_MODIFIED, nowMs / 1000);
                        v.put(MediaStore.Images.Media.IS_PENDING, 1);
                        Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                        if (uri == null) throw new Exception("Galeri menolak file");
                        try {
                            OutputStream os = getContentResolver().openOutputStream(uri);
                            if (os == null) throw new Exception("Galeri tidak bisa ditulis");
                            os.write(data); os.flush(); os.close();
                            ContentValues doneValues = new ContentValues();
                            doneValues.put(MediaStore.Images.Media.IS_PENDING, 0);
                            getContentResolver().update(uri, doneValues, null, null);
                            ok = true;
                        } catch (Exception e) {
                            getContentResolver().delete(uri, null, null);
                            throw e;
                        }
                    } else {
                        if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 78);
                            throw new Exception("izin penyimpanan diminta, coba lagi");
                        }
                        File dir = new File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_PICTURES), "Affiliate Prompt Studio");
                        if (!dir.exists() && !dir.mkdirs()) throw new Exception("folder Galeri gagal dibuat");
                        File f = new File(dir, safeName);
                        FileOutputStream fos = new FileOutputStream(f);
                        fos.write(data); fos.flush(); fos.close();
                        android.media.MediaScannerConnection.scanFile(MainActivity.this,
                            new String[]{f.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
                        ok = true;
                    }
                } catch (Exception ignored) { ok = false; }
                final boolean done = ok;
                final String shown = safeName;
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this,
                        done ? "Tersimpan di Galeri > Pictures > Affiliate Prompt Studio > " + shown
                             : "Download foto gagal. Coba lagi atau Ganti Foto.",
                        Toast.LENGTH_LONG).show();
                    if (web != null) web.evaluateJavascript(
                        "window.onPhotoSaved&&onPhotoSaved(" + done + ",'" + shown + "')", null);
                });
            }).start();
        }

        @JavascriptInterface
        public void saveFile(final String name, final String content, final String mime) {
            new Thread(() -> {
                boolean ok = false;
                String safeName = name == null ? "affiliate-export.txt"
                    : name.replaceAll("[^A-Za-z0-9._-]", "_");
                String lower = safeName.toLowerCase();
                if (!(lower.endsWith(".txt") || lower.endsWith(".json") || lower.endsWith(".md")))
                    safeName += ".txt";
                try {
                    byte[] data = (content == null ? "" : content).getBytes(StandardCharsets.UTF_8);
                    if (data.length > 5 * 1024 * 1024) throw new Exception("file terlalu besar");
                    String safeMime = mime != null && (mime.startsWith("text/") || mime.equals("application/json")) ? mime : "text/plain";
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Downloads.DISPLAY_NAME, safeName);
                        v.put(MediaStore.Downloads.MIME_TYPE, safeMime);
                        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                        if (uri != null) {
                            OutputStream os = getContentResolver().openOutputStream(uri);
                            os.write(data); os.close(); ok = true;
                        }
                    } else {
                        File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                        File f = new File(dir, safeName);
                        FileOutputStream fos = new FileOutputStream(f);
                        fos.write(data); fos.close(); ok = true;
                    }
                } catch (Exception ignored) {}
                final boolean done = ok;
                final String shownName = safeName;
                runOnUiThread(() -> Toast.makeText(MainActivity.this,
                    done ? "Tersimpan ke Download: " + shownName : "Gagal menyimpan file",
                    Toast.LENGTH_LONG).show());
            }).start();
        }
    }


    public class ExecBridge {
        private final WebView owner;
        private File temp;
        private OutputStream out;
        private String fileName;
        private String mimeType;
        private long expected;
        private long received;
        private int lastProgress = -1;
        private boolean busy = false;

        ExecBridge(WebView owner) { this.owner = owner; }

        private boolean allowedPage() {
            try {
                String host = pageHosts.get(owner);
                if (host == null) return false;
                host = host.toLowerCase();
                return host.equals("flow.google.com") || host.equals("chatgpt.com")
                    || host.endsWith(".google.com") || host.endsWith(".googleusercontent.com")
                    || host.endsWith(".openai.com") || host.endsWith(".chatgpt.com");
            } catch (Exception e) { return false; }
        }

        private String cleanName(String name, String mime) {
            String n = name == null ? "" : name.trim();
            n = n.replaceAll("[\\\\/:*?\"<>|]", "_");
            if (n.isEmpty() || n.equalsIgnoreCase("download")) {
                String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                    .format(new java.util.Date());
                n = mime != null && mime.startsWith("video/")
                    ? "Hasil-Video-Flow-" + stamp + ".mp4"
                    : mime != null && mime.startsWith("image/")
                    ? "Hasil-Gambar-" + stamp + ".png" : "Hasil-Download-" + stamp;
            }
            if (!n.contains(".")) {
                if (mime != null && mime.startsWith("video/")) n += ".mp4";
                else if (mime != null && mime.contains("png")) n += ".png";
                else if (mime != null && mime.contains("jpeg")) n += ".jpg";
                else if (mime != null && mime.contains("webp")) n += ".webp";
            }
            return n;
        }

        @JavascriptInterface
        public synchronized boolean begin(final String name, final String mime, final long size) {
            try {
                if (busy) { setExecStatus("⏳ Penyimpanan masih berjalan. Tunggu sampai selesai."); return false; }
                if (!allowedPage()) { setExecStatus("❌ Halaman ini belum diizinkan untuk download. Buka Flow/GPT resmi di aplikasi."); return false; }
                if (size <= 0) { setExecStatus("❌ File video kosong, jadi tidak disimpan."); return false; }
                if (size > 200L * 1024 * 1024) { setExecStatus("❌ Video lebih dari 200 MB, terlalu besar untuk jalur ini. Pakai Browser lalu Simpan Video Manual."); return false; }
                closeTemp(true);
                mimeType = mime == null || mime.isEmpty() ? "application/octet-stream" : mime;
                fileName = cleanName(name, mimeType);
                expected = size; received = 0; lastProgress = -1;
                temp = File.createTempFile("aps-download-", ".tmp", getCacheDir());
                out = new FileOutputStream(temp);
                busy = true;
                setExecStatus("⏳ Menyimpan " + fileName + " ke Galeri > "
                    + (mimeType.startsWith("video/") ? "Movies" : "Pictures")
                    + " > Affiliate Prompt Studio…");
                return true;
            } catch (Exception e) { closeTemp(true); return false; }
        }

        @JavascriptInterface
        public synchronized boolean chunk(final String base64) {
            try {
                if (out == null || base64 == null || base64.length() > 400000) { busy = false; closeTemp(true); return false; }
                byte[] data = Base64.decode(base64, Base64.DEFAULT);
                received += data.length;
                if (received > expected || received > 200L * 1024 * 1024) {
                    busy = false; closeTemp(true); return false;
                }
                out.write(data);
                int pct = expected > 0 ? (int) Math.min(100, received * 100 / expected) : 0;
                if (pct >= lastProgress + 10 || pct == 100) {
                    lastProgress = pct;
                    busy = true;
                setExecStatus("⏳ Menyimpan " + fileName + "… " + pct + "% ("
                        + (received / 1048576.0) + " dari " + (expected / 1048576.0) + " MB)");
                }
                return true;
            } catch (Exception e) { busy = false; closeTemp(true); return false; }
        }

        @JavascriptInterface
        public synchronized void fail() {
            busy = false;
            closeTemp(true);
            setExecStatus("❌ Download Flow gagal diambil. Tekan tombol Simpan Video di atas, atau kembali ke Eksekusi > Simpan Video Manual.");
            notifyVideoSaved(false, fileName, "");
        }

        @JavascriptInterface
        public void reportProgress(final String msg) {
            if (msg != null && !msg.isEmpty()) setExecStatus(msg);
        }

        @JavascriptInterface
        public void reportError(final String msg) {
            setExecStatus("❌ " + (msg == null || msg.isEmpty()
                ? "Video Flow belum bisa diambil. Tekan Simpan Video di atas."
                : msg));
            notifyVideoSaved(false, "", "");
        }

        @JavascriptInterface
        public boolean saveUrl(final String url) {
            if (!allowedPage() || url == null || !url.startsWith("https://")) return false;
            return downloadVideoUrlToGallery(owner, url);
        }

        @JavascriptInterface
        public synchronized void finish() {
            final File doneFile = temp;
            final String doneName = fileName;
            final String doneMime = mimeType;
            final long doneSize = received;
            final long wantSize = expected;
            try { if (out != null) { out.flush(); out.close(); } } catch (Exception ignored) {}
            out = null; temp = null; busy = false;
            new Thread(() -> {
                boolean ok = false;
                String where = "Download";
                String actualName = doneName;
                long actualSize = -1;
                try {
                    if (doneFile == null || doneSize != wantSize || doneFile.length() != wantSize)
                        throw new Exception("ukuran tidak lengkap");
                    boolean video = doneMime != null && doneMime.startsWith("video/");
                    boolean image = doneMime != null && doneMime.startsWith("image/");
                    where = video ? "Galeri > Movies > Affiliate Prompt Studio"
                        : image ? "Galeri > Pictures > Affiliate Prompt Studio" : "Download";
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.MediaColumns.DISPLAY_NAME, doneName);
                        v.put(MediaStore.MediaColumns.MIME_TYPE, doneMime);
                        Uri collection;
                        if (video) {
                            v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                                Environment.DIRECTORY_MOVIES + "/Affiliate Prompt Studio");
                            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
                        } else if (image) {
                            v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                                Environment.DIRECTORY_PICTURES + "/Affiliate Prompt Studio");
                            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                        } else {
                            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                            collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
                        }
                        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                        Uri uri = getContentResolver().insert(collection, v);
                        if (uri == null) throw new Exception("Galeri menolak file");
                        try {
                            OutputStream os = getContentResolver().openOutputStream(uri);
                            if (os == null) throw new Exception("Galeri tidak bisa ditulis");
                            copyFile(doneFile, os); os.flush(); os.close();
                            ContentValues done = new ContentValues();
                            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                            if (getContentResolver().update(uri, done, null, null) != 1) throw new Exception("Galeri belum menerbitkan file");
                            try (android.database.Cursor c = getContentResolver().query(uri,
                                    new String[]{MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE},
                                    null, null, null)) {
                                if (c != null && c.moveToFirst()) {
                                    actualName = c.getString(0);
                                    actualSize = c.getLong(1);
                                }
                            }
                            if (actualSize != wantSize) throw new Exception("ukuran Galeri tidak sama");
                            ok = true;
                        } catch (Exception e) {
                            getContentResolver().delete(uri, null, null);
                            throw e;
                        }
                    } else {
                        File dir = new File(Environment.getExternalStoragePublicDirectory(
                            video ? Environment.DIRECTORY_MOVIES
                                : image ? Environment.DIRECTORY_PICTURES
                                : Environment.DIRECTORY_DOWNLOADS),
                            video || image ? "Affiliate Prompt Studio" : "");
                        if (!dir.exists() && !dir.mkdirs()) throw new Exception("folder gagal");
                        File f = new File(dir, doneName);
                        OutputStream os = new FileOutputStream(f);
                        copyFile(doneFile, os); os.flush(); os.close();
                        android.media.MediaScannerConnection.scanFile(MainActivity.this,
                            new String[]{f.getAbsolutePath()}, new String[]{doneMime}, null);
                        ok = true;
                    }
                } catch (Exception ignored) { ok = false; }
                if (doneFile != null) doneFile.delete();
                final boolean success = ok;
                final String place = where;
                final String shownName = actualName == null || actualName.isEmpty() ? doneName : actualName;
                setExecStatusToast(success
                    ? "✅ Tersimpan dan terverifikasi: " + place + " > " + shownName
                    : "❌ Download gagal disimpan. Tekan Simpan Video di atas atau pakai Simpan Video Manual di Eksekusi.");
                notifyVideoSaved(success, shownName, place);
            }).start();
        }

        private void copyFile(File from, OutputStream to) throws Exception {
            InputStream in = new FileInputStream(from);
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) to.write(buf, 0, n);
            in.close();
        }

        private void closeTemp(boolean delete) {
            try { if (out != null) out.close(); } catch (Exception ignored) {}
            out = null;
            if (delete && temp != null) temp.delete();
            temp = null;
        }
    }


    private boolean downloadVideoUrlToGallery(WebView target, String url) {
        File tmp = null;
        try {
            setExecStatus("⏳ Mengambil video Flow dari jalur jaringan aplikasi…");
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000); conn.setReadTimeout(60000);
            conn.setInstanceFollowRedirects(true);
            boolean signedCdn = url.contains("://flow-content.google/");
            if (!signedCdn) {
                String cookie = CookieManager.getInstance().getCookie(url);
                if (cookie != null) conn.setRequestProperty("Cookie", cookie);
            }
            conn.setRequestProperty("User-Agent", cachedUserAgent);
            conn.setRequestProperty("Referer", "https://flow.google.com/");
            conn.setRequestProperty("Accept", "video/mp4,video/webm,video/*;q=0.9,*/*;q=0.8");
            int code = conn.getResponseCode();
            String type = conn.getContentType();
            if (code < 200 || code >= 300) { setExecStatus("⏳ Jalur video menjawab " + code + ", mencoba kandidat lain…"); return false; }
            if (code == 206) {
                long[] cr = MediaCapture.parseContentRange(conn.getHeaderField("Content-Range"));
                if (cr == null || cr[0] != 0 || (cr[2] > 0 && cr[1] < cr[2] - 1)) {
                    setExecStatus("⏳ Kandidat hanya potongan video, mencoba kandidat lain…");
                    return false;
                }
            }
            if (type != null && (type.startsWith("text/") || type.contains("json"))) return false;
            tmp = File.createTempFile("aps-flow-", ".mp4", getCacheDir());
            long total = 0; byte[] head = new byte[64]; int headLen = 0;
            long expectedLen = conn.getContentLengthLong();
            try (InputStream in = conn.getInputStream(); OutputStream os = new FileOutputStream(tmp)) {
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) {
                    if (headLen < 64) { int c = Math.min(n, 64 - headLen); System.arraycopy(buf, 0, head, headLen, c); headLen += c; }
                    total += n;
                    if (total > 200L * 1024 * 1024) throw new Exception("terlalu besar");
                    os.write(buf, 0, n);
                }
            }
            if (expectedLen > 0 && total != expectedLen) {
                setExecStatus("⏳ Video terpotong (" + total + " dari " + expectedLen + " byte), mencoba kandidat lain…");
                return false;
            }
            String headText = new String(head, 0, headLen, StandardCharsets.ISO_8859_1);
            boolean valid = total > 20000 && (headText.contains("ftyp")
                || (headLen > 4 && head[0] == 0x1a && head[1] == 0x45 && head[2] == (byte)0xdf && head[3] == (byte)0xa3));
            if (!valid) { setExecStatus("⏳ Kandidat jaringan bukan file video utuh (" + total + " byte), mencoba kandidat lain…"); return false; }
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(new java.util.Date());
            String name = "Hasil-Video-Flow-" + stamp + ".mp4";
            String actual = saveVideoTempToGallery(tmp, name);
            if (actual != null) {
                setExecStatusToast("✅ Tersimpan dan terverifikasi: Galeri > Movies > Affiliate Prompt Studio > " + actual);
                notifyVideoSaved(true, actual, "Galeri > Movies > Affiliate Prompt Studio");
                return true;
            }
            setExecStatus("❌ Video terambil tapi Galeri menolak menyimpan. Coba Simpan Video Manual di Eksekusi.");
            return false;
        } catch (Exception e) {
            setExecStatus("⏳ Jalur jaringan video gagal (" + e.getClass().getSimpleName() + "), mencoba jalur lain…");
            return false;
        } finally { if (tmp != null) tmp.delete(); }
    }

    private boolean tryNativeMediaDownload(WebView target) {
        java.util.List<String> list = mediaCandidates.get(target);
        if (list == null || list.isEmpty()) return false;
        java.util.List<String> copy;
        synchronized (list) { copy = new java.util.ArrayList<>(list); }
        java.util.Collections.reverse(copy); // terbaru dulu
        java.util.Collections.sort(copy, (a, b) -> {
            int sa = a.contains("flow-content.google/video/") ? 0 : a.contains("/video") ? 1 : 2;
            int sb = b.contains("flow-content.google/video/") ? 0 : b.contains("/video") ? 1 : 2;
            return Integer.compare(sa, sb);
        });
        int tried = 0;
        for (String u : copy) {
            if (tried++ >= 12) break;
            if (downloadVideoUrlToGallery(target, u)) return true;
        }
        return false;
    }

    private String saveVideoTempToGallery(File file, String name) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                v.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Affiliate Prompt Studio");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return null;
                try {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os == null) throw new Exception("tulis gagal");
                    try (InputStream in = new FileInputStream(file)) {
                        byte[] buf = new byte[65536]; int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    }
                    os.flush(); os.close();
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    if (getContentResolver().update(uri, done, null, null) != 1) throw new Exception("publish gagal");
                    try (android.database.Cursor c = getContentResolver().query(uri,
                            new String[]{MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.SIZE}, null, null, null)) {
                        if (c != null && c.moveToFirst() && c.getLong(1) == file.length()
                                && c.getLong(1) > 0) return c.getString(0);
                    }
                    getContentResolver().delete(uri, null, null);
                    return null;
                } catch (Exception e) { getContentResolver().delete(uri, null, null); return null; }
            }
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Affiliate Prompt Studio");
            if (!dir.exists() && !dir.mkdirs()) return null;
            File outFile = new File(dir, name);
            try (InputStream in = new FileInputStream(file); OutputStream os = new FileOutputStream(outFile)) {
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
            android.media.MediaScannerConnection.scanFile(this, new String[]{outFile.getAbsolutePath()}, new String[]{"video/mp4"}, null);
            return name;
        } catch (Exception e) { return null; }
    }


    private boolean isGoogleMediaHost(String host) {
        return host != null && (host.endsWith(".googleusercontent.com")
            || host.equals("storage.googleapis.com") || host.equals("flow-content.google") || host.endsWith(".google.com")
            || host.endsWith(".googlevideo.com") || host.endsWith(".googleapis.com")
            || host.endsWith(".ggpht.com") || host.endsWith(".gstatic.com"));
    }

    /**
     * Jalur terkuat: tangkap aliran video yang BENAR-BENAR dimuat WebView,
     * memakai header permintaan aslinya (termasuk otorisasi bila ada),
     * sambil meneruskan aliran yang sama ke pemutar. Potongan Range
     * disusun ulang menjadi file utuh oleh MediaCapture.
     */
    private android.webkit.WebResourceResponse interceptMediaCapture(
            WebView view, WebResourceRequest request) {
        try {
            if (!"GET".equalsIgnoreCase(request.getMethod())) return null;
            String url = request.getUrl().toString();
            String host = request.getUrl().getHost();
            String path = request.getUrl().getPath();
            if (!url.startsWith("https://") || !isGoogleMediaHost(host)) return null;
            java.util.Map<String, String> reqHeaders = request.getRequestHeaders();
            boolean range = reqHeaders != null && (reqHeaders.containsKey("Range")
                || reqHeaders.containsKey("range"));
            String accept = reqHeaders == null ? null : reqHeaders.get("Accept");
            boolean videoAccept = accept != null && accept.toLowerCase().contains("video/");
            String lp = path == null ? "" : path.toLowerCase();
            boolean mediaPath = lp.endsWith(".mp4") || lp.endsWith(".webm") || lp.endsWith(".mov")
                || lp.contains("/video") || lp.contains("download");
            if (!mediaPath && !range && !videoAccept) return null;
            // Hanya tangkap saat dipersenjatai (tombol Simpan Video) atau video
            // memang sedang dimuat dari host video, agar playback biasa ringan.
            if (!captureArmed) return null;

            String currentUrl = url;
            java.util.Map<String, String> headers = new java.util.HashMap<>();
            if (reqHeaders != null) headers.putAll(reqHeaders);
            HttpURLConnection conn = null;
            int code = -1;
            for (int hop = 0; hop < 6; hop++) {
                conn = (HttpURLConnection) new URL(currentUrl).openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                conn.setInstanceFollowRedirects(false);
                for (java.util.Map.Entry<String, String> e : headers.entrySet()) {
                    String k = e.getKey();
                    if (k == null || e.getValue() == null) continue;
                    if (k.equalsIgnoreCase("Host") || k.equalsIgnoreCase("Accept-Encoding")
                        || k.equalsIgnoreCase("Connection")) continue;
                    try { conn.setRequestProperty(k, e.getValue()); } catch (Exception ignored) {}
                }
                conn.setRequestProperty("Accept-Encoding", "identity");
                if (conn.getRequestProperty("Cookie") == null) {
                    String cookie = CookieManager.getInstance().getCookie(currentUrl);
                    if (cookie != null) conn.setRequestProperty("Cookie", cookie);
                }
                if (conn.getRequestProperty("User-Agent") == null)
                    conn.setRequestProperty("User-Agent", cachedUserAgent);
                code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null) return null;
                    String next = new URL(new URL(currentUrl), loc).toString();
                    String nextHost = Uri.parse(next).getHost();
                    if (nextHost == null || !nextHost.equalsIgnoreCase(host)) {
                        headers.remove("Authorization");
                        headers.remove("authorization");
                        headers.remove("Cookie");
                        headers.remove("cookie");
                    }
                    host = nextHost;
                    currentUrl = next;
                    continue;
                }
                break;
            }
            if (conn == null || (code != 200 && code != 206)) {
                if (conn != null) conn.disconnect();
                return null;
            }
            String type = conn.getContentType();
            String ltype = type == null ? "" : type.toLowerCase();
            boolean videoType = ltype.startsWith("video/")
                || ltype.startsWith("application/octet-stream") || ltype.isEmpty();
            if (!videoType) { conn.disconnect(); return null; }

            long offset = 0;
            long total = -1;
            long[] cr = MediaCapture.parseContentRange(conn.getHeaderField("Content-Range"));
            if (cr != null) { offset = cr[0]; total = cr[2]; }
            long contentLength = conn.getContentLengthLong();
            if (total < 0 && code == 200 && contentLength > 0) total = contentLength;
            if (total > 200L * 1024 * 1024) { conn.disconnect(); return null; }

            String key;
            try {
                Uri ku = Uri.parse(url);
                key = ku.getScheme() + "://" + ku.getHost() + ku.getPath();
            } catch (Exception e) { key = url; }
            MediaCapture capture;
            synchronized (mediaCaptures) {
                capture = mediaCaptures.get(view);
                if (capture == null || !capture.key.equals(key)
                        || (total > 0 && capture.total() > 0 && capture.total() != total)) {
                    if (capture != null) { capture.close(); capture.file.delete(); }
                    File f = File.createTempFile("aps-capture-", ".mp4", getCacheDir());
                    capture = new MediaCapture(key, f);
                    mediaCaptures.put(view, capture);
                }
            }
            if (total > 0) capture.setTotal(total);
            if (ltype.startsWith("video/")) capture.mime = ltype.split(";")[0].trim();

            final HttpURLConnection fconn = conn;
            final MediaCapture fcap = capture;
            final long foffset = offset;
            PipedInputStream pipeIn = new PipedInputStream(262144);
            PipedOutputStream pipeOut = new PipedOutputStream(pipeIn);
            new Thread(() -> {
                long pos = foffset;
                try (InputStream in = fconn.getInputStream()) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        try { fcap.write(pos, buf, n); } catch (Exception ignored) {}
                        pos += n;
                        pipeOut.write(buf, 0, n);
                        pipeOut.flush();
                    }
                } catch (Exception ignored) {
                } finally {
                    try { pipeOut.close(); } catch (Exception ignored) {}
                    fconn.disconnect();
                    if (captureArmed && fcap.complete()) publishCapture(view);
                    else if (captureArmed) setExecStatus("⏳ Menangkap video Flow… "
                        + fcap.percent() + "% terkumpul.");
                }
            }).start();

            java.util.Map<String, String> respHeaders = new java.util.HashMap<>();
            if (type != null) respHeaders.put("Content-Type", type);
            if (contentLength >= 0) respHeaders.put("Content-Length", String.valueOf(contentLength));
            String crh = conn.getHeaderField("Content-Range");
            if (crh != null) respHeaders.put("Content-Range", crh);
            respHeaders.put("Accept-Ranges", "bytes");
            for (String h : new String[]{"ETag", "Cache-Control", "Access-Control-Allow-Origin",
                    "Access-Control-Allow-Credentials", "Content-Disposition"}) {
                String hv = conn.getHeaderField(h);
                if (hv != null) respHeaders.put(h, hv);
            }
            String mime = ltype.startsWith("video/") ? ltype.split(";")[0].trim() : "video/mp4";
            String reason = code == 206 ? "Partial Content" : "OK";
            return new android.webkit.WebResourceResponse(mime, null, code, reason, respHeaders, pipeIn);
        } catch (Exception e) {
            return null;
        }
    }

    private synchronized boolean publishCapture(WebView view) {
        MediaCapture capture = mediaCaptures.get(view);
        if (capture == null || !capture.complete() || capturePublishing) return false;
        capturePublishing = true;
        try {
            // Validasi isi benar-benar video sebelum dinyatakan berhasil.
            byte[] head = new byte[64];
            int headLen = 0;
            try (InputStream in = new FileInputStream(capture.file)) {
                int n;
                while (headLen < 64 && (n = in.read(head, headLen, 64 - headLen)) > 0) headLen += n;
            }
            String headText = new String(head, 0, headLen, StandardCharsets.ISO_8859_1);
            boolean valid = headText.contains("ftyp")
                || (headLen > 4 && head[0] == 0x1a && head[1] == 0x45
                    && head[2] == (byte) 0xdf && head[3] == (byte) 0xa3);
            if (!valid) {
                setExecStatus("❌ File tertangkap bukan video utuh. Coba tekan Simpan Video lagi.");
                return false;
            }
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                .format(new java.util.Date());
            String name = "Hasil-Video-Flow-" + stamp + ".mp4";
            String actual = saveVideoTempToGallery(capture.file, name);
            if (actual != null) {
                captureArmed = false;
                mediaCaptures.remove(view);
                capture.close();
                capture.file.delete();
                setExecStatusToast("✅ Tersimpan dan terverifikasi: Galeri > Movies > Affiliate Prompt Studio > " + actual);
                notifyVideoSaved(true, actual, "Galeri > Movies > Affiliate Prompt Studio");
                return true;
            }
            setExecStatus("❌ Video tertangkap utuh tapi Galeri menolak menyimpan. Coba Simpan Video Manual di Eksekusi.");
            return false;
        } catch (Exception e) {
            return false;
        } finally {
            capturePublishing = false;
        }
    }

    private void injectBlobDownload(WebView view) {
        if (view == null) return;
        try {
            InputStream in = getAssets().open("flow-save.js");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            view.evaluateJavascript(new String(bos.toByteArray(), StandardCharsets.UTF_8), null);
        } catch (Exception e) {
            setExecStatus("❌ Penangkap download belum siap. Muat ulang halaman Flow, lalu tekan Simpan Video lagi.");
        }
    }

    private WebSettings setupSettings(WebView view, boolean internalBrowser) {
        WebSettings s = view.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(internalBrowser);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(internalBrowser);
        s.setDisplayZoomControls(false);
        if (internalBrowser) {
            s.setSupportMultipleWindows(true);
            s.setJavaScriptCanOpenWindowsAutomatically(true);
            s.setMediaPlaybackRequiresUserGesture(false);
            String ua = s.getUserAgentString();
            if (ua != null) s.setUserAgentString(ua.replace("; wv", ""));
        }
        return s;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
            getResources().getDisplayMetrics()));
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Button toolButton(String icon, String text, boolean primary, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(icon + "\n" + text);
        b.setTextSize(10.5f);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(false);
        b.setMaxLines(2);
        b.setLineSpacing(0f, 1.05f);
        b.setPadding(dp(2), dp(5), dp(2), dp(5));
        b.setTextColor(primary ? Color.WHITE : 0xFF075985);
        GradientDrawable bg;
        if (primary) {
            bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF0369A1, 0xFF0284C7});
            bg.setCornerRadius(dp(16));
        } else {
            bg = rounded(0xFFE0F2FE, 16);
            bg.setStroke(dp(1), 0xFF7DD3FC);
        }
        b.setBackground(new RippleDrawable(
            ColorStateList.valueOf(primary ? 0x66FFFFFF : 0x330284C7), bg, null));
        b.setElevation(dp(primary ? 3 : 1));
        b.setStateListAnimator(null);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        b.setLayoutParams(lp);
        return b;
    }

    private WebView activeExec() { return activeExec != null ? activeExec : execWeb; }

    private void styleTab(Button b, boolean on) {
        if (b == null) return;
        GradientDrawable bg = on
            ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF0369A1, 0xFF0284C7})
            : rounded(0xFFE0F2FE, 14);
        if (on) bg.setCornerRadius(dp(14)); else bg.setStroke(dp(1), 0xFF7DD3FC);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x330284C7), bg, null));
        b.setTextColor(on ? Color.WHITE : 0xFF075985);
        b.setElevation(dp(on ? 3 : 0));
    }

    private void switchExecTab(boolean flow) {
        activeExec = flow ? flowWeb : execWeb;
        if (execWeb != null) execWeb.setVisibility(flow ? View.GONE : View.VISIBLE);
        if (flowWeb != null) flowWeb.setVisibility(flow ? View.VISIBLE : View.GONE);
        styleTab(gptTab, !flow);
        styleTab(flowTab, flow);
        execPrompt = flow ? flowPrompt : gptPrompt;
        if (saveVideoButton != null) {
            saveVideoButton.setEnabled(flow);
            saveVideoButton.setAlpha(flow ? 1f : 0.45f);
        }
        if (execTitle != null) execTitle.setText(flow ? "🎬 Flow · Buat Video" : "✨ GPT · Buat Foto");
        String u = activeExec != null ? activeExec.getUrl() : null;
        if (u == null) activeExec.loadUrl(flow ? "https://flow.google.com/" : "https://chatgpt.com/");
    }

    private void showExecution(String url, String prompt) {
        if (url == null) return;
        String host = Uri.parse(url).getHost();
        if (!"chatgpt.com".equals(host) && !"flow.google.com".equals(host)) return;
        execPrompt = prompt == null ? "" : prompt;
        if (url.contains("flow.google")) flowPrompt = execPrompt; else gptPrompt = execPrompt;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("Prompt Affiliate", execPrompt));
        execBox.setVisibility(View.VISIBLE);
        boolean flow = url.contains("flow.google");
        switchExecTab(flow);
        String current = activeExec().getUrl();
        if (current == null || !current.startsWith(url)) activeExec().loadUrl(url);
        Toast.makeText(this, "Prompt tersalin. Tempel di GPT/Flow.", Toast.LENGTH_LONG).show();
    }

    private void hideExecution() {
        execBox.setVisibility(View.GONE);
    }

    private void openExternalFallback() {
        String url = activeExec().getUrl();
        if (url == null || !url.startsWith("https://")) url = "https://flow.google.com/";
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Browser aman tidak bisa dibuka", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);

        web = new WebView(this);
        setupSettings(web, false);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");

        execWeb = new WebView(this);
        setupSettings(execWeb, true);
        cookies.setAcceptThirdPartyCookies(execWeb, true);
        java.util.function.Function<WebView, android.webkit.DownloadListener> makeDl = owner ->
            (url, userAgent, contentDisposition, mimeType, contentLength) -> {
            try {
                if (url != null && (url.startsWith("blob:") || url.startsWith("data:"))) {
                    injectBlobDownload(owner);
                    String name = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType);
                    owner.postDelayed(() -> owner.evaluateJavascript(
                        "window.__apsSaveBlobUrl&&__apsSaveBlobUrl("
                            + org.json.JSONObject.quote(url) + ","
                            + org.json.JSONObject.quote(name == null ? "" : name) + ")", null), 150);
                    return;
                }
                if (url == null || !url.startsWith("https://")) {
                    setExecStatus("❌ Download ini belum bisa diambil. Tekan tombol Simpan Video di atas.");
                    return;
                }
                String fileName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType);
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                String cookie = CookieManager.getInstance().getCookie(url);
                if (cookie != null) req.addRequestHeader("Cookie", cookie);
                if (userAgent != null) req.addRequestHeader("User-Agent", userAgent);
                req.setTitle(fileName);
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                boolean video = (mimeType != null && mimeType.startsWith("video/"))
                    || fileName.toLowerCase().endsWith(".mp4");
                boolean image = mimeType != null && mimeType.startsWith("image/");
                if (video) req.setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES,
                    "Affiliate Prompt Studio/" + fileName);
                else if (image) req.setDestinationInExternalPublicDir(Environment.DIRECTORY_PICTURES,
                    "Affiliate Prompt Studio/" + fileName);
                else req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                req.allowScanningByMediaScanner();
                if (mimeType != null) req.setMimeType(mimeType);
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm == null) throw new Exception("DownloadManager tidak tersedia");
                long downloadId = dm.enqueue(req);
                setExecStatus("⏳ Mengunduh " + fileName + " ke "
                    + (video ? "Galeri > Movies > Affiliate Prompt Studio" : "Download") + "…");
                new Thread(() -> {
                    boolean done = false, success = false;
                    for (int i = 0; i < 180 && !done; i++) {
                        try {
                            Thread.sleep(1000);
                            try (android.database.Cursor c = dm.query(
                                    new DownloadManager.Query().setFilterById(downloadId))) {
                                if (c != null && c.moveToFirst()) {
                                    int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                                    if (status == DownloadManager.STATUS_SUCCESSFUL) { done = true; success = true; }
                                    else if (status == DownloadManager.STATUS_FAILED) { done = true; }
                                }
                            }
                        } catch (Exception ignored) { done = true; }
                    }
                    final boolean okDownload = success;
                    setExecStatusToast(okDownload
                        ? "✅ Tersimpan: " + (video ? "Galeri > Movies > Affiliate Prompt Studio" : "Download") + " > " + fileName
                        : "❌ Download belum berhasil. Tekan Simpan Video di atas, atau pakai Browser lalu Simpan Video Manual.");
                    if (video) notifyVideoSaved(okDownload, fileName,
                        "Galeri > Movies > Affiliate Prompt Studio");
                }).start();
            } catch (Exception e) {
                Toast.makeText(this, "Download gagal", Toast.LENGTH_LONG).show();
            }
        };
        execWeb.addJavascriptInterface(new ExecBridge(execWeb), "AndroidExecDownload");
        execWeb.setDownloadListener(makeDl.apply(execWeb));

        flowWeb = new WebView(this);
        setupSettings(flowWeb, true);
        cookies.setAcceptThirdPartyCookies(flowWeb, true);
flowWeb.addJavascriptInterface(new ExecBridge(flowWeb), "AndroidExecDownload");
        flowWeb.setDownloadListener(makeDl.apply(flowWeb));
        activeExec = execWeb;
        cachedUserAgent = execWeb.getSettings().getUserAgentString();

        WebChromeClient chrome = new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                String[] accept = params != null ? params.getAcceptTypes() : null;
                java.util.List<String> mimes = new java.util.ArrayList<>();
                if (accept != null) for (String a : accept) {
                    if (a == null || a.trim().isEmpty()) continue;
                    String t = a.trim().toLowerCase();
                    if (t.contains("/")) mimes.add(t);
                    else if (t.equals(".json")) mimes.add("application/json");
                    else if (t.startsWith(".")) mimes.add("*/*");
                }
                if (mimes.isEmpty()) { mimes.add("image/*"); mimes.add("video/*"); }
                i.setType(mimes.size() == 1 ? mimes.get(0) : "*/*");
                i.putExtra(Intent.EXTRA_MIME_TYPES, mimes.toArray(new String[0]));
                i.addCategory(Intent.CATEGORY_OPENABLE);
                try {
                    startActivityForResult(Intent.createChooser(i, "Pilih file"), REQ_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, android.os.Message resultMsg) {
                WebView popup = new WebView(MainActivity.this);
                setupSettings(popup, true);
                final WebView origin = view;
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                        String u = req.getUrl().toString();
                        if (origin == web) {
                            if (u.startsWith("https://")) {
                                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
                                catch (Exception ignored) {}
                            }
                        } else if (u.startsWith("https://")) {
                            origin.loadUrl(u);
                            if (execBox != null) execBox.setVisibility(View.VISIBLE);
                        }
                        v.post(v::destroy);
                        return true;
                    }
                });
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if ((view == execWeb || view == flowWeb) && execProgress != null) {
                    execProgress.setProgress(newProgress);
                    execProgress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                }
            }
        };
        web.setWebChromeClient(chrome);
        execWeb.setWebChromeClient(chrome);
        flowWeb.setWebChromeClient(chrome);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("file:///android_asset/")) return false;
                if (url.startsWith("mailto:") || url.startsWith("tel:") || url.startsWith("sms:")) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                    catch (Exception e) {
                        String value = url.substring(url.indexOf(':') + 1);
                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        cm.setPrimaryClip(ClipData.newPlainText("Kontak developer", value));
                        Toast.makeText(MainActivity.this, "Tersalin: " + value, Toast.LENGTH_LONG).show();
                    }
                    return true;
                }
                if (url.startsWith("https://")) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                    catch (Exception ignored) {}
                }
                return true;
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                pageReady = true;
            }
        });
        WebViewClient execClient = new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    String url = request.getUrl().toString();
                    String host = request.getUrl().getHost();
                    String path = request.getUrl().getPath();
                    boolean mediaPath = path != null && (path.toLowerCase().endsWith(".mp4")
                        || path.toLowerCase().endsWith(".webm") || path.toLowerCase().endsWith(".mov"));
                    boolean range = request.getRequestHeaders() != null
                        && (request.getRequestHeaders().containsKey("Range")
                        || request.getRequestHeaders().containsKey("range"));
                    boolean googleHost = host != null && (host.endsWith(".googleusercontent.com")
                        || host.equals("storage.googleapis.com") || host.equals("flow-content.google") || host.endsWith(".google.com")
                        || host.endsWith(".googlevideo.com") || host.endsWith(".googleapis.com")
                        || host.endsWith(".ggpht.com") || host.endsWith(".gstatic.com"));
                    String accept = request.getRequestHeaders() == null ? null
                        : request.getRequestHeaders().get("Accept");
                    boolean videoAccept = accept != null && accept.toLowerCase().contains("video/");
                    if (url.startsWith("https://") && googleHost && (mediaPath || range || videoAccept)) {
                        java.util.List<String> list = mediaCandidates.get(view);
                        if (list == null) { list = java.util.Collections.synchronizedList(new java.util.ArrayList<>()); mediaCandidates.put(view, list); }
                        synchronized (list) {
                            list.remove(url); list.add(url);
                            while (list.size() > 50) list.remove(0);
                        }
                    }
                } catch (Exception ignored) {}
                android.webkit.WebResourceResponse captured = interceptMediaCapture(view, request);
                if (captured != null) return captured;
                return super.shouldInterceptRequest(view, request);
            }
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                try { pageHosts.put(view, Uri.parse(url).getHost()); } catch (Exception ignored) {}
                injectBlobDownload(view);
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("https://")) return false;
                if (url.startsWith("mailto:") || url.startsWith("tel:")) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                    catch (Exception ignored) {}
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                try { pageHosts.put(view, Uri.parse(url).getHost()); } catch (Exception ignored) {}
                injectBlobDownload(view);
                CookieManager.getInstance().flush();
                if (execTitle != null && url != null && view == activeExec()) {
                    execTitle.setText(url.contains("accounts.google") ? "🔐 Login Google" :
                        url.contains("chatgpt") ? "✨ GPT · Buat Foto" :
                        url.contains("flow.google") ? "🎬 Flow · Buat Video" : "🌐 Browser Aplikasi");
                }
            }
        };
        execWeb.setWebViewClient(execClient);
        flowWeb.setWebViewClient(execClient);

        root = new FrameLayout(this);
        root.addView(web, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        execBox = new LinearLayout(this);
        execBox.setOrientation(LinearLayout.VERTICAL);
        execBox.setBackgroundColor(0xFFFFFFFF);
        execBox.setVisibility(View.GONE);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable headerBg = new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xFF020617, 0xFF0369A1, 0xFF0284C7});
        header.setBackground(headerBg);
        header.setPadding(dp(16), dp(13), dp(16), dp(11));
        header.setElevation(dp(4));

        execTitle = new TextView(this);
        execTitle.setText("Browser di dalam aplikasi");
        execTitle.setTextSize(16);
        execTitle.setTypeface(Typeface.DEFAULT_BOLD);
        execTitle.setTextColor(Color.WHITE);
        execTitle.setSingleLine(true);
        execTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(execTitle);

        TextView execSub = new TextView(this);
        execSub.setText("Prompt sudah tersalin · tempel, unggah referensi, lalu generate");
        execSub.setTextSize(11.5f);
        execSub.setTextColor(0xFFBAE6FD);
        execSub.setPadding(0, dp(2), 0, 0);
        execSub.setSingleLine(true);
        execSub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(execSub);
        execBox.addView(header);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(10), dp(8), dp(10), dp(2));
        tabs.setBackgroundColor(0xFFFFFFFF);
        gptTab = toolButton("✨", "Tab GPT", true, v -> switchExecTab(false));
        flowTab = toolButton("🎬", "Tab Flow", false, v -> switchExecTab(true));
        tabs.addView(gptTab);
        tabs.addView(flowTab);
        execBox.addView(tabs);

        execProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        execProgress.setMax(100);
        execBox.addView(execProgress, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(4)));

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.setPadding(dp(7), dp(7), dp(7), dp(7));
        tools.setBackgroundColor(0xFFFFFFFF);
        tools.setElevation(dp(3));
        tools.addView(toolButton("‹", "Aplikasi", false, v -> hideExecution()));
        tools.addView(toolButton("↩", "Mundur", false, v -> { if (activeExec().canGoBack()) activeExec().goBack(); }));
        tools.addView(toolButton("↻", "Ulang", false, v -> activeExec().reload()));
        tools.addView(toolButton("⧉", "Salin", true, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Prompt Affiliate", execPrompt));
            Toast.makeText(this, "Prompt tersalin", Toast.LENGTH_SHORT).show();
        }));
        saveVideoButton = toolButton("⬇", "Simpan Video", true, v -> {
            final WebView target = activeExec();
            if (!saveJobRunning.compareAndSet(false, true)) {
                setExecStatus("⏳ Penyimpanan video masih berjalan. Tunggu sampai selesai.");
                return;
            }
            setExecStatus("⏳ Mengambil video hasil Flow dari halaman ini…");
            new Thread(() -> {
              try {
                // 1) Sudah tertangkap utuh dari aliran pemutaran?
                if (publishCapture(target)) return;
                // 2) Persenjatai penangkap, lalu muat ulang video agar alirannya
                //    lewat penangkap dengan header aslinya.
                captureArmed = true;
                runOnUiThread(() -> {
                    injectBlobDownload(target);
                    target.postDelayed(() -> target.evaluateJavascript(
                        "window.__apsReloadVideoForCapture&&__apsReloadVideoForCapture()", null), 250);
                });
                long deadline = System.currentTimeMillis() + 40000;
                int lastPct = -1;
                while (System.currentTimeMillis() < deadline) {
                    try { Thread.sleep(1000); } catch (Exception ignored) {}
                    if (!captureArmed) return; // sudah diterbitkan
                    MediaCapture cap = mediaCaptures.get(target);
                    if (cap != null) {
                        if (cap.complete() && publishCapture(target)) return;
                        int pct = cap.percent();
                        if (pct != lastPct) {
                            lastPct = pct;
                            setExecStatus("⏳ Menangkap video Flow… " + pct
                                + "% terkumpul. Biarkan video berputar.");
                        }
                    }
                }
                // 3) Cadangan lama: kandidat jaringan + blob di halaman.
                if (target == flowWeb && tryNativeMediaDownload(target)) { captureArmed = false; return; }
                captureArmed = false;
                runOnUiThread(() -> {
                    injectBlobDownload(target);
                    target.postDelayed(() -> target.evaluateJavascript(
                        "window.__apsSaveCurrentVideo?__apsSaveCurrentVideo():"
                        + "AndroidExecDownload.reportError('Halaman belum siap. Tunggu video tampil, lalu tekan Simpan Video lagi.')", null), 250);
                });
              } finally { saveJobRunning.set(false); }
            }).start();
        });
        tools.addView(saveVideoButton);
        tools.addView(toolButton("🛡", "Browser", false, v -> openExternalFallback()));
        execBox.addView(tools);

        execStatus = new TextView(this);
        execStatus.setText("Status simpan: belum ada download. Video Flow tersimpan ke Galeri > Movies > Affiliate Prompt Studio.");
        execStatus.setTextSize(11.5f);
        execStatus.setTextColor(0xFF075985);
        execStatus.setBackgroundColor(0xFFE0F2FE);
        execStatus.setPadding(dp(12), dp(7), dp(12), dp(7));
        execBox.addView(execStatus);

        execFrame = new FrameLayout(this);
        execFrame.addView(execWeb, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        flowWeb.setVisibility(View.GONE);
        execFrame.addView(flowWeb, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        execBox.addView(execFrame, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(execBox, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        for (WebView v : new WebView[]{web, execWeb, flowWeb}) {
            if (v != null) { v.stopLoading(); v.destroy(); }
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (execBox != null && execBox.getVisibility() == View.VISIBLE) {
            if (activeExec().canGoBack()) activeExec().goBack();
            else hideExecution();
            return;
        }
        web.evaluateJavascript("window.closeTopModal&&closeTopModal()", value -> {
            if (!"true".equals(value)) {
                if (web.canGoBack()) web.goBack();
                else MainActivity.super.onBackPressed();
            }
        });
    }
}
