package com.andrei.librarytv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.net.URI;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private TextView currentSite;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("library", MODE_PRIVATE);
        showHome();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable panel(int color, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(14));
        d.setStroke(dp(2), stroke);
        return d;
    }

    private Button makeButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(17);
        b.setAllCaps(false);
        b.setFocusable(true);
        b.setBackground(panel(Color.rgb(38, 51, 76), Color.rgb(75, 96, 132)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        lp.bottomMargin = dp(14);
        b.setLayoutParams(lp);
        b.setOnFocusChangeListener((v, focused) ->
                v.setBackground(panel(
                        focused ? Color.rgb(55, 91, 150) : Color.rgb(38, 51, 76),
                        focused ? Color.WHITE : Color.rgb(75, 96, 132))));
        return b;
    }

    private void showHome() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(72), dp(36), dp(72), dp(36));
        root.setBackgroundColor(Color.rgb(11, 15, 25));

        TextView title = new TextView(this);
        title.setText("Library TV");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        title.setTypeface(null, 1);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Scegli come utilizzare la tua libreria");
        subtitle.setTextColor(Color.rgb(185, 197, 218));
        subtitle.setTextSize(17);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(8);
        subLp.bottomMargin = dp(28);
        root.addView(subtitle, subLp);

        Button openSite = makeButton("Apri sito web");
        openSite.setOnClickListener(v -> {
            String url = prefs.getString("website_url", "");
            if (url == null || url.trim().isEmpty()) {
                showWebsiteConfig(true);
            } else {
                startActivity(new Intent(this, WebViewActivity.class));
            }
        });
        root.addView(openSite);

        Button openCatalog = makeButton("Apri libreria video");
        openCatalog.setOnClickListener(v ->
                startActivity(new Intent(this, CatalogActivity.class)));
        root.addView(openCatalog);

        Button configure = makeButton("Configura indirizzo del sito");
        configure.setOnClickListener(v -> showWebsiteConfig(false));
        root.addView(configure);

        currentSite = new TextView(this);
        currentSite.setTextColor(Color.rgb(155, 169, 193));
        currentSite.setTextSize(13);
        LinearLayout.LayoutParams siteLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        siteLp.topMargin = dp(10);
        root.addView(currentSite, siteLp);
        updateSiteLabel();

        setContentView(root);
        openSite.requestFocus();
    }

    private void updateSiteLabel() {
        if (currentSite == null) return;
        String url = prefs.getString("website_url", "");
        currentSite.setText(url == null || url.isEmpty()
                ? "Sito non configurato"
                : "Sito configurato: " + url);
    }

    private void showWebsiteConfig(boolean openAfterSave) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(prefs.getString("website_url", ""));
        input.setHint("https://esempio.it");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.LTGRAY);

        new AlertDialog.Builder(this)
                .setTitle("Configura sito web")
                .setMessage("Inserisci l'indirizzo HTTPS di un sito che sei autorizzato a utilizzare.")
                .setView(input)
                .setPositiveButton("Salva", (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (!isValidHttpsUrl(value)) {
                        Toast.makeText(this, "Inserisci un URL HTTPS valido.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    prefs.edit().putString("website_url", value).apply();
                    updateSiteLabel();
                    if (openAfterSave) {
                        startActivity(new Intent(this, WebViewActivity.class));
                    }
                })
                .setNegativeButton("Annulla", null)
                .show();
    }

    private boolean isValidHttpsUrl(String value) {
        try {
            URI uri = new URI(value);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && !uri.getHost().isEmpty();
        } catch (Exception e) {
            return false;
        }
    }
}
