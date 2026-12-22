package de.gudera.officebeacon;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&Store.get(c).p.getBoolean("enabled",false)){try{c.startForegroundService(new Intent(c,BeaconService.class));}catch(Exception ignored){}}}
}
