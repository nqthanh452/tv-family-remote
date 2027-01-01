package vn.familytv.remote;
import android.content.*;
public class BootReceiver extends BroadcastReceiver { @Override public void onReceive(Context c,Intent i){if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&PairActivity.configured(c)&&PairActivity.enabled(c))c.startForegroundService(new Intent(c,ReceiverService.class));} }
