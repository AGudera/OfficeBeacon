package de.gudera.officebeacon;
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.ByteBuffer;

public class BeaconService extends Service {
    static final String STATUS_CH="monitor", ALARM_CH="alarm";
    static volatile boolean running=false;
    static volatile long lastContact=0;
    static volatile int rssi=-127;
    static volatile String status="Nicht gestartet";
    static final byte[] MATCH=matchBytes();
    private Store store;private BluetoothLeScanner scanner;private boolean scanning;
    private Handler handler;private ExecutorService network;
    private long lastCommit=0,lastSync=0,lastMail=0,lastAttempt=0;private boolean busy=false,wasPresent=false;
    private static byte[] matchBytes(){
        UUID u=UUID.fromString(Store.UUID);
        return ByteBuffer.allocate(22).put((byte)2).put((byte)0x15).putLong(u.getMostSignificantBits()).putLong(u.getLeastSignificantBits()).putShort((short)1).putShort((short)1).array();
    }
    static boolean matches(byte[] data){
        if(data==null||data.length<23)return false;
        for(int i=0;i<MATCH.length;i++)if(data[i]!=MATCH[i])return false;
        return true;
    }
    static void channels(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        NotificationChannel m=new NotificationChannel(STATUS_CH,"Beacon-Erfassung",NotificationManager.IMPORTANCE_LOW);
        m.setDescription("Status der Bluetooth-Anwesenheitserfassung");n.createNotificationChannel(m);
        NotificationChannel a=new NotificationChannel(ALARM_CH,"Arbeitszeit-Alarm",NotificationManager.IMPORTANCE_HIGH);
        a.enableVibration(true);a.setDescription("Warnung bei erreichter Nettoarbeitszeit");
        a.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());n.createNotificationChannel(a);
    }
    static PendingIntent launch(Context c){return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    Notification monitor(){
        boolean present=System.currentTimeMillis()-lastContact<120000;
        return new Notification.Builder(this,STATUS_CH).setSmallIcon(R.drawable.ic_stat).setContentTitle("OfficeBeacon")
            .setContentText(present?"Im Büro · "+rssi+" dBm":status).setContentIntent(launch(this)).setOngoing(true).setOnlyAlertOnce(true).build();
    }
    static void alarm(Context c,String title,String message){
        channels(c);
        Notification n=new Notification.Builder(c,ALARM_CH).setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setCategory(Notification.CATEGORY_ALARM).setContentIntent(launch(c)).setAutoCancel(true).build();
        try{c.getSystemService(NotificationManager.class).notify(2,n);}catch(Exception ignored){}
        try{ToneGenerator t=new ToneGenerator(AudioManager.STREAM_ALARM,90);t.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,1800);new Handler(Looper.getMainLooper()).postDelayed(t::release,2500);}catch(Exception ignored){}
    }
    private final ScanCallback callback=new ScanCallback(){
        @Override public void onScanResult(int type,ScanResult result){process(result);}
        @Override public void onBatchScanResults(List<ScanResult> results){for(ScanResult r:results)process(r);}
        @Override public void onScanFailed(int code){scanning=false;status="Scanfehler "+code+" – neuer Versuch";}
    };
    void process(ScanResult r){
        if(!running||r.getScanRecord()==null||!matches(r.getScanRecord().getManufacturerSpecificData(0x004c)))return;
        if(r.getRssi()<store.rssiLimit())return;
        long now=System.currentTimeMillis();
        lastContact=now;rssi=r.getRssi();status="Beacon erkannt";wasPresent=true;
        if(now-lastCommit<5000&&now>=lastCommit&&Store.day(lastCommit).equals(Store.day(now)))return;
        boolean newDay=store.read(Store.day(now))==null;
        lastCommit=now;
        if(newDay)lastSync=0;
        if(store.observe(now)){
            Store.Day d=store.read(Store.day(now));
            alarm(this,"Arbeitszeit erreicht","Netto "+Store.duration(d.net())+" · Zeit für Feierabend.");
            lastMail=0;lastSync=0;
        }
    }
    @Override public void onCreate(){
        super.onCreate();store=Store.get(this);handler=new Handler(Looper.getMainLooper());network=Executors.newSingleThreadExecutor();
        channels(this);
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)!=PackageManager.PERMISSION_GRANTED||
           checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            store.p.edit().putBoolean("enabled",false).apply();stopSelf();return START_NOT_STICKY;
        }
        try{startForeground(1,monitor());}catch(Exception e){status="Dienst konnte nicht starten";store.p.edit().putBoolean("enabled",false).apply();stopSelf();return START_NOT_STICKY;}
        if(!running){running=true;status="Suche nach OfficeBeacon";handler.post(tick);}
        return START_STICKY;
    }
    private void startScan(){
        lastAttempt=System.currentTimeMillis();
        try{
            BluetoothAdapter adapter=getSystemService(BluetoothManager.class).getAdapter();
            if(adapter==null||!adapter.isEnabled()){status="Bluetooth ausgeschaltet";scanning=false;return;}
            if(scanner!=null)try{scanner.stopScan(callback);}catch(Exception ignored){}
            scanner=adapter.getBluetoothLeScanner();if(scanner==null){status="Bluetooth-Scanner nicht verfügbar";scanning=false;return;}
            byte[] mask=new byte[MATCH.length];Arrays.fill(mask,(byte)0xff);
            ScanFilter filter=new ScanFilter.Builder().setManufacturerData(0x004c,MATCH,mask).build();
            ScanSettings cfg=new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES).setReportDelay(0).build();
            scanner.startScan(Collections.singletonList(filter),cfg,callback);scanning=true;status="Suche nach OfficeBeacon";
        }catch(Exception e){scanning=false;status="Scan nicht möglich – Berechtigungen prüfen";}
    }
    private final Runnable tick=new Runnable(){@Override public void run(){
        if(!running)return;long now=System.currentTimeMillis();
        try{
            BluetoothAdapter a=getSystemService(BluetoothManager.class).getAdapter();
            if(a==null||!a.isEnabled()){scanning=false;status="Bluetooth ausgeschaltet";}
            if(!scanning&&now-lastAttempt>=30000)startScan();
            if(scanning&&now-lastContact>=120000)status="OfficeBeacon nicht in Reichweite";
            getSystemService(NotificationManager.class).notify(1,monitor());
        }catch(Exception ignored){}
        if(wasPresent&&now-lastContact>=120000){wasPresent=false;lastSync=0;}
        if(!busy&&(now-lastMail>=60000||now-lastSync>=15*60000)){
            boolean mail=now-lastMail>=60000,sync=now-lastSync>=15*60000;
            if(mail)lastMail=now;if(sync)lastSync=now;busy=true;
            network.execute(()->{
                Cloud c=new Cloud(BeaconService.this);
                if(mail)try{c.pendingMail();}catch(Exception e){store.p.edit().putString("mailStatus","Versand ausstehend: "+shortError(e)).apply();}
                if(sync)try{c.sync();}catch(Exception e){store.p.edit().putString("dropboxStatus","Sync ausstehend: "+shortError(e)).apply();}
                handler.post(()->busy=false);
            });
        }
        handler.postDelayed(this,15000);
    }};
    static String shortError(Exception e){String m=e.getMessage();if(m!=null&&(m.startsWith("HTTP ")||m.startsWith("SMTP ")))return m;return "Verbindung oder Einstellungen prüfen";}
    @Override public void onDestroy(){
        running=false;status="Erfassung gestoppt";lastContact=0;
        if(handler!=null)handler.removeCallbacksAndMessages(null);
        if(scanner!=null)try{scanner.stopScan(callback);}catch(Exception ignored){}
        if(network!=null)network.shutdownNow();
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
