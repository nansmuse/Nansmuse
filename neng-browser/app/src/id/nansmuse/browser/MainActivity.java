package id.nansmuse.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Layar pilih profil. Tiap profil = proses + data WebView terpisah. */
public class MainActivity extends Activity {
    static final int MAX_PROFILES = 8;
    static final int[] COLORS = {
        0xFF7C5CD6, 0xFF3E7CB1, 0xFFD65C8A, 0xFF2E9E7B,
        0xFFE08A2E, 0xFF5C6BD6, 0xFFB14E9E, 0xFF4E7A3A
    };
    static final String[] COLOR_NAMES = {
        "Lavender", "Biru", "Pink", "Hejo", "Oranye", "Indigo", "Ungu", "Hejo daun"
    };
    static final String[] ICONS = {
        "👤", "💜", "🌸", "🐱", "⭐", "🔥", "🎮", "💼", "📱", "🌙", "☀️", "🦋"
    };
    int colorOf(int slot) {
        return COLORS[prefs.getInt("color_" + slot, slot - 1) % COLORS.length];
    }
    String iconOf(int slot) { return prefs.getString("icon_" + slot, ""); }
    private SharedPreferences prefs;
    private LinearLayout list;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("profiles", MODE_PRIVATE);
        if (!prefs.contains("init")) {
            SharedPreferences.Editor e = prefs.edit().putBoolean("init", true);
            for (int i = 1; i <= 3; i++) {
                e.putBoolean("used_" + i, true).putString("name_" + i, "Akun " + i);
            }
            e.apply();
        }
        buildUi();
    }

    @Override protected void onResume() { super.onResume(); if (list != null) refresh(); }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        root.setBackgroundColor(0xFFF4F1FF);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Neng Browser");
        title.setTextSize(28); title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF34275E);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Browser multi-akun — tiap profil misah cookie & loginna, "
            + "tanpa proxy, langsung ka internet. Ketuk profil kanggo muka, "
            + "tahan lami kanggo gentos nami / ikon / warna / hapus.");
        sub.setTextSize(14); sub.setTextColor(0xFF5B5480);
        sub.setPadding(0, dp(6), 0, dp(18));
        root.addView(sub);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        Button add = new Button(this);
        add.setText("+ Tambah profil");
        add.setTextColor(Color.WHITE); add.setTextSize(16);
        add.setBackground(round(0xFF7C5CD6, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54));
        lp.topMargin = dp(8);
        add.setLayoutParams(lp);
        add.setOnClickListener(v -> addProfile());
        root.addView(add);

        TextView note = new TextView(this);
        note.setText("Catetan: profil misah di HP ieu, tapi IP/internetna sami. "
            + "Situs tiasa wae menta verifikasi. Login Google tiasa ditolak ku Google "
            + "di browser WebView — kanggo eta nganggo Chrome. Ulah nganggo proxy gratis: "
            + "sandi tiasa dicuri ku nu bogana.");
        note.setTextSize(12.5f); note.setTextColor(0xFF7A7396);
        note.setPadding(0, dp(16), 0, 0);
        root.addView(note);

        setContentView(scroll);
        refresh();
    }

    private void refresh() {
        list.removeAllViews();
        for (int i = 1; i <= MAX_PROFILES; i++) {
            if (!prefs.getBoolean("used_" + i, false)) continue;
            final int slot = i;
            String name = prefs.getString("name_" + i, "Akun " + i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(round(Color.WHITE, 16));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(10);
            card.setLayoutParams(lp);

            TextView avatar = new TextView(this);
            String icon = iconOf(slot);
            avatar.setText(icon.isEmpty()
                    ? (name.trim().isEmpty() ? "?" : name.trim().substring(0, 1).toUpperCase())
                    : icon);
            avatar.setTextColor(Color.WHITE); avatar.setTextSize(20);
            avatar.setTypeface(Typeface.DEFAULT_BOLD); avatar.setGravity(Gravity.CENTER);
            avatar.setBackground(round(colorOf(slot), 24));
            avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            card.addView(avatar);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(14), 0, 0, 0);
            TextView t = new TextView(this);
            t.setText(name); t.setTextSize(17); t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setTextColor(0xFF34275E);
            TextView s = new TextView(this);
            s.setText("Profil " + slot + " • cookie & login misah");
            s.setTextSize(12.5f); s.setTextColor(0xFF7A7396);
            texts.addView(t); texts.addView(s);
            card.addView(texts);

            card.setOnClickListener(v -> openProfile(slot, name));
            card.setOnLongClickListener(v -> { profileMenu(slot, name); return true; });
            list.addView(card);
        }
    }

    private Class<?> activityClass(int slot) {
        switch (slot) {
            case 1: return Profile1Activity.class;
            case 2: return Profile2Activity.class;
            case 3: return Profile3Activity.class;
            case 4: return Profile4Activity.class;
            case 5: return Profile5Activity.class;
            case 6: return Profile6Activity.class;
            case 7: return Profile7Activity.class;
            default: return Profile8Activity.class;
        }
    }

    private void openProfile(int slot, String name) {
        Intent it = new Intent(this, activityClass(slot));
        it.putExtra("slot", slot);
        it.putExtra("name", name);
        it.putExtra("icon", iconOf(slot));
        it.putExtra("color", colorOf(slot));
        startActivity(it);
    }

    private void addProfile() {
        for (int i = 1; i <= MAX_PROFILES; i++) {
            if (!prefs.getBoolean("used_" + i, false)) {
                final int slot = i;
                EditText input = new EditText(this);
                input.setHint("Nami profil, misal: FB Aa");
                input.setText("Akun " + slot);
                input.setSelection(input.getText().length());
                new AlertDialog.Builder(this)
                    .setTitle("Profil anyar")
                    .setMessage("Profil ieu misah cookie/loginna ti profil sanes. "
                        + "Upami slot ieu kantos dianggo sateuacanna, data lami tiasa masih aya — "
                        + "hapus heula tina menu di jero profilna upami hoyong bersih.")
                    .setView(input)
                    .setPositiveButton("Jieun", (d, w) -> {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) name = "Akun " + slot;
                        prefs.edit().putBoolean("used_" + slot, true)
                            .putString("name_" + slot, name).apply();
                        refresh();
                    })
                    .setNegativeButton("Batal", null)
                    .show();
                return;
            }
        }
        Toast.makeText(this, "Maksimal " + MAX_PROFILES + " profil", Toast.LENGTH_LONG).show();
    }

    private void profileMenu(int slot, String name) {
        new AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(new CharSequence[]{"Muka profil", "Gentos nami",
                    "Gentos ikon", "Gentos warna", "Hapus tina daptar"},
                (d, which) -> {
                    if (which == 0) openProfile(slot, name);
                    else if (which == 1) rename(slot, name);
                    else if (which == 2) pickIcon(slot);
                    else if (which == 3) pickColor(slot);
                    else delete(slot, name);
                })
            .show();
    }

    private void pickIcon(int slot) {
        new AlertDialog.Builder(this).setTitle("Pilih ikon profil")
            .setItems(ICONS, (d, which) -> {
                prefs.edit().putString("icon_" + slot, ICONS[which]).apply();
                refresh();
            }).show();
    }

    private void pickColor(int slot) {
        new AlertDialog.Builder(this).setTitle("Pilih warna profil")
            .setItems(COLOR_NAMES, (d, which) -> {
                prefs.edit().putInt("color_" + slot, which).apply();
                refresh();
            }).show();
    }

    private void rename(int slot, String name) {
        EditText input = new EditText(this);
        input.setText(name); input.setSelection(name.length());
        new AlertDialog.Builder(this).setTitle("Gentos nami profil").setView(input)
            .setPositiveButton("Simpen", (d, w) -> {
                String n = input.getText().toString().trim();
                if (!n.isEmpty()) {
                    prefs.edit().putString("name_" + slot, n).apply();
                    refresh();
                }
            })
            .setNegativeButton("Batal", null).show();
    }

    private void delete(int slot, String name) {
        new AlertDialog.Builder(this)
            .setTitle("Hapus profil?")
            .setMessage("Profil \"" + name + "\" dihapus tina daptar. Cookie/loginna "
                + "acan otomatis kahapus — kanggo mupus bersih, muka heula profilna teras "
                + "menu ⋮ → Hapus cookie & data profil ieu, sateuacan dihapus tina daptar.")
            .setPositiveButton("Hapus tina daptar", (d, w) -> {
                prefs.edit().putBoolean("used_" + slot, false).apply();
                refresh();
            })
            .setNegativeButton("Batal", null).show();
    }
}
