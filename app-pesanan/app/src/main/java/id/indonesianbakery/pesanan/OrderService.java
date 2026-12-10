package id.indonesianbakery.pesanan;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.net.Uri;
import android.os.*;
import org.json.*;

public class OrderService extends Service {
  static final String ACT_ACCEPT = "accept", ACT_POLL = "poll";
  static final int N_STATUS = 1, N_ALARM = 2;
  HandlerThread th; Handler h; PowerManager.WakeLock wl;
  MediaPlayer mp; Vibrator vib; int savedVol = -1;
  JSONObject firstNew; int newCount = 0;

  @Override public void onCreate() {
    super.onCreate();
    NotificationManager nm = getSystemService(NotificationManager.class);
    NotificationChannel s = new NotificationChannel("status", "Status koneksi", NotificationManager.IMPORTANCE_LOW);
    NotificationChannel a = new NotificationChannel("alarm", "Pesanan baru", NotificationManager.IMPORTANCE_HIGH);
    a.setSound(null, null); a.enableVibration(false); a.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC); a.setBypassDnd(true);
    nm.createNotificationChannel(s); nm.createNotificationChannel(a);
    Notification n = statusNotif("Menunggu pesanan…");
    if (Build.VERSION.SDK_INT >= 34) startForeground(N_STATUS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
    else startForeground(N_STATUS, n);
    wl = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ib:poll");
    wl.acquire();
    vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
    th = new HandlerThread("poll"); th.start(); h = new Handler(th.getLooper());
    h.post(loop);
  }

  final Runnable loop = new Runnable() { public void run() { poll(); h.postDelayed(this, 5000); } };

  @Override public int onStartCommand(Intent i, int f, int id) {
    if (i != null && ACT_ACCEPT.equals(i.getAction())) {
      final long oid = i.getLongExtra("id", -1);
      h.post(() -> { accept(oid); poll(); });
    } else if (i != null && ACT_POLL.equals(i.getAction())) {
      h.post(this::poll);
    }
    return START_STICKY;
  }

  void poll() {
    String key = Api.key(this);
    if (key == null) { stopSelf(); return; }
    try {
      String[] r = Api.rpc("store_orders_poll", new JSONObject().put("p_key", key).toString());
      if (!r[0].startsWith("2")) {
        if (r[1].contains("invalid key")) { Api.setKey(this, null); stopAlarm(); updateStatus("Link store tidak berlaku. Buka app & masukkan link baru."); stopSelf(); }
        else updateStatus("⚠️ Gagal cek pesanan, mencoba lagi…");
        return;
      }
      JSONArray arr = new JSONArray(r[1]);
      JSONObject first = null; int cnt = 0, active = 0;
      for (int k = arr.length() - 1; k >= 0; k--) { // terlama dulu
        JSONObject o = arr.getJSONObject(k);
        String st = o.optString("status");
        if ("baru".equals(st)) { cnt++; if (first == null) first = o; }
        if (!"selesai".equals(st) && !"batal".equals(st)) active++;
      }
      updateStatus(active == 0 ? "Menunggu pesanan…" : active + " pesanan aktif");
      if (cnt > 0) startAlarm(first, cnt); else stopAlarm();
    } catch (Exception e) {
      updateStatus("⚠️ Tidak ada internet, mencoba lagi…");
    }
  }

  void accept(long id) {
    try { Api.rpc("store_order_set_status", new JSONObject().put("p_key", Api.key(this)).put("p_id", id).put("p_status", "diterima").toString()); }
    catch (Exception ignored) {}
  }

  static String itemsText(JSONObject o) {
    StringBuilder b = new StringBuilder();
    JSONArray it = o.optJSONArray("items");
    if (it != null) for (int k = 0; k < it.length(); k++) {
      JSONObject x = it.optJSONObject(k); if (x == null) continue;
      if (b.length() > 0) b.append("\n");
      b.append(x.optInt("qty")).append("× ").append(x.optString("name"));
    }
    String note = o.optString("note", "");
    if (!note.isEmpty() && !"null".equals(note)) b.append(b.length() > 0 ? "\n📝 " : "📝 ").append(note);
    return b.toString();
  }

  void startAlarm(JSONObject o, int cnt) {
    firstNew = o; newCount = cnt;
    String who = "#" + o.optLong("id") + " " + o.optString("customer_name") + (cnt > 1 ? " (+" + (cnt - 1) + " lagi)" : "");
    String items = itemsText(o);
    Intent full = new Intent(this, AlarmActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      .putExtra("id", o.optLong("id")).putExtra("who", who).putExtra("items", items);
    PendingIntent fp = PendingIntent.getActivity(this, 1, full, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    PendingIntent ap = PendingIntent.getService(this, 2, new Intent(this, OrderService.class).setAction(ACT_ACCEPT).putExtra("id", o.optLong("id")),
      PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification n = new Notification.Builder(this, "alarm")
      .setSmallIcon(android.R.drawable.ic_popup_reminder)
      .setContentTitle("🔔 PESANAN BARU: " + who).setContentText(items)
      .setStyle(new Notification.BigTextStyle().bigText(items))
      .setCategory(Notification.CATEGORY_ALARM).setOngoing(true)
      .setFullScreenIntent(fp, true).setContentIntent(fp)
      .addAction(new Notification.Action.Builder(null, "TERIMA", ap).build())
      .build();
    getSystemService(NotificationManager.class).notify(N_ALARM, n);
    if (mp == null) {
      AudioManager am = getSystemService(AudioManager.class);
      savedVol = am.getStreamVolume(AudioManager.STREAM_ALARM);
      am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
      try {
        Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        mp = new MediaPlayer();
        mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        mp.setDataSource(this, u); mp.setLooping(true); mp.prepare(); mp.start();
      } catch (Exception e) { mp = null; }
      if (vib != null) vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 800, 400}, 0),
        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
      try { startActivity(full); } catch (Exception ignored) {}
    }
  }

  void stopAlarm() {
    firstNew = null; newCount = 0;
    getSystemService(NotificationManager.class).cancel(N_ALARM);
    if (mp != null) { try { mp.stop(); mp.release(); } catch (Exception ignored) {} mp = null;
      if (savedVol >= 0) getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_ALARM, savedVol, 0); }
    if (vib != null) vib.cancel();
    sendBroadcast(new Intent("id.indonesianbakery.pesanan.ALARM_OFF").setPackage(getPackageName()));
  }

  Notification statusNotif(String t) {
    PendingIntent p = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
    return new Notification.Builder(this, "status").setSmallIcon(android.R.drawable.ic_popup_reminder)
      .setContentTitle("IB Pesanan aktif").setContentText(t).setOngoing(true).setContentIntent(p).build();
  }
  void updateStatus(String t) { getSystemService(NotificationManager.class).notify(N_STATUS, statusNotif(t)); }

  @Override public void onDestroy() {
    stopAlarm(); h.removeCallbacksAndMessages(null); th.quitSafely();
    if (wl.isHeld()) wl.release();
    super.onDestroy();
  }
  @Override public IBinder onBind(Intent i) { return null; }

  static void start(Context c) {
    if (Api.key(c) == null) return;
    Intent i = new Intent(c, OrderService.class);
    if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
  }
}
