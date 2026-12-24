package id.nansmuse.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * Browser hiji profil. Unggal subclass jalan di proses sorangan (:p1..:p8)
 * sareng setDataDirectorySuffix misah, janten cookie/localStorage/cache
 * unggal profil leres-leres misah. Tanpa proxy — koneksi langsung.
 */
public abstract class BrowserActivity extends Activity {
    protected abstract int slot();

    private static boolean suffixSet = false;
    private WebView web;
    private EditText urlBar;
    private ProgressBar progress;
    private TextView chip;
    private SharedPreferences prefs;
    private String profileName;
    private boolean desktopMode = false;
    private String defaultUa;
    private ValueCallback<Uri[]> fileCallback;
    private static final int REQ_FILE = 42;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Kedah sateuacan WebView dijieun, sakali per proses.
        if (!suffixSet) {
            WebView.setDataDirectorySuffix("profile" + slot());
            suffixSet = true;
        }
        profileName = getIntent().getStringExtra("name");
        if (profileName == null) profileName = "Akun " + slot();
        prefs = getSharedPreferences("profile" + slot(), MODE_PRIVATE);
        desktopMode = prefs.getBoolean("desktop", false);
        buildUi();
        String last = prefs.getString("last_url", null);
        if (last != null && !last.startsWith("data:")) web.loadUrl(last);
        else loadHome();
    }

    private Button toolBtn(String label) {
        Button btn = new Button(this);
        btn.setText(label); btn.setTextSize(17);
        btn.setTextColor(0xFF34275E);
        btn.setBackground(round(0xFFE9E3FF, 12));
        btn.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.leftMargin = dp(4);
        btn.setLayoutParams(lp);
        return btn;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF4F1FF);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(8), dp(8), dp(4));

        chip = new TextView(this);
        chip.setText(profileName);
        chip.setTextColor(Color.WHITE); chip.setTextSize(13);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(10), dp(8), dp(10), dp(8));
        chip.setBackground(round(MainActivity.COLORS[(slot() - 1) % MainActivity.COLORS.length], 14));
        chip.setOnClickListener(v -> finish());
        top.addView(chip);

        urlBar = new EditText(this);
        urlBar.setHint("Alamat / pilarian…");
        urlBar.setSingleLine(true);
        urlBar.setTextSize(14);
        urlBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlBar.setBackground(round(Color.WHITE, 14));
        urlBar.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        ulp.leftMargin = dp(6);
        urlBar.setLayoutParams(ulp);
        urlBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                navigate(urlBar.getText().toString());
                return true;
            }
            return false;
        });
        urlBar.setOnFocusChangeListener((v, has) -> {
            if (has) urlBar.selectAll();
        });
        top.addView(urlBar);
        root.addView(top);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER);
        tools.setPadding(dp(8), dp(2), dp(8), dp(6));
        Button back = toolBtn("‹"); back.setOnClickListener(v -> { if (web.canGoBack()) web.goBack(); });
        Button fwd = toolBtn("›"); fwd.setOnClickListener(v -> { if (web.canGoForward()) web.goForward(); });
        Button reload = toolBtn("⟳"); reload.setOnClickListener(v -> web.reload());
        Button home = toolBtn("⌂"); home.setOnClickListener(v -> loadHome());
        Button profiles = toolBtn("👥"); profiles.setTextSize(14);
        profiles.setOnClickListener(v -> finish());
        Button menu = toolBtn("⋮"); menu.setOnClickListener(v -> showMenu());
        tools.addView(back); tools.addView(fwd); tools.addView(reload);
        tools.addView(home); tools.addView(profiles); tools.addView(menu);
        root.addView(tools);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(3)));
        root.addView(progress);

        web = new WebView(this);
        web.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        defaultUa = s.getUserAgentString();
        applyUa();

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                String url = req.getUrl().toString();
                if (url.startsWith("http://") || url.startsWith("https://")) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    Toast.makeText(BrowserActivity.this,
                        "Aplikasi kanggo tautan ieu teu kapendak", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap fav) {
                if (url != null && !url.startsWith("data:")) urlBar.setText(url);
            }
            @Override public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
                if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                    urlBar.setText(url);
                    prefs.edit().putString("last_url", url).apply();
                    CookieManager.getInstance().flush();
                }
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest req,
                                                  WebResourceError err) {
                if (req.isForMainFrame()) {
                    Toast.makeText(BrowserActivity.this,
                        "Teu tiasa muka halaman — pariksa internet teras cobi deui",
                        Toast.LENGTH_LONG).show();
                }
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler,
                                                     SslError err) {
                handler.cancel();
                Toast.makeText(BrowserActivity.this,
                    "Sertifikat situs bermasalah — halaman diblokir demi keamanan",
                    Toast.LENGTH_LONG).show();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int p) {
                progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
                progress.setProgress(p);
            }
            @Override public boolean onShowFileChooser(WebView view,
                    ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        web.setDownloadListener(new DownloadListener() {
            @Override public void onDownloadStart(String url, String ua, String cd,
                                                  String mime, long len) {
                try {
                    DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
                    r.setMimeType(mime);
                    String cookies = CookieManager.getInstance().getCookie(url);
                    if (cookies != null) r.addRequestHeader("Cookie", cookies);
                    r.addRequestHeader("User-Agent", ua);
                    String name = URLUtil.guessFileName(url, cd, mime);
                    r.setTitle(name);
                    r.setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                    DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                    dm.enqueue(r);
                    Toast.makeText(BrowserActivity.this,
                        "Ngundak: " + name, Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(BrowserActivity.this,
                        "Unduhan gagal dimimitian", Toast.LENGTH_LONG).show();
                }
            }
        });

        setContentView(root);
    }

    private void applyUa() {
        if (desktopMode) {
            web.getSettings().setUserAgentString(
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/120.0 Safari/537.36");
        } else {
            web.getSettings().setUserAgentString(defaultUa);
        }
    }

    private void navigate(String input) {
        String q = input == null ? "" : input.trim();
        if (q.isEmpty()) return;
        hideKeyboard();
        String url;
        if (q.startsWith("http://") || q.startsWith("https://")) {
            url = q;
        } else if (!q.contains(" ") && q.contains(".")
                && q.matches("^[A-Za-z0-9.-]+\\.[A-Za-z]{2,}([/?#].*)?$")) {
            url = "https://" + q;
        } else {
            try {
                url = "https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8");
            } catch (UnsupportedEncodingException e) {
                url = "https://www.google.com/search?q=" + q;
            }
        }
        web.loadUrl(url);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
        web.requestFocus();
    }

    private void loadHome() {
        String color = String.format("#%06X",
            0xFFFFFF & MainActivity.COLORS[(slot() - 1) % MainActivity.COLORS.length]);
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<style>body{font-family:sans-serif;background:#F4F1FF;color:#34275E;"
            + "margin:0;padding:24px}h1{font-size:24px;margin:8px 0 4px}"
            + "p{color:#5B5480;line-height:1.5}.grid{display:grid;"
            + "grid-template-columns:1fr 1fr;gap:12px;margin-top:18px}"
            + "a{display:block;background:#fff;border-radius:16px;padding:18px 14px;"
            + "text-decoration:none;color:#34275E;font-weight:bold;font-size:16px;"
            + "box-shadow:0 2px 10px rgba(52,39,94,.08)}"
            + ".chip{display:inline-block;background:" + color + ";color:#fff;"
            + "border-radius:999px;padding:5px 12px;font-size:13px;font-weight:bold}</style>"
            + "</head><body><span class='chip'>" + escape(profileName) + "</span>"
            + "<h1>Halo, ieu profil " + escape(profileName) + "</h1>"
            + "<p>Login di profil ieu misah ti profil sanes — cookie-na sorangan, "
            + "tanpa proxy. Pilih situs atanapi ketik alamat di luhur.</p>"
            + "<div class='grid'>"
            + link("https://m.facebook.com/", "Facebook")
            + link("https://www.instagram.com/", "Instagram")
            + link("https://www.tiktok.com/", "TikTok")
            + link("https://m.youtube.com/", "YouTube")
            + link("https://www.google.com/", "Google")
            + link("https://x.com/", "X / Twitter")
            + link("https://web.telegram.org/", "Telegram Web")
            + link("https://www.threads.net/", "Threads")
            + "</div><p style='font-size:12px;margin-top:18px'>Catetan: login Google "
            + "tiasa ditolak ku Google di browser WebView. Kanggo Google nganggo Chrome.</p>"
            + "</body></html>";
        web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
        urlBar.setText("");
        urlBar.setHint("Alamat / pilarian…");
    }

    private String link(String url, String label) {
        return "<a href='" + url + "'>" + label + "</a>";
    }

    private String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void showMenu() {
        String[] items = {
            desktopMode ? "Mode desktop: ON (ketuk kanggo pareum)"
                        : "Mode desktop: OFF (ketuk kanggo hurung)",
            "Buka halaman ieu di Chrome",
            "Hapus cookie & data profil ieu",
            "Tentang profil ieu"
        };
        new AlertDialog.Builder(this)
            .setTitle(profileName)
            .setItems(items, (d, which) -> {
                if (which == 0) {
                    desktopMode = !desktopMode;
                    prefs.edit().putBoolean("desktop", desktopMode).apply();
                    applyUa();
                    web.reload();
                } else if (which == 1) {
                    String url = web.getUrl();
                    if (url != null && url.startsWith("http")) {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                        catch (Exception e) {
                            Toast.makeText(this, "Chrome teu kapendak", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Toast.makeText(this, "Acan aya halaman anu dibuka",
                            Toast.LENGTH_SHORT).show();
                    }
                } else if (which == 2) {
                    confirmClear();
                } else {
                    new AlertDialog.Builder(this)
                        .setTitle("Profil " + profileName)
                        .setMessage("Profil ieu jalan di proses sorangan kalayan folder data "
                            + "sorangan, janten cookie, login, sareng localStorage-na misah "
                            + "ti profil sanes. Teu aya proxy — koneksi langsung ti HP Aa, "
                            + "IP-na sami kanggo sadaya profil. Situs tiasa wae menta "
                            + "verifikasi upami ningal seueur akun tina hiji HP.")
                        .setPositiveButton("Ngarti", null).show();
                }
            }).show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
            .setTitle("Hapus data profil ieu?")
            .setMessage("Cookie, login, cache, sareng localStorage profil \""
                + profileName + "\" bakal kahapus. Profil sanes teu kapangaruhan. "
                + "Aa kedah login deui di profil ieu.")
            .setPositiveButton("Hapus", (d, w) -> {
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(ok -> cm.flush());
                WebStorage.getInstance().deleteAllData();
                web.clearCache(true);
                web.clearHistory();
                web.clearFormData();
                prefs.edit().remove("last_url").apply();
                loadHome();
                Toast.makeText(this, "Data profil " + profileName + " tos dihapus",
                    Toast.LENGTH_LONG).show();
            })
            .setNegativeButton("Batal", null).show();
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_FILE && fileCallback != null) {
            Uri[] uris = null;
            if (result == RESULT_OK && data != null && data.getData() != null) {
                uris = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(uris);
            fileCallback = null;
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
        if (web != null) web.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }
}
