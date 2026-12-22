package de.gudera.officebeacon
import android.Manifest
import android.app.*
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.*
import android.content.pm.PackageManager
import android.media.*
import android.os.*
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.Executors

class BeaconService: Service() {
    private lateinit var store: Store
    private val handler=Handler(Looper.getMainLooper())
    private val network=Executors.newSingleThreadExecutor()
    private var scanner: BluetoothLeScanner?=null
    private var scanning=false
    private var lastCommit=0L;private var lastSync=0L;private var lastMail=0L;private var lastAttempt=0L
    private var busy=false;private var wasPresent=false
    private val callback=object: ScanCallback(){
        override fun onScanResult(type:Int,result:ScanResult){handler.post { process(result) }}
        override fun onBatchScanResults(results:MutableList<ScanResult>){handler.post { results.forEach(::process) }}
        override fun onScanFailed(code:Int){handler.post { scanning=false;status="Scanfehler $code" }}
    }
    private fun process(result: ScanResult){
        if(!running||!matches(result.scanRecord?.getManufacturerSpecificData(0x004c))||result.rssi<store.rssiLimit())return
        val now=System.currentTimeMillis()
        lastContact=now;rssi=result.rssi;status="Beacon erkannt";wasPresent=true
        if(now-lastCommit in 0..4999 && Store.day(now)==Store.day(lastCommit))return
        try{
            if(store.read(Store.day(now))==null)lastSync=0
            if(store.observe(now)){
                alarm(this,"Arbeitszeit erreicht","Netto "+Store.duration(store.read(Store.day(now))!!.net())+" · Zeit für Feierabend.")
                lastMail=0;lastSync=0
            }
            lastCommit=now
        }catch(e:Exception){status="Speicherfehler – Erfassung prüfen";lastContact=0}
    }
    override fun onCreate(){super.onCreate();channels(this)}
    override fun onStartCommand(intent:Intent?,flags:Int,id:Int):Int{
        if(checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)!=PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){stopSelf();return START_NOT_STICKY}
        try{startForeground(1,monitor());store=Store.get(this)}catch(e:Exception){status="Dienst oder Datenmigration fehlgeschlagen";stopSelf();return START_NOT_STICKY}
        if(!running){running=true;status="Suche nach OfficeBeacon";handler.post(tick)}
        return START_STICKY
    }
    private fun startScan(){
        lastAttempt=System.currentTimeMillis()
        try{
            val a=getSystemService(BluetoothManager::class.java).adapter
            if(a==null||!a.isEnabled){status="Bluetooth ausgeschaltet";scanning=false;return}
            scanner?.let { runCatching { it.stopScan(callback) } }
            scanner=a.bluetoothLeScanner
            val filter=ScanFilter.Builder().setManufacturerData(0x004c,MATCH,ByteArray(MATCH.size){-1}).build()
            val settings=ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES).setReportDelay(0).build()
            requireNotNull(scanner).startScan(listOf(filter),settings,callback);scanning=true;status="Suche nach OfficeBeacon"
        }catch(e:Exception){scanning=false;status="Scan nicht möglich – Berechtigungen prüfen"}
    }
    private val tick=object: Runnable{
        override fun run(){
            if(!running)return
            val now=System.currentTimeMillis()
            runCatching {
                if(getSystemService(BluetoothManager::class.java).adapter?.isEnabled!=true){scanning=false;status="Bluetooth ausgeschaltet"}
                if(!scanning&&now-lastAttempt>=30000)startScan()
                if(scanning&&now-lastContact>=120000&&status!="Speicherfehler – Erfassung prüfen")status="OfficeBeacon nicht in Reichweite"
                getSystemService(NotificationManager::class.java).notify(1,monitor())
            }
            if(wasPresent&&now-lastContact>=120000){wasPresent=false;lastSync=0}
            if(!busy&&(now-lastMail>=60000||now-lastSync>=900000)){
                val mail=now-lastMail>=60000;val sync=now-lastSync>=900000
                if(mail)lastMail=now;if(sync)lastSync=now;busy=true
                network.execute {
                    val c=Cloud(this@BeaconService)
                    try{
                        if(mail)try{c.pendingMail()}catch(e:Exception){store.p.edit().putString("mailStatus","Versand ausstehend: "+Cloud.error(e)).apply()}
                        if(sync)try{c.sync()}catch(e:Exception){store.p.edit().putString("dropboxStatus","Sync ausstehend: "+Cloud.error(e)).apply()}
                    }finally{handler.post{busy=false}}
                }
            }
            handler.postDelayed(this,15000)
        }
    }
    private fun monitor()=Notification.Builder(this,"monitor").setSmallIcon(icon(this)).setContentTitle("OfficeBeacon").setContentText(if(present())"Im Büro · $rssi dBm" else status).setContentIntent(launch(this)).setOngoing(true).setOnlyAlertOnce(true).build()
    override fun onDestroy(){running=false;lastContact=0;status="Erfassung gestoppt";handler.removeCallbacksAndMessages(null);runCatching{scanner?.stopScan(callback)};network.shutdown();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()}
    override fun onBind(intent:Intent?):IBinder?=null
    companion object {
        @Volatile var running=false;@Volatile var lastContact=0L;@Volatile var rssi=-127;@Volatile var status="Nicht gestartet"
        private val MATCH=UUID.fromString(Store.UUID).let { ByteBuffer.allocate(22).put(2).put(0x15).putLong(it.mostSignificantBits).putLong(it.leastSignificantBits).putShort(1).putShort(1).array() }
        fun matches(data:ByteArray?)=data!=null&&data.size>=23&&MATCH.indices.all { data[it]==MATCH[it] }
        fun present()=running&&System.currentTimeMillis()-lastContact in 0..119999
        private fun icon(c:Context)=c.resources.getIdentifier("ic_stat","drawable",c.packageName)
        private fun launch(c:Context)=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun channels(c:Context){
            val n=c.getSystemService(NotificationManager::class.java)
            n.createNotificationChannel(NotificationChannel("monitor","Beacon-Erfassung",NotificationManager.IMPORTANCE_LOW))
            n.createNotificationChannel(NotificationChannel("alarm","Arbeitszeit-Alarm",NotificationManager.IMPORTANCE_HIGH).apply{enableVibration(true);setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())})
        }
        fun alarm(c:Context,title:String,message:String){
            channels(c)
            runCatching{c.getSystemService(NotificationManager::class.java).notify(2,Notification.Builder(c,"alarm").setSmallIcon(icon(c)).setContentTitle(title).setContentText(message).setStyle(Notification.BigTextStyle().bigText(message)).setCategory(Notification.CATEGORY_ALARM).setContentIntent(launch(c)).setAutoCancel(true).build())}
            runCatching{val t=ToneGenerator(AudioManager.STREAM_ALARM,90);t.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD,1800);Handler(Looper.getMainLooper()).postDelayed({t.release()},2500)}
        }
    }
}
class BootReceiver: BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){if(i.action==Intent.ACTION_BOOT_COMPLETED&&c.getSharedPreferences("office",0).getBoolean("enabled",false))runCatching{c.startForegroundService(Intent(c,BeaconService::class.java))}}
}
