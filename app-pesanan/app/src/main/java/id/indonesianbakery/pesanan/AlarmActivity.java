package id.indonesianbakery.pesanan;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;

public class AlarmActivity extends Activity {
  TextView who, items; long id;
  final BroadcastReceiver off = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { finish(); } };

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER);
    l.setBackgroundColor(Color.parseColor("#C62828")); l.setPadding(48, 48, 48, 48);
    TextView t = tv("🔔 PESANAN BARU", 40, true); l.addView(t);
    who = tv("", 26, true); l.addView(who);
    items = tv("", 20, false); l.addView(items);
    Button ok = new Button(this); ok.setText("TERIMA"); ok.setTextSize(30); ok.setTextColor(Color.parseColor("#C62828")); ok.setBackgroundColor(Color.WHITE);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 220); lp.topMargin = 60; ok.setLayoutParams(lp);
    ok.setOnClickListener(v -> { startService(new Intent(this, OrderService.class).setAction(OrderService.ACT_ACCEPT).putExtra("id", id)); finish(); });
    l.addView(ok);
    Button open = new Button(this); open.setText("Lihat semua pesanan"); open.setTextSize(18);
    LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2); lp2.topMargin = 30; open.setLayoutParams(lp2);
    open.setOnClickListener(v -> { startActivity(new Intent(this, MainActivity.class)); finish(); });
    l.addView(open);
    setContentView(l);
    fill(getIntent());
    if (Build.VERSION.SDK_INT >= 33) registerReceiver(off, new IntentFilter("id.indonesianbakery.pesanan.ALARM_OFF"), Context.RECEIVER_NOT_EXPORTED);
    else registerReceiver(off, new IntentFilter("id.indonesianbakery.pesanan.ALARM_OFF"));
  }
  TextView tv(String s, int size, boolean bold) {
    TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE); t.setGravity(Gravity.CENTER);
    if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD); t.setPadding(0, 12, 0, 12); return t;
  }
  void fill(Intent i) { id = i.getLongExtra("id", -1); who.setText(i.getStringExtra("who")); items.setText(i.getStringExtra("items")); }
  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); fill(i); }
  @Override protected void onDestroy() { try { unregisterReceiver(off); } catch (Exception ignored) {} super.onDestroy(); }
}
