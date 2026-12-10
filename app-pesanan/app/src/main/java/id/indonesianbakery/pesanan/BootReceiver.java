package id.indonesianbakery.pesanan;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) { OrderService.start(c); }
}
