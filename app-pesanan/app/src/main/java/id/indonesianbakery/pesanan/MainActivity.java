package id.indonesianbakery.pesanan;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;

public class MainActivity extends Activity {
  WebView web;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0)
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    askBattery();
    show();
    checkUpdate();
  }

  @Override protected void onResume() { super.onResume(); if (Api.key(this) == null && web != null) show(); }

  void show() {
    if (Api.key(this) == null) { setup(); return; }
    OrderService.start(this);
    if (web == null) {
      web = new WebView(this);
      WebSettings s = web.getSettings();
      s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setMediaPlaybackRequiresUserGesture(false);
      web.addJavascriptInterface(new Bridge(), "IBApp");
      web.setWebViewClient(new WebViewClient() {
        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
          String u = r.getUrl().toString();
          if (u.startsWith(Api.PAGE)) return false;
          try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception ignored) {}
          return true;
        }
      });
    }
    setContentView(web);
    web.loadUrl(Api.PAGE + "#toko=" + Api.key(this));
  }

  void setup() {
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(48, 120, 48, 48);
    l.setBackgroundColor(Color.parseColor("#7B2D3A"));
    TextView t = new TextView(this); t.setText("IB Pesanan\n\nTempel link HP store dari admin:"); t.setTextColor(Color.WHITE); t.setTextSize(20); l.addView(t);
    EditText e = new EditText(this); e.setHint("https://…#toko=…"); e.setBackgroundColor(Color.WHITE); e.setPadding(24, 24, 24, 24); e.setTextSize(16);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = 30; e.setLayoutParams(lp); l.addView(e);
    Button ok = new Button(this); ok.setText("Simpan & mulai"); ok.setTextSize(18);
    LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2); lp2.topMargin = 30; ok.setLayoutParams(lp2); l.addView(ok);
    ok.setOnClickListener(v -> {
      String k = Api.parseKey(e.getText().toString());
      if (k == null) { Toast.makeText(this, "Link tidak valid", Toast.LENGTH_LONG).show(); return; }
      Api.setKey(this, k); web = null; show();
    });
    setContentView(l);
  }

  @SuppressLint("BatteryLife")
  void askBattery() {
    PowerManager pm = getSystemService(PowerManager.class);
    if (!pm.isIgnoringBatteryOptimizations(getPackageName())) {
      try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) {}
    }
  }

  void checkUpdate() {
    new Thread(() -> {
      try {
        JSONArray rel = new JSONArray(Api.get("https://api.github.com/repos/indonesianbakery/internal/releases?per_page=10"));
        android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
        long mine = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        for (int i = 0; i < rel.length(); i++) {
          JSONObject r = rel.getJSONObject(i); String tag = r.optString("tag_name");
          if (!tag.startsWith("pesanan-v")) continue;
          long v = Long.parseLong(tag.substring(9));
          JSONArray as = r.optJSONArray("assets");
          if (v > mine && as != null && as.length() > 0) {
            String url = as.getJSONObject(0).optString("browser_download_url");
            runOnUiThread(() -> new AlertDialog.Builder(this).setTitle("Update tersedia")
              .setMessage("Ada versi baru IB Pesanan. Download & install sekarang?")
              .setPositiveButton("Update", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))))
              .setNegativeButton("Nanti", null).show());
          }
          break;
        }
      } catch (Exception ignored) {}
    }).start();
  }

  @Override public void onBackPressed() { moveTaskToBack(true); }

  class Bridge {
    @JavascriptInterface public void refresh() {
      startService(new Intent(MainActivity.this, OrderService.class).setAction(OrderService.ACT_POLL));
    }
  }
}
