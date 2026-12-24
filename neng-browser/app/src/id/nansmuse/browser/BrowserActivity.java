package id.nansmuse.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DownloadManager;
import android.view.Window;
import android.widget.ScrollView;
import java.util.function.IntConsumer;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.animation.LayoutTransition;
import android.content.res.ColorStateList;
import android.webkit.WebResourceResponse;
import java.io.ByteArrayInputStream;
import android.webkit.CookieManager;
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
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Browser hiji profil v1.2: incognito, adblock, find, reader, zoom, share, QR, tab, bookmark, riwayat, mode poek,
 * ikon/warna profil, manajer unduhan dasar. Unggal subclass jalan di
 * proses sorangan (:p1..:p8) + setDataDirectorySuffix misah.
 */
public abstract class BrowserActivity extends Activity {
    protected abstract int slot();
    protected boolean incognito() { return false; }

    private static boolean suffixSet = false;
    private static final int MAX_TABS = 10;
    private final List<WebView> tabs = new ArrayList<>();
    private int current = 0;
    private FrameLayout container;
    private LinearLayout tabStrip;
    private LinearLayout root;
    private EditText urlBar;
    private ProgressBar progress;
    private TextView chip;
    private Button starBtn;
    private Button desktopBtn;
    private final List<Button> toolButtons = new ArrayList<>();
    private SharedPreferences prefs;
    private String profileName;
    private String profileIcon = "";
    private int profileColor;
    private boolean desktopMode = false;
    private boolean darkMode = false;
    private String defaultUa;
    private ValueCallback<Uri[]> fileCallback;
    private static final int REQ_FILE = 42;
    private static final int REQ_QR = 43;
    private boolean adBlock = true;
    private int blockedCount = 0;
    private int textZoom = 100;
    private LinearLayout findBar;
    private int lastTabCount = -1;
    private EditText findInput;
    private TextView findCount;
    private static final String[] AD_HOSTS = {
        "doubleclick.net","googlesyndication.com","googleadservices.com",
        "adservice.google.com","adservice.google.co.id","taboola.com",
        "outbrain.com","criteo.com","criteo.net","amazon-adsystem.com",
        "ads.yahoo.com","advertising.com","adnxs.com","rubiconproject.com",
        "pubmatic.com","openx.net","smartadserver.com","scorecardresearch.com",
        "quantserve.com","hotjar.com","mixpanel.com","segment.io",
        "ads-twitter.com","analytics.twitter.com","ads.linkedin.com",
        "snap.licdn.com","bat.bing.com","clarity.ms","mc.yandex.ru"
    };

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    private WebView web() { return tabs.isEmpty() ? null : tabs.get(current); }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }
    // UI modern bening: lavender glass
    private GradientDrawable glass(int alpha) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(darkMode ? (alpha<<24)|0x4A3A7A : (alpha<<24)|0xFFFFFF);
        g.setCornerRadius(dp(18));
        g.setStroke(dp(1), darkMode ? 0x80FFFFFF : 0xB3D9CCFF);
        return g;
    }
    private GradientDrawable pageGradient() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            darkMode ? new int[]{0xFF241A47,0xFF33265E,0xFF1D2F4D}
                     : new int[]{0xFFFFFFFF,0xFFF2F7FF,0xFFFFF6FA});
        return g;
    }
    private GradientDrawable chipGradient() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            incognito() ? new int[]{0xFF241A47,0xFF3B2A6B}
                        : new int[]{profileColor, 0xFF9B7EDE});
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), 0x66FFFFFF);
        return g;
    }
    private void pressFx(final View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction()==android.view.MotionEvent.ACTION_DOWN)
                view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start();
            else if (ev.getAction()==android.view.MotionEvent.ACTION_UP
                    || ev.getAction()==android.view.MotionEvent.ACTION_CANCEL)
                view.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            return false;
        });
    }
    private void animateIn(View v, long delay) {
        v.setAlpha(0f); v.setTranslationY(dp(14));
        v.animate().alpha(1f).translationY(0).setStartDelay(delay)
                .setDuration(320).setInterpolator(
                        new android.view.animation.DecelerateInterpolator()).start();
    }
    /** Menu premium: bottom sheet bodas transparan, item muncul staggered. */
    private void showGlassMenu(String title, String[] items, IntConsumer action) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(16), dp(14), dp(16), dp(18));
        GradientDrawable bgd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                darkMode ? new int[]{0xF03B2A6B, 0xE6241A47}
                         : new int[]{0xF2FFFFFF, 0xE6F4EFFF});
        bgd.setCornerRadius(dp(28));
        bgd.setStroke(dp(1), darkMode ? 0x66FFFFFF : 0xCCFFFFFF);
        sheet.setBackground(bgd);
        sheet.setElevation(dp(12));
        TextView handle = new TextView(this);
        handle.setText("— — —"); handle.setGravity(Gravity.CENTER);
        handle.setTextColor(darkMode ? 0xFFB9AEE0 : 0xFFC9BCE8); handle.setTextSize(12);
        sheet.addView(handle);
        TextView t = new TextView(this);
        t.setText(title); t.setTextSize(18); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ink()); t.setPadding(dp(4), dp(4), dp(4), dp(10));
        sheet.addView(t);
        ScrollView scroll = new ScrollView(this);
        LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listBox);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, dp(420)));
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            TextView row = new TextView(this);
            row.setText(items[i]); row.setTextSize(15.5f); row.setTextColor(ink());
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setBackground(glass(darkMode ? 0x80 : 0xB8));
            row.setElevation(dp(1));
            pressFx(row);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(6);
            row.setLayoutParams(lp);
            row.setOnClickListener(v -> { dialog.dismiss(); action.accept(which); });
            listBox.addView(row);
            animateIn(row, 40L + i * 35L);
        }
        dialog.setContentView(sheet);
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawableResource(android.R.color.transparent);
            win.setGravity(Gravity.BOTTOM);
            win.setLayout(-1, -2);
            win.setDimAmount(0.28f);
        }
        dialog.show();
        sheet.setAlpha(0f); sheet.setTranslationY(dp(48));
        sheet.animate().alpha(1f).translationY(0).setDuration(340)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
    }
    private int bg() { return darkMode ? 0xFF241A47 : 0xFFFBFAFF; }
    private int surface() { return darkMode ? 0xFF2A2145 : Color.WHITE; }
    private int ink() { return darkMode ? 0xFFF0EBFF : 0xFF34275E; }
    private int toolBg() { return darkMode ? 0xFF33285C : 0xFFE9E3FF; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!suffixSet) {
            WebView.setDataDirectorySuffix(incognito() ? "incognito" : "profile" + slot());
            suffixSet = true;
        }
        profileName = getIntent().getStringExtra("name");
        if (profileName == null) profileName = "Akun " + slot();
        profileIcon = getIntent().getStringExtra("icon");
        if (profileIcon == null) profileIcon = "";
        profileColor = getIntent().getIntExtra("color",
                incognito() ? 0xFF241A47
                : MainActivity.COLORS[(slot() - 1) % MainActivity.COLORS.length]);
        prefs = getSharedPreferences(incognito() ? "incognito" : "profile" + slot(), MODE_PRIVATE);
        desktopMode = !incognito() && prefs.getBoolean("desktop", false);
        darkMode = incognito() || prefs.getBoolean("dark", false);
        adBlock = prefs.getBoolean("adblock", true);
        textZoom = prefs.getInt("textzoom", 100);
        buildUi();
        restoreTabs();
    }

    private Button toolBtn(String label) {
        Button btn = new Button(this);
        btn.setText(label); btn.setTextSize(17);
        btn.setTextColor(ink());
        btn.setBackground(glass(darkMode?0xCC:0xB8));
        btn.setElevation(dp(2));
        pressFx(btn);
        btn.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(42));
        lp.leftMargin = dp(2);
        btn.setLayoutParams(lp);
        toolButtons.add(btn);
        return btn;
    }

    private void buildUi() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageGradient());
        root.setLayoutTransition(new LayoutTransition());

        // Tab strip
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabStrip = new LinearLayout(this);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabStrip.setPadding(dp(8), dp(8), dp(8), dp(2));
        tabScroll.addView(tabStrip);
        root.addView(tabScroll);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(4), dp(8), dp(4));

        chip = new TextView(this);
        chip.setText((profileIcon.isEmpty() ? "" : profileIcon + " ") + profileName);
        chip.setTextColor(Color.WHITE); chip.setTextSize(13);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(10), dp(8), dp(10), dp(8));
        chip.setBackground(chipGradient());
        chip.setElevation(dp(3));
        pressFx(chip);
        chip.setOnClickListener(v -> finish());
        top.addView(chip);

        urlBar = new EditText(this);
        urlBar.setHint("Alamat / pilarian…");
        urlBar.setSingleLine(true);
        urlBar.setTextSize(14);
        urlBar.setTextColor(ink());
        urlBar.setHintTextColor(darkMode ? 0xFF9A8FC7 : 0xFF7A7396);
        urlBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlBar.setBackground(glass(darkMode?0xD9:0xCC));
        urlBar.setElevation(dp(2));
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
        urlBar.setOnFocusChangeListener((v, has) -> { if (has) urlBar.selectAll(); });
        top.addView(urlBar);
        root.addView(top);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER);
        tools.setPadding(dp(8), dp(6), dp(8), dp(6));
        tools.setBackground(glass(darkMode?0x99:0x80));
        LinearLayout.LayoutParams toolsLp = new LinearLayout.LayoutParams(-1,-2);
        toolsLp.leftMargin=dp(10); toolsLp.rightMargin=dp(10); toolsLp.bottomMargin=dp(6);
        tools.setLayoutParams(toolsLp);
        Button back = toolBtn("‹"); back.setOnClickListener(v -> { if (web().canGoBack()) web().goBack(); });
        Button fwd = toolBtn("›"); fwd.setOnClickListener(v -> { if (web().canGoForward()) web().goForward(); });
        Button reload = toolBtn("⟳"); reload.setOnClickListener(v -> web().reload());
        Button home = toolBtn("⌂"); home.setOnClickListener(v -> loadHome(web()));
        starBtn = toolBtn("☆"); starBtn.setOnClickListener(v -> toggleBookmark());
        desktopBtn = toolBtn("🖥"); desktopBtn.setTextSize(13);
        desktopBtn.setOnClickListener(v -> toggleDesktop());
        updateDesktopBtn();
        Button profiles = toolBtn("👥"); profiles.setTextSize(14);
        profiles.setOnClickListener(v -> finish());
        Button menu = toolBtn("⋮"); menu.setOnClickListener(v -> showMenu());
        tools.addView(back); tools.addView(fwd); tools.addView(reload);
        tools.addView(home); tools.addView(starBtn); tools.addView(desktopBtn);
        tools.addView(profiles); tools.addView(menu);
        root.addView(tools);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(3)));
        progress.setProgressTintList(ColorStateList.valueOf(0xFF7C5CD6));
        root.addView(progress);
        buildFindBar();

        container = new FrameLayout(this);
        container.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(container);

        animateIn(chip, 60); animateIn(urlBar, 120); animateIn(tools, 180);
        setContentView(root);
        root.setAlpha(0f); root.setTranslationY(dp(10));
        root.animate().alpha(1f).translationY(0).setDuration(320).start();
    }

    private void buildFindBar() {
        findBar = new LinearLayout(this);
        findBar.setOrientation(LinearLayout.HORIZONTAL);
        findBar.setGravity(Gravity.CENTER_VERTICAL);
        findBar.setPadding(dp(8), dp(4), dp(8), dp(4));
        findBar.setBackground(glass(darkMode?0xE6:0xE0));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
        lp.leftMargin=dp(10); lp.rightMargin=dp(10); lp.bottomMargin=dp(6);
        findBar.setLayoutParams(lp);
        findBar.setVisibility(View.GONE);
        findInput = new EditText(this);
        findInput.setHint("Pilari dina halaman…");
        findInput.setSingleLine(true); findInput.setTextSize(14);
        findInput.setTextColor(ink());
        findInput.setBackground(glass(darkMode?0xCC:0xB8));
        findInput.setPadding(dp(12),dp(6),dp(12),dp(6));
        findInput.setLayoutParams(new LinearLayout.LayoutParams(0,dp(42),1f));
        findInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        findInput.setOnEditorActionListener((v,a,e)->{ doFind(); return true; });
        findBar.addView(findInput);
        findCount = new TextView(this);
        findCount.setText(""); findCount.setTextColor(ink()); findCount.setTextSize(13);
        findCount.setPadding(dp(8),0,dp(4),0);
        findBar.addView(findCount);
        Button prev = toolBtn("↑"); prev.setOnClickListener(v->{ if(web()!=null) web().findNext(false); });
        Button next = toolBtn("↓"); next.setOnClickListener(v->{ if(web()!=null) web().findNext(true); });
        Button close = toolBtn("✕"); close.setOnClickListener(v->hideFind());
        findBar.addView(prev); findBar.addView(next); findBar.addView(close);
        root.addView(findBar);
    }
    private void showFind() {
        findBar.setVisibility(View.VISIBLE);
        findBar.setAlpha(0f); findBar.animate().alpha(1f).setDuration(180).start();
        findInput.requestFocus();
        InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if (imm!=null) imm.showSoftInput(findInput, InputMethodManager.SHOW_IMPLICIT);
    }
    private void hideFind() {
        if (web()!=null) web().clearMatches();
        findBar.animate().alpha(0f).setDuration(140)
            .withEndAction(()->findBar.setVisibility(View.GONE)).start();
        hideKeyboard();
    }
    private void doFind() {
        String q=findInput.getText().toString().trim();
        if (q.isEmpty()||web()==null) return;
        web().setFindListener((active,total,done)->{
            if (done) findCount.setText(total==0 ? "0" : (active+1)+"/"+total);
        });
        web().findAllAsync(q);
        hideKeyboard();
    }

    // ---------- Tabs ----------
    private WebView newTabWebView() {
        WebView w = new WebView(this);
        w.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(textZoom);
        if (incognito()) {
            s.setCacheMode(WebSettings.LOAD_NO_CACHE);
            s.setSaveFormData(false);
        }
        if (defaultUa == null) defaultUa = s.getUserAgentString();
        applyUa(w); applyDark(w);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(w, !incognito());

        w.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,
                    WebResourceRequest req) {
                if (adBlock && req != null && req.getUrl() != null
                        && !req.isForMainFrame()) {
                    String host = req.getUrl().getHost();
                    if (host != null) {
                        host = host.toLowerCase(Locale.US);
                        for (String ad : AD_HOSTS) {
                            if (host.equals(ad) || host.endsWith("." + ad)) {
                                blockedCount++;
                                return new WebResourceResponse("text/plain","utf-8",
                                    new ByteArrayInputStream(new byte[0]));
                            }
                        }
                    }
                }
                return null;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                String url = req.getUrl().toString();
                if (url.startsWith("http://") || url.startsWith("https://")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                catch (Exception e) {
                    Toast.makeText(BrowserActivity.this,
                        "Aplikasi kanggo tautan ieu teu kapendak", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap fav) {
                if (view == web()) urlBar.setText(url != null && url.startsWith("http") ? url : "");
            }
            @Override public void onPageFinished(WebView view, String url) {
                if (view == web()) {
                    progress.setVisibility(View.GONE);
                    if (url != null && url.startsWith("http")) urlBar.setText(url);
                    updateStar();
                }
                if (url != null && url.startsWith("http") && !incognito()) {
                    addHistory(view.getTitle(), url);
                    prefs.edit().putString("last_url", url).apply();
                    CookieManager.getInstance().flush();
                }
                refreshTabStrip(); saveTabs();
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest req,
                                                  WebResourceError err) {
                if (req.isForMainFrame()) Toast.makeText(BrowserActivity.this,
                    "Teu tiasa muka halaman — pariksa internet teras cobi deui",
                    Toast.LENGTH_LONG).show();
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler,
                                                     SslError err) {
                handler.cancel();
                Toast.makeText(BrowserActivity.this,
                    "Sertifikat situs bermasalah — halaman diblokir demi keamanan",
                    Toast.LENGTH_LONG).show();
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int p) {
                if (view != web()) return;
                progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
                progress.setProgress(p);
            }
            @Override public void onReceivedTitle(WebView view, String title) {
                refreshTabStrip();
            }
            @Override public boolean onShowFileChooser(WebView view,
                    ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try { startActivityForResult(params.createIntent(), REQ_FILE); }
                catch (Exception e) { fileCallback = null; return false; }
                return true;
            }
        });
        w.setDownloadListener((url, ua, cd, mime, len) -> startDownload(url, ua, cd, mime));
        return w;
    }

    private void addTab(String url, boolean select) {
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(this, "Maksimal " + MAX_TABS + " tab", Toast.LENGTH_SHORT).show();
            return;
        }
        WebView w = newTabWebView();
        tabs.add(w);
        container.addView(w);
        if (url == null || url.equals("home")) loadHome(w); else w.loadUrl(url);
        if (select || tabs.size() == 1) selectTab(tabs.size() - 1);
        refreshTabStrip(); saveTabs();
    }

    private void selectTab(int idx) {
        if (idx < 0 || idx >= tabs.size()) return;
        current = idx;
        for (int i = 0; i < tabs.size(); i++)
            tabs.get(i).setVisibility(i == current ? View.VISIBLE : View.GONE);
        String url = web().getUrl();
        urlBar.setText(url != null && url.startsWith("http") ? url : "");
        updateStar(); refreshTabStrip(); saveTabs();
    }

    private void closeTab(int idx) {
        if (tabs.size() <= 1) { loadHome(web()); return; }
        WebView w = tabs.remove(idx);
        container.removeView(w);
        w.stopLoading(); w.destroy();
        if (current >= tabs.size()) current = tabs.size() - 1;
        selectTab(current);
    }

    private void refreshTabStrip() {
        if (tabStrip == null) return;
        boolean countChanged = tabs.size() != lastTabCount;
        lastTabCount = tabs.size();
        tabStrip.removeAllViews();
        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            String title = tabs.get(i).getTitle();
            String u0 = tabs.get(i).getUrl();
            if (title == null || title.trim().isEmpty()
                    || title.trim().equalsIgnoreCase("about:blank")
                    || u0 == null || u0.startsWith("data:")
                    || u0.equals("about:blank")) {
                title = (u0 != null && u0.startsWith("http"))
                        ? u0.replaceFirst("^https?://(www\\.)?", "")
                        : (incognito() ? "🕶 Incognito" : "🏠 Beranda");
            }
            if (title.length() > 16) title = title.substring(0, 16) + "…";
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.HORIZONTAL);
            tab.setGravity(Gravity.CENTER_VERTICAL);
            tab.setPadding(dp(10), dp(6), dp(4), dp(6));
            tab.setBackground(i == current ? chipGradient() : glass(darkMode?0xB8:0x99));
            tab.setElevation(dp(2));
            pressFx(tab);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(36));
            lp.rightMargin = dp(6);
            tab.setLayoutParams(lp);
            TextView t = new TextView(this);
            t.setText(title); t.setTextSize(12.5f);
            t.setTextColor(i == current ? Color.WHITE : ink());
            if (i == current) t.setTypeface(Typeface.DEFAULT_BOLD);
            tab.addView(t);
            TextView x = new TextView(this);
            x.setText("  ✕"); x.setTextSize(12.5f);
            x.setTextColor(i == current ? Color.WHITE : ink());
            x.setPadding(dp(4), 0, dp(4), 0);
            x.setOnClickListener(v -> closeTab(idx));
            tab.addView(x);
            tab.setOnClickListener(v -> selectTab(idx));
            tabStrip.addView(tab);
            if (countChanged) animateIn(tab, idx * 45L);
        }
        Button plus = new Button(this);
        plus.setText("+ Tab"); plus.setTextSize(12.5f);
        plus.setTextColor(ink());
        plus.setBackground(glass(darkMode?0xB8:0x99));
        plus.setElevation(dp(2));
        pressFx(plus);
        plus.setPadding(dp(10), 0, dp(10), 0);
        plus.setLayoutParams(new LinearLayout.LayoutParams(-2, dp(36)));
        plus.setOnClickListener(v -> addTab(null, true));
        tabStrip.addView(plus);
    }

    private void saveTabs() {
        if (incognito()) return;
        StringBuilder sb = new StringBuilder();
        for (WebView w : tabs) {
            String u = w.getUrl();
            sb.append(u != null && u.startsWith("http") ? u : "home").append("\n");
        }
        prefs.edit().putString("tabs", sb.toString())
                .putInt("tab_current", current).apply();
    }

    private void restoreTabs() {
        if (incognito()) { addTab(null, true); return; }
        String saved = prefs.getString("tabs", null);
        if (saved != null && !saved.trim().isEmpty()) {
            String[] urls = saved.split("\n");
            for (String u : urls) {
                if (!u.trim().isEmpty() && tabs.size() < MAX_TABS) addTab(u.trim(), false);
            }
            int cur = prefs.getInt("tab_current", 0);
            if (!tabs.isEmpty()) { selectTab(Math.min(cur, tabs.size() - 1)); return; }
        }
        String last = prefs.getString("last_url", null);
        addTab(last != null && last.startsWith("http") ? last : null, true);
    }

    // ---------- Bookmarks / History / Downloads (JSON di prefs profil) ----------
    private JSONArray loadJson(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    private void saveJson(String key, JSONArray arr) {
        prefs.edit().putString(key, arr.toString()).apply();
    }

    private boolean isBookmarked(String url) {
        JSONArray a = loadJson("bookmarks");
        for (int i = 0; i < a.length(); i++)
            if (url.equals(a.optJSONObject(i) != null ? a.optJSONObject(i).optString("u") : ""))
                return true;
        return false;
    }
    private void updateStar() {
        if (starBtn == null || web() == null) return;
        String u = web().getUrl();
        starBtn.setText(u != null && u.startsWith("http") && isBookmarked(u) ? "★" : "☆");
    }
    private void toggleBookmark() {
        if (incognito()) {
            Toast.makeText(this, "Mode incognito: bookmark teu disimpen", Toast.LENGTH_SHORT).show();
            return;
        }
        String url = web().getUrl();
        if (url == null || !url.startsWith("http")) {
            Toast.makeText(this, "Buka halaman heula kanggo bookmark", Toast.LENGTH_SHORT).show();
            return;
        }
        JSONArray a = loadJson("bookmarks");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && url.equals(o.optString("u"))) {
                a.remove(i); saveJson("bookmarks", a); updateStar();
                Toast.makeText(this, "Bookmark dihapus", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        try {
            JSONObject o = new JSONObject();
            o.put("t", web().getTitle() != null ? web().getTitle() : url);
            o.put("u", url);
            JSONArray n = new JSONArray(); n.put(o);
            for (int i = 0; i < a.length(); i++) n.put(a.get(i));
            saveJson("bookmarks", n); updateStar();
            Toast.makeText(this, "Bookmark disimpen ★", Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {}
    }

    private void addHistory(String title, String url) {
        JSONArray a = loadJson("history");
        JSONObject first = a.length() > 0 ? a.optJSONObject(0) : null;
        if (first != null && url.equals(first.optString("u"))) return;
        try {
            JSONObject o = new JSONObject();
            o.put("t", title != null && !title.trim().isEmpty() ? title : url);
            o.put("u", url); o.put("time", System.currentTimeMillis());
            JSONArray n = new JSONArray(); n.put(o);
            for (int i = 0; i < a.length() && n.length() < 100; i++) n.put(a.get(i));
            saveJson("history", n);
        } catch (Exception ignored) {}
    }

    private void showList(String title, String key, boolean withTime) {
        JSONArray a = loadJson(key);
        if (a.length() == 0) {
            Toast.makeText(this, title + " masih kosong", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[a.length()];
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM HH:mm", new Locale("id"));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            String t = o != null ? o.optString("t", o.optString("u")) : "?";
            String u = o != null ? o.optString("u") : "";
            labels[i] = t + "\n" + u.replaceFirst("^https?://(www\\.)?", "")
                    + (withTime && o != null && o.optLong("time") > 0
                        ? " • " + fmt.format(new Date(o.optLong("time"))) : "");
        }
        new AlertDialog.Builder(this).setTitle(title + " — " + profileName)
            .setItems(labels, (d, which) -> {
                JSONObject o = a.optJSONObject(which);
                if (o != null) web().loadUrl(o.optString("u"));
            })
            .setNeutralButton("Hapus sadayana", (d, w) -> {
                saveJson(key, new JSONArray()); updateStar();
                Toast.makeText(this, title + " dihapus", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Tutup", null).show();
    }

    private void startDownload(String url, String ua, String cd, String mime) {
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
            long id = dm.enqueue(r);
            if (!incognito()) try {
                JSONObject o = new JSONObject();
                o.put("t", name); o.put("u", url);
                o.put("time", System.currentTimeMillis()); o.put("id", id);
                JSONArray a = loadJson("downloads");
                JSONArray n = new JSONArray(); n.put(o);
                for (int i = 0; i < a.length() && n.length() < 50; i++) n.put(a.get(i));
                saveJson("downloads", n);
            } catch (Exception ignored) {}
            Toast.makeText(this, "Ngundak: " + name, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Unduhan gagal dimimitian", Toast.LENGTH_LONG).show();
        }
    }

    private String downloadStatus(long id) {
        try {
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            Cursor c = dm.query(new DownloadManager.Query().setFilterById(id));
            if (c != null && c.moveToFirst()) {
                int st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                long done = c.getLong(c.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                long total = c.getLong(c.getColumnIndexOrThrow(
                        DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                c.close();
                if (st == DownloadManager.STATUS_SUCCESSFUL) return "beres ✓";
                if (st == DownloadManager.STATUS_FAILED) return "gagal";
                if (st == DownloadManager.STATUS_RUNNING)
                    return total > 0 ? (done * 100 / total) + "%" : "jalan…";
                if (st == DownloadManager.STATUS_PAUSED) return "reureuh";
                return "ngantri";
            }
            if (c != null) c.close();
        } catch (Exception ignored) {}
        return "teu kapendak";
    }

    private void showDownloads() {
        JSONArray a = loadJson("downloads");
        if (a.length() == 0) {
            Toast.makeText(this, "Acan aya unduhan di profil ieu", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[a.length()];
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM HH:mm", new Locale("id"));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            labels[i] = (o != null ? o.optString("t") : "?") + "\n"
                    + downloadStatus(o != null ? o.optLong("id", -1) : -1)
                    + " • " + fmt.format(new Date(o != null ? o.optLong("time") : 0));
        }
        new AlertDialog.Builder(this).setTitle("Unduhan — " + profileName)
            .setItems(labels, (d, which) -> {
                try { startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)); }
                catch (Exception e) {
                    Toast.makeText(this, "Buka folder Download di file manager",
                            Toast.LENGTH_LONG).show();
                }
            })
            .setNeutralButton("Hapus daptar", (d, w) -> saveJson("downloads", new JSONArray()))
            .setNegativeButton("Tutup", null).show();
    }

    // ---------- Umum ----------
    private void applyUa(WebView w) {
        w.getSettings().setUserAgentString(desktopMode
            ? "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
              + "(KHTML, like Gecko) Chrome/120.0 Safari/537.36"
            : defaultUa);
    }
    private void updateDesktopBtn() {
        if (desktopBtn == null) return;
        desktopBtn.setText(desktopMode ? "🖥✓" : "🖥");
        desktopBtn.setTextColor(desktopMode ? Color.WHITE : ink());
        desktopBtn.setBackground(desktopMode ? chipGradient() : glass(darkMode?0xCC:0xD9));
    }
    private void toggleDesktop() {
        desktopMode = !desktopMode;
        prefs.edit().putBoolean("desktop", desktopMode).apply();
        for (WebView w : tabs) applyUa(w);
        updateDesktopBtn();
        Toast.makeText(this, desktopMode ? "Mode desktop ON 🖥" : "Mode desktop OFF — tampilan HP",
                Toast.LENGTH_SHORT).show();
        if (web() != null) web().reload();
    }
    private void applyDark(WebView w) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                w.getSettings().setForceDark(darkMode
                        ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
            } catch (Exception ignored) {}
        }
    }
    private void applyTheme() {
        root.setBackground(pageGradient());
        root.setLayoutTransition(new LayoutTransition());
        urlBar.setBackground(glass(darkMode?0xD9:0xCC));
        urlBar.setElevation(dp(2));
        urlBar.setTextColor(ink());
        for (Button btn : toolButtons) {
            btn.setBackground(glass(darkMode?0xCC:0xB8));
            btn.setTextColor(ink());
        }
        for (WebView w : tabs) applyDark(w);
        updateDesktopBtn();
        refreshTabStrip();
    }

    private void navigate(String input) {
        String q = input == null ? "" : input.trim();
        if (q.isEmpty()) return;
        hideKeyboard();
        String url;
        if (q.startsWith("http://") || q.startsWith("https://")) url = q;
        else if (!q.contains(" ") && q.contains(".")
                && q.matches("^[A-Za-z0-9.-]+\\.[A-Za-z]{2,}([/?#].*)?$")) url = "https://" + q;
        else {
            try { url = "https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8"); }
            catch (UnsupportedEncodingException e) { url = "https://www.google.com/search?q=" + q; }
        }
        web().loadUrl(url);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null)
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        if (web() != null) web().requestFocus();
    }

    private void loadHome(WebView w) {
        if (w == null) return;
        String color = String.format("#%06X", 0xFFFFFF & profileColor);
        String bgC = darkMode ? "#241A47" : "#FBFAFF";
        String inkC = darkMode ? "#F0EBFF" : "#34275E";
        String cardC = darkMode ? "#2A2145" : "#FFFFFF";
        String subC = darkMode ? "#B9AEE0" : "#5B5480";
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<style>body{font-family:sans-serif;background:" + bgC + ";color:" + inkC + ";"
            + "margin:0;padding:24px}h1{font-size:24px;margin:8px 0 4px}"
            + "p{color:" + subC + ";line-height:1.5}.grid{display:grid;"
            + "grid-template-columns:1fr 1fr;gap:12px;margin-top:18px}"
            + "a{display:block;background:" + (darkMode?"rgba(255,255,255,.14)":"rgba(255,255,255,.85)") + ";border:1px solid rgba(216,204,255,.8);border-radius:20px;padding:18px 14px;"
            + "text-decoration:none;color:" + inkC + ";font-weight:bold;font-size:16px;"
            + "box-shadow:0 2px 10px rgba(52,39,94,.08)}"
            + "@keyframes fadeUp{from{opacity:0;transform:translateY(16px)}"
            + "to{opacity:1;transform:none}}"
            + "a{animation:fadeUp .45s both}"
            + "a:nth-child(2){animation-delay:.05s}a:nth-child(3){animation-delay:.1s}"
            + "a:nth-child(4){animation-delay:.15s}a:nth-child(5){animation-delay:.2s}"
            + "a:nth-child(6){animation-delay:.25s}a:nth-child(7){animation-delay:.3s}"
            + "a:nth-child(8){animation-delay:.35s}a:nth-child(9){animation-delay:.4s}"
            + "a:nth-child(10){animation-delay:.45s}a:nth-child(11){animation-delay:.5s}"
            + "a:nth-child(12){animation-delay:.55s}"
            + "h1,p,.chip{animation:fadeUp .4s both}"
            + ".chip{display:inline-block;background:" + color + ";color:#fff;"
            + "border-radius:999px;padding:5px 12px;font-size:13px;font-weight:bold}</style>"
            + "</head><body><span class='chip'>"
            + escape((profileIcon.isEmpty() ? "" : profileIcon + " ") + profileName) + "</span>"
            + "<h1>Halo, ieu profil " + escape(profileName) + "</h1>"
            + (incognito()
                ? "<p>Mode incognito: riwayat, bookmark, sareng tab teu disimpen. "
                  + "Cookie & cache dihapus pas kaluar. IP tetep sami, sanes proxy.</p>"
                : "<p>Login di profil ieu misah ti profil sanes — cookie-na sorangan, "
                  + "tanpa proxy. Tab, bookmark, sareng riwayat oge misah per profil.</p>")
            + "<div class='grid'>" + speedDialHtml() + "</div>"
            + "<p style='font-size:12px;margin-top:18px'>Speed dial tiasa digentos: "
            + "menu ⋮ → Tambah / Hapus speed dial. Catetan: login Google "
            + "tiasa ditolak ku Google di browser WebView. Kanggo Google nganggo Chrome.</p>"
            + "</body></html>";
        w.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
        if (w == web()) { urlBar.setText(""); updateStar(); }
    }

    private String link(String url, String label) {
        return "<a href='" + escape(url).replace("'", "&#39;") + "'>"
                + escape(label) + "</a>";
    }
    private JSONArray speedDial() {
        JSONArray a = loadJson("speeddial");
        if (a.length() > 0) return a;
        String[][] def = {
            {"🔐 Vault (sandi)", "https://nansmuse.github.io/Nansmuse/vault/"},
            {"📘 Facebook", "https://m.facebook.com/"},
            {"📸 Instagram", "https://www.instagram.com/"},
            {"🎵 TikTok", "https://www.tiktok.com/"},
            {"▶️ YouTube", "https://m.youtube.com/"},
            {"🔎 Google", "https://www.google.com/"},
            {"✖️ X / Twitter", "https://x.com/"},
            {"✈️ Telegram Web", "https://web.telegram.org/"},
            {"🧵 Threads", "https://www.threads.net/"},
            {"🤖 ChatGPT", "https://chatgpt.com/"},
            {"✨ Gemini", "https://gemini.google.com/"}
        };
        try {
            for (String[] d : def) {
                JSONObject o = new JSONObject();
                o.put("t", d[0]); o.put("u", d[1]); a.put(o);
            }
        } catch (Exception ignored) {}
        return a;
    }
    private void addSpeedDial() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText nameIn = new EditText(this);
        nameIn.setHint("Nami pintasan, misal: 🌸 Toko Aa");
        final EditText urlIn = new EditText(this);
        urlIn.setHint("Alamat, misal: tokopedia.com");
        String cur = web() != null ? web().getUrl() : null;
        if (cur != null && cur.startsWith("http")) {
            urlIn.setText(cur);
            if (web().getTitle() != null) nameIn.setText(web().getTitle());
        }
        box.addView(nameIn); box.addView(urlIn);
        new AlertDialog.Builder(this).setTitle("⭐ Tambah speed dial")
            .setMessage("Pintasan di beranda profil ieu. Profil sanes teu kapangaruhan.")
            .setView(box)
            .setPositiveButton("Simpen", (d, w) -> {
                String n = nameIn.getText().toString().trim();
                String u = urlIn.getText().toString().trim();
                if (u.isEmpty()) {
                    Toast.makeText(this, "Alamatna kosong", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
                if (n.isEmpty()) n = u.replaceFirst("^https?://(www\\.)?", "");
                try {
                    JSONArray a = speedDial();
                    JSONObject o = new JSONObject(); o.put("t", n); o.put("u", u);
                    a.put(o); saveJson("speeddial", a);
                    Toast.makeText(this, "Speed dial disimpen ⭐", Toast.LENGTH_SHORT).show();
                    String cu = web() != null ? web().getUrl() : null;
                    if (cu == null || !cu.startsWith("http")) loadHome(web());
                } catch (Exception ignored) {}
            })
            .setNegativeButton("Batal", null).show();
    }
    private void removeSpeedDial() {
        final JSONArray a = speedDial();
        if (a.length() == 0) return;
        String[] labels = new String[a.length()];
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            labels[i] = o != null ? o.optString("t", o.optString("u")) : "?";
        }
        new AlertDialog.Builder(this).setTitle("Hapus speed dial — ketuk anu bade dihapus")
            .setItems(labels, (d, which) -> {
                a.remove(which); saveJson("speeddial", a);
                Toast.makeText(this, "Speed dial dihapus", Toast.LENGTH_SHORT).show();
                String cu = web() != null ? web().getUrl() : null;
                if (cu == null || !cu.startsWith("http")) loadHome(web());
            })
            .setNeutralButton("Balikkeun standar", (d, w) -> {
                saveJson("speeddial", new JSONArray());
                String cu = web() != null ? web().getUrl() : null;
                if (cu == null || !cu.startsWith("http")) loadHome(web());
            })
            .setNegativeButton("Tutup", null).show();
    }
    private void openVault() {
        try {
            Intent launch = getPackageManager()
                    .getLaunchIntentForPackage("id.nansmuse.vault");
            if (launch != null) {
                startActivity(launch);
                Toast.makeText(this, "Muka aplikasi Vault 🔐", Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (Exception ignored) {}
        addTab("https://nansmuse.github.io/Nansmuse/vault/", true);
        Toast.makeText(this, "Vault dibuka di tab anyar 🔐", Toast.LENGTH_SHORT).show();
    }
    private void translatePage() {
        final String url = web() != null ? web().getUrl() : null;
        if (url == null || !url.startsWith("http")) {
            Toast.makeText(this, "Buka halaman heula kanggo ditarjamahkeun",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("🌐 Tarjamahkeun halaman ieu ka…")
            .setItems(new CharSequence[]{"🇮🇩 Indonesia", "🌸 Sunda", "🇬🇧 English"},
                (d, which) -> {
                    String tl = which == 0 ? "id" : (which == 1 ? "su" : "en");
                    try {
                        addTab("https://translate.google.com/translate?sl=auto&tl=" + tl
                                + "&u=" + URLEncoder.encode(url, "UTF-8"), true);
                    } catch (Exception e) {
                        Toast.makeText(this, "Tarjamahan gagal dimimitian",
                                Toast.LENGTH_SHORT).show();
                    }
                })
            .setNegativeButton("Batal", null).show();
    }
    private String speedDialHtml() {
        StringBuilder sb = new StringBuilder();
        JSONArray a = speedDial();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) sb.append(link(o.optString("u"), o.optString("t", o.optString("u"))));
        }
        return sb.toString();
    }
    private String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void showMenu() {
        String[] items = {
            "＋  Tab anyar",
            "🔖  Bookmark",
            "🕘  Riwayat",
            "⬇  Unduhan",
            "🔍  Pilari dina halaman (find)",
            "📖  Mode maca (reader)",
            "🔠  Ukuran téks: " + textZoom + "%",
            "↗  Bagikeun halaman (share)",
            "📷  Scan QR",
            "🔐  Vault — manajer sandi",
            "🌐  Tarjamahkeun halaman",
            "⭐  Tambah speed dial (beranda)",
            "🗑  Hapus speed dial",
            adBlock ? "🛡  Adblock: ON (" + blockedCount + " diblokir) — ketuk kanggo pareum"
                    : "🛡  Adblock: OFF — ketuk kanggo hurung",
            darkMode ? "🌙  Mode poek: ON (ketuk kanggo pareum)"
                     : "🌙  Mode poek: OFF (ketuk kanggo hurung)",
            desktopMode ? "🖥  Mode desktop: ON (ketuk kanggo pareum)"
                        : "🖥  Mode desktop: OFF (ketuk kanggo hurung)",
            "🌐  Buka halaman ieu di Chrome",
            "🧹  Hapus cookie & data profil ieu",
            "💜  Tentang profil ieu"
        };
        showGlassMenu(profileName, items, which -> {
                switch (which) {
                    case 0: addTab(null, true); break;
                    case 1: showList("Bookmark", "bookmarks", false); break;
                    case 2: showList("Riwayat", "history", true); break;
                    case 3: showDownloads(); break;
                    case 4: showFind(); break;
                    case 5: readerMode(); break;
                    case 6: textZoomDialog(); break;
                    case 7: sharePage(); break;
                    case 8: scanQr(); break;
                    case 9: openVault(); break;
                    case 10: translatePage(); break;
                    case 11: addSpeedDial(); break;
                    case 12: removeSpeedDial(); break;
                    case 13:
                        adBlock = !adBlock;
                        prefs.edit().putBoolean("adblock", adBlock).apply();
                        Toast.makeText(this, adBlock ? "Adblock hurung" : "Adblock pareum",
                                Toast.LENGTH_SHORT).show();
                        web().reload();
                        break;
                    case 14:
                        darkMode = !darkMode;
                        prefs.edit().putBoolean("dark", darkMode).apply();
                        applyTheme();
                        String u = web().getUrl();
                        if (u == null || u.startsWith("data:")) loadHome(web());
                        break;
                    case 15: toggleDesktop(); break;
                    case 16: {
                        String url = web().getUrl();
                        if (url != null && url.startsWith("http")) {
                            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                            catch (Exception e) {
                                Toast.makeText(this, "Chrome teu kapendak", Toast.LENGTH_SHORT).show();
                            }
                        } else Toast.makeText(this, "Acan aya halaman anu dibuka",
                                Toast.LENGTH_SHORT).show();
                        break;
                    }
                    case 17: confirmClear(); break;
                    default:
                        new AlertDialog.Builder(this)
                            .setTitle("Profil " + profileName)
                            .setMessage("Profil ieu jalan di proses sorangan kalayan folder data "
                                + "sorangan, janten cookie, login, localStorage, tab, bookmark, "
                                + "sareng riwayatna misah ti profil sanes. Teu aya proxy — "
                                + "koneksi langsung ti HP Aa, IP-na sami kanggo sadaya profil. "
                                + "Situs tiasa wae menta verifikasi upami ningal seueur akun "
                                + "tina hiji HP.")
                            .setPositiveButton("Ngarti", null).show();
                }
            });
    }

    private void sharePage() {
        String url = web() != null ? web().getUrl() : null;
        if (url == null || !url.startsWith("http")) {
            Toast.makeText(this, "Acan aya halaman anu dibuka", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT,
                web().getTitle() != null ? web().getTitle() : "Neng Browser");
        send.putExtra(Intent.EXTRA_TEXT,
                (web().getTitle() != null ? web().getTitle() + "\n" : "") + url);
        try { startActivity(Intent.createChooser(send, "Bagikeun halaman")); }
        catch (Exception e) {
            Toast.makeText(this, "Teu aya aplikasi kanggo bagikeun", Toast.LENGTH_SHORT).show();
        }
    }

    private void textZoomDialog() {
        final int[] sizes = {80, 90, 100, 110, 125, 150};
        String[] labels = new String[sizes.length];
        for (int i=0;i<sizes.length;i++)
            labels[i] = sizes[i] + "%" + (sizes[i]==textZoom ? "  ✓" : "");
        new AlertDialog.Builder(this).setTitle("Ukuran téks halaman")
            .setItems(labels, (d,which)->{
                textZoom = sizes[which];
                prefs.edit().putInt("textzoom", textZoom).apply();
                for (WebView w : tabs) w.getSettings().setTextZoom(textZoom);
                Toast.makeText(this, "Ukuran téks " + textZoom + "%", Toast.LENGTH_SHORT).show();
            }).show();
    }

    private void readerMode() {
        if (web() == null) return;
        String js = "(function(){"
            + "var old=document.getElementById('neng-reader'); if(old){old.remove();return 'off';}"
            + "var ps=[].slice.call(document.querySelectorAll('article p, main p, p'))"
            + ".map(function(e){return e.innerText.trim();})"
            + ".filter(function(t){return t.length>40;});"
            + "if(ps.length<2) return 'none';"
            + "var title=document.title||'Mode maca';"
            + "var d=document.createElement('div'); d.id='neng-reader';"
            + "d.style.cssText='position:fixed;inset:0;z-index:2147483647;overflow:auto;"
            + "background:linear-gradient(160deg,#F6F1FF,#EAF3FF 55%,#FFF0F7);color:#34275E;"
            + "font-family:Georgia,serif;padding:28px 22px 60px;line-height:1.75;font-size:18px';"
            + "var esc=function(t){var x=document.createElement('div');x.textContent=t;return x.innerHTML;};"
            + "d.innerHTML='<button onclick=\"document.getElementById(\'neng-reader\').remove()\" "
            + "style=\"float:right;border:0;border-radius:999px;padding:10px 16px;"
            + "background:#7C5CD6;color:#fff;font-size:15px\">✕ Tutup</button>'"
            + "+'<h1 style=\"font-size:26px;line-height:1.3\">'+esc(title)+'</h1>'"
            + "+ps.map(function(t){return '<p>'+esc(t)+'</p>';}).join('');"
            + "document.body.appendChild(d); d.scrollTop=0; return 'ok:'+ps.length;})()";
        web().evaluateJavascript(js, v -> {
            if (v != null && v.contains("none"))
                Toast.makeText(this, "Téks artikel teu kapendak di halaman ieu",
                        Toast.LENGTH_LONG).show();
            else if (v != null && v.contains("ok"))
                Toast.makeText(this, "Mode maca hurung — ketuk deui kanggo pareum",
                        Toast.LENGTH_SHORT).show();
        });
    }

    private void scanQr() {
        Intent it = new Intent("com.google.zxing.client.android.SCAN");
        it.putExtra("SCAN_MODE", "QR_CODE_MODE");
        try { startActivityForResult(it, REQ_QR); }
        catch (Exception e) {
            new AlertDialog.Builder(this).setTitle("Scan QR")
                .setMessage("Aplikasi pemindai QR teu kapendak di HP ieu. "
                    + "Pasang aplikasi pemindai QR (misal Binary Eye / ZXing) ti Play Store, "
                    + "teras cobi deui — hasilna langsung dibuka di Neng Browser. "
                    + "Neng Browser teu menta izin kamera sorangan.")
                .setPositiveButton("Ngarti", null).show();
        }
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
            .setTitle("Hapus data profil ieu?")
            .setMessage("Cookie, login, cache, localStorage, tab, bookmark, sareng riwayat "
                + "profil \"" + profileName + "\" bakal kahapus. Profil sanes teu "
                + "kapangaruhan. Aa kedah login deui di profil ieu.")
            .setPositiveButton("Hapus", (d, w) -> {
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(ok -> cm.flush());
                WebStorage.getInstance().deleteAllData();
                for (WebView t : tabs) { t.clearCache(true); t.clearHistory(); t.clearFormData(); }
                prefs.edit().remove("last_url").remove("tabs").remove("tab_current")
                        .remove("bookmarks").remove("history").apply();
                while (tabs.size() > 1) {
                    WebView t = tabs.remove(tabs.size() - 1);
                    container.removeView(t); t.destroy();
                }
                current = 0;
                loadHome(web()); refreshTabStrip(); saveTabs(); updateStar();
                Toast.makeText(this, "Data profil " + profileName + " tos dihapus",
                    Toast.LENGTH_LONG).show();
            })
            .setNegativeButton("Batal", null).show();
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_QR && result == RESULT_OK && data != null) {
            String contents = data.getStringExtra("SCAN_RESULT");
            if (contents != null && !contents.trim().isEmpty()) navigate(contents.trim());
            return;
        }
        if (req == REQ_FILE && fileCallback != null) {
            Uri[] uris = null;
            if (result == RESULT_OK && data != null && data.getData() != null)
                uris = new Uri[]{data.getData()};
            fileCallback.onReceiveValue(uris);
            fileCallback = null;
        }
    }

    @Override public void onBackPressed() {
        if (web() != null && web().canGoBack()) web().goBack();
        else super.onBackPressed();
    }

    @Override protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
        saveTabs();
        if (web() != null) web().onPause();
    }

    @Override protected void onDestroy() {
        if (incognito()) {
            try {
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(ok -> cm.flush());
                WebStorage.getInstance().deleteAllData();
                for (WebView t : tabs) { t.clearCache(true); t.clearHistory(); t.clearFormData(); }
                prefs.edit().remove("last_url").remove("tabs").remove("tab_current")
                        .remove("bookmarks").remove("history").remove("downloads").remove("speeddial").apply();
            } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        if (web() != null) web().onResume();
    }
}
