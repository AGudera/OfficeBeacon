package de.gudera.officebeacon
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.text.InputType
import android.view.*
import android.widget.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

class MainActivity: Activity() {
    private lateinit var s: Store
    private lateinit var secrets: Secrets
    private lateinit var content: LinearLayout
    private val handler=Handler(Looper.getMainLooper())
    private val io=Executors.newSingleThreadExecutor()
    private var page="home"
    private val bg=0xff111a20.toInt();private val panel=0xff1c2931.toInt();private val border=0xff34434b.toInt()
    private val fg=0xffedf5f2.toInt();private val muted=0xffacbcbf.toInt();private val green=0xff72dbaa.toInt();private val amber=0xffffc475.toInt()
    private lateinit var status:TextView;private lateinit var net:TextView;private lateinit var info:TextView;private lateinit var times:TextView
    private lateinit var deadline:TextView;private lateinit var totals:TextView;private lateinit var sync:TextView;private lateinit var history:TextView
    private lateinit var toggle:Button;private lateinit var progress:ProgressBar
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        try{s=Store.get(this);secrets=Secrets(this)}catch(e:Throwable){
            setContentView(TextView(this).apply{text="OfficeBeacon: Datenmigration fehlgeschlagen. Alte Daten wurden nicht gelöscht. Bitte App nicht deinstallieren.";setPadding(24,60,24,24)});return
        }
        BeaconService.channels(this);home();handler.post(loop)
        if(s.p.getBoolean("enabled",false)&&!BeaconService.running)handler.post { if(!isFinishing) requestStart() }
    }
    private fun dp(n:Int)=(n*resources.displayMetrics.density+0.5f).toInt()
    private fun shape(color:Int,r:Int,stroke:Int=0)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat();if(stroke!=0)setStroke(dp(1),stroke)}
    private fun col()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun text(v:String,sp:Int=15,color:Int=fg,bold:Boolean=false)=TextView(this).apply{text=v;textSize=sp.toFloat();setTextColor(color);if(bold)setTypeface(Typeface.DEFAULT,Typeface.BOLD)}
    private fun space(l:LinearLayout,n:Int){l.addView(View(this),LinearLayout.LayoutParams(1,dp(n)))}
    private fun card():LinearLayout=col().apply{background=shape(panel,18,border);setPadding(dp(18),dp(15),dp(18),dp(15));content.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})}
    private fun button(l:LinearLayout,label:String,primary:Boolean=false,action:()->Unit):Button=Button(this).apply{
        text=label;textSize=15f;isAllCaps=false;setTextColor(if(primary)bg else fg);setTypeface(Typeface.DEFAULT,Typeface.BOLD);background=shape(if(primary)green else panel,12,if(primary)0 else border);minimumHeight=dp(48);setOnClickListener{action()};l.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
    }
    private fun frame(title:String){
        val root=col().apply{setBackgroundColor(bg);setOnApplyWindowInsetsListener{v,i->val a=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);i}}
        val scroll=ScrollView(this).apply{isFillViewport=true};content=col().apply{setPadding(dp(20),dp(18),dp(20),dp(20))};scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,-1));setContentView(root);root.requestApplyInsets()
        val header=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        val labels=col();labels.addView(text(title,26,fg,true));labels.addView(text("OfficeBeacon · v"+Store.VERSION,13,muted));header.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        val nav=Button(this).apply{text=if(page=="home")"⚙" else "Zurück";isAllCaps=false;setOnClickListener{if(page=="home")settings() else home()}}
        header.addView(nav);content.addView(header);space(content,20)
    }
    private fun home(){
        page="home";frame("OfficeBeacon")
        val top=card();status=text("",16,green,true);top.addView(status);space(top,12)
        top.addView(text("Netto-Anwesenheitszeit",15,muted));net=text("0:00 h",46,green,true);top.addView(net)
        progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=1000;progressTintList=android.content.res.ColorStateList.valueOf(green)};top.addView(progress)
        info=text("",13,muted);top.addView(info);space(top,12);times=text("",20,fg,true);top.addView(times);deadline=text("",17,amber,true);top.addView(deadline)
        toggle=button(top,"Erfassung starten",true){if(BeaconService.running||s.p.getBoolean("enabled",false)){s.p.edit().putBoolean("enabled",false).apply();stopService(Intent(this,BeaconService::class.java));syncAfterChange();refresh()}else requestStart()}
        card().let{it.addView(text("Woche / Monat",18,fg,true));totals=text("",18);it.addView(totals)}
        card().let{it.addView(text("Synchronisation",18,fg,true));sync=text("",14,muted);it.addView(sync)}
        card().let{it.addView(text("Letzte Tage · netto",18,fg,true));history=text("");it.addView(history);button(it,"CSV exportieren"){startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"OfficeBeacon.csv").addCategory(Intent.CATEGORY_OPENABLE),42)};button(it,"Zeiten korrigieren"){editDay()}}
        refresh()
    }
    private fun refresh(){
        if(page!="home"||!::status.isInitialized)return
        try{
            val all=s.days();val d=all.firstOrNull{it.date==Store.day(System.currentTimeMillis())}
            status.text=if(BeaconService.present())"● Im Büro · ${BeaconService.rssi} dBm" else "○ "+BeaconService.status
            status.setTextColor(if(BeaconService.present())green else muted)
            val n=d?.net()?:0;val lim=d?.limit?:s.limit()
            net.text=Store.duration(n);progress.progress=(n*1000/(lim*60000).coerceAtLeast(1)).coerceAtMost(1000).toInt()
            info.text="Warnung bei ${Store.duration(lim*60000)}\nPause: ${d?.pause?:s.pause()} min ab ${Store.duration((d?.pauseAfter?:s.pauseAfter())*60000)} · ${d?.appliedPause()?:0} min abgezogen\nAnwesenheit brutto: ${Store.duration(d?.presence()?:0)}"
            times.text="First Seen        Last Seen\n${Store.time(d?.first?:0)}       ${Store.time(d?.last?:0)}"
            deadline.text=if(d==null)"Warnzeit —" else if(d.alarm)"Warnschwelle erreicht" else "Warnzeit "+Store.time(d.deadline())
            toggle.text=if(BeaconService.running||s.p.getBoolean("enabled",false))"Erfassung stoppen" else "Erfassung starten"
            val today=LocalDate.now();val monday=today.minusDays(today.dayOfWeek.value.toLong()-1)
            val w=all.filter{LocalDate.parse(it.date) in monday..today};val m=all.filter{YearMonth.from(LocalDate.parse(it.date))==YearMonth.from(today)}
            totals.text="${Store.duration(w.sumOf{it.net()})} / ${Store.duration(m.sumOf{it.net()})}\nBrutto: ${Store.duration(w.sumOf{it.presence()})} / ${Store.duration(m.sumOf{it.presence()})}"
            sync.text="Dropbox: "+s.p.getString("dropboxStatus","Nicht verbunden")+"\nE-Mail: "+s.p.getString("mailStatus",if(secrets.has("smtp"))"Eingerichtet" else "Nicht eingerichtet")
            history.text=all.take(7).joinToString("\n"){LocalDate.parse(it.date).format(DateTimeFormatter.ofPattern("dd.MM."))+"   "+Store.time(it.first).take(5)+" – "+Store.time(it.last).take(5)+"   "+Store.duration(it.net())}.ifEmpty{"Noch keine Daten"}
        }catch(e:Exception){status.text="Speicherfehler – Daten prüfen";status.setTextColor(amber)}
    }
    private val loop=object:Runnable{override fun run(){refresh();handler.postDelayed(this,2000)}}
    private fun granted(p:String)=checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
    private fun requestStart(){
        val perms=mutableListOf(Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
        if(Build.VERSION.SDK_INT>=33)perms.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing=perms.filterNot(::granted)
        if(missing.isNotEmpty())requestPermissions(missing.toTypedArray(),41) else startMonitor()
    }
    private fun startMonitor(){
        if(!granted(Manifest.permission.BLUETOOTH_SCAN)||!granted(Manifest.permission.BLUETOOTH_CONNECT)){toast("Bluetooth-Berechtigung fehlt");return}
        s.p.edit().putBoolean("enabled",true).apply()
        try{startForegroundService(Intent(this,BeaconService::class.java))}catch(e:Exception){s.p.edit().putBoolean("enabled",false).apply();toast("Dienst konnte nicht gestartet werden")}
        if(!granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION))AlertDialog.Builder(this).setTitle("Hintergrund-Erfassung").setMessage("Für zuverlässigen Beacon-Empfang Standortzugriff in den App-Berechtigungen auf „Immer zulassen“ stellen. Kein GPS.").setPositiveButton("App-Einstellungen"){_,_->appInfo()}.setNegativeButton("Später",null).show()
        refresh()
    }
    override fun onRequestPermissionsResult(r:Int,p:Array<out String>,a:IntArray){super.onRequestPermissionsResult(r,p,a);if(r==41)startMonitor()}
    private fun appInfo(){startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")))}
    private fun toast(t:String){Toast.makeText(this,t,Toast.LENGTH_LONG).show()}
    private fun field(l:LinearLayout,label:String,value:String,type:Int=InputType.TYPE_CLASS_TEXT):EditText{
        l.addView(text(label,13,muted));return EditText(this).apply{setSingleLine(true);setTextColor(fg);inputType=type;setText(value);background=shape(bg,10,border);setPadding(dp(10),dp(8),dp(10),dp(8));l.addView(this,LinearLayout.LayoutParams(-1,dp(49)));space(l,10)}
    }
    private fun settings(){
        page="settings";frame("Einstellungen")
        val calc=card();calc.addView(text("Arbeitszeit",19,fg,true))
        val pause=field(calc,"Pause in Minuten",s.pause().toString(),2);val after=field(calc,"Pause ab Anwesenheit (Min.)",s.pauseAfter().toString(),2);val warning=field(calc,"Warnschwelle netto (Min.)",s.limit().toString(),2);val rssi=field(calc,"Minimale Signalstärke (dBm)",s.rssiLimit().toString(),2 or InputType.TYPE_NUMBER_FLAG_SIGNED)
        button(calc,"Arbeitszeit speichern",true){try{s.configure(pause.text.toString().toLong(),after.text.toString().toLong(),warning.text.toString().toLong(),rssi.text.toString().toInt());toast("Gespeichert");syncAfterChange()}catch(e:Exception){toast("Ungültige Einstellungen oder Speicherfehler")}}
        button(calc,"Alarm testen"){BeaconService.alarm(this,"OfficeBeacon · Testalarm","Keine Arbeitszeitwarnung.")}
        val gm=card();gm.addView(text("Automatische E-Mail",19,fg,true))
        val sender=field(gm,"Absender",s.sender());val rec=field(gm,"Empfänger",s.recipient());val pass=field(gm,if(secrets.has("smtp"))"App-Passwort (gespeichert)" else "Gmail-App-Passwort","",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        fun saveMail():Boolean=try{val a=sender.text.toString().trim();val b=rec.text.toString().trim();val p=pass.text.toString().replace(" ","");require(Cloud.validMail(a)&&Cloud.validMail(b)&&(p.isEmpty()||p.matches(Regex("[A-Za-z0-9]{16}"))));if(p.isNotEmpty()){secrets.put("smtp",p);pass.setText("")};s.p.edit().putString("sender",a).putString("recipient",b).putString("mailStatus",if(secrets.has("smtp"))"Eingerichtet" else "App-Passwort fehlt").apply();toast("Gespeichert");true}catch(e:Exception){toast("E-Mail-Einstellungen prüfen");false}
        button(gm,"E-Mail speichern",true){saveMail()};button(gm,"Testmail senden"){if(saveMail())task("Testmail"){Cloud(this).mail("OfficeBeacon Test","Der automatische Mailversand ist eingerichtet.")}}
        button(gm,"Gmail-App-Passwort erstellen"){open("https://myaccount.google.com/apppasswords")};button(gm,"Mailverbindung entfernen"){task("Mailverbindung entfernen"){secrets.put("smtp","");s.p.edit().putString("mailStatus","Nicht eingerichtet").apply()}}
        val db=card();db.addView(text("Dropbox",19,fg,true));db.addView(text("Monats-CSV je Kalenderjahr · App-Ordner · files.content.write",13,muted))
        val key=field(db,"Dropbox App-Key",s.p.getString("pendingKey",s.p.getString("dropboxKey","")).orEmpty());button(db,"Dropbox-App anlegen"){open("https://www.dropbox.com/developers/apps")}
        button(db,"1. Dropbox autorisieren",true){try{open(Cloud(this).authorizationUrl(key.text.toString().trim()))}catch(e:Exception){toast("App-Key oder Autorisierung prüfen")}}
        val code=field(db,"Autorisierungscode","");button(db,"2. Code übernehmen",true){val v=code.text.toString();task("Dropbox verbinden"){Cloud(this).apply{authorize(v);sync()}}}
        button(db,"Jetzt synchronisieren"){task("Dropbox-Synchronisation"){require(secrets.has("refresh"));Cloud(this).sync(true)}};button(db,"Dropbox lokal trennen"){task("Dropbox trennen"){Cloud(this).disconnect()}}
        val ble=card();ble.addView(text("Beacon und Berechtigungen",19,fg,true));ble.addView(text("OfficeBeacon\n"+Store.UUID+"\nMajor 1 · Minor 1",14,muted));button(ble,"Android-App-Einstellungen"){appInfo()};button(ble,"Akku-Einstellungen"){try{startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))}catch(e:Exception){appInfo()}}
    }
    private fun task(name:String,work:()->Unit){toast("$name läuft …");io.execute{try{work();handler.post{toast("$name erfolgreich");if(page=="settings"&&!isFinishing)settings()}}catch(e:Exception){handler.post{toast("$name: "+Cloud.error(e))}}}}
    private fun syncAfterChange(){if(secrets.has("refresh")){s.p.edit().putString("dropboxStatus","Synchronisation ausstehend").apply();io.execute{runCatching{Cloud(applicationContext).sync()}}}}
    private fun open(url:String){try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}catch(e:Exception){toast("Kein Browser verfügbar")}}
    private fun editDay(){
        val ds=s.days();if(ds.isEmpty()){toast("Noch keine Daten");return}
        AlertDialog.Builder(this).setTitle("Tag wählen").setItems(ds.map{it.date}.toTypedArray()){_,n->
            val x=ds[n];val l=col().apply{setPadding(dp(20),dp(10),dp(20),dp(10))};val a=field(l,"First Seen",Store.time(x.first));val b=field(l,"Last Seen",Store.time(x.last))
            val d=AlertDialog.Builder(this).setTitle(x.date).setMessage("HH:mm oder HH:mm:ss. Die laufende Erfassung kann Last Seen weiterführen.").setView(l).setPositiveButton("Speichern",null).setNegativeButton("Abbrechen",null).create()
            d.setOnShowListener{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{try{s.edit(x.date,Store.parseEditTime(x.date,a.text.toString()),Store.parseEditTime(x.date,b.text.toString()));d.dismiss();home();syncAfterChange();toast("Korrektur gespeichert")}catch(e:Exception){b.error="Zeit, Reihenfolge oder Speicher prüfen"}}};d.show()
        }.setNegativeButton("Abbrechen",null).show()
    }
    override fun onActivityResult(r:Int,result:Int,data:Intent?){super.onActivityResult(r,result,data);if(r==42&&result==RESULT_OK)data?.data?.let{u->try{requireNotNull(contentResolver.openOutputStream(u)).use{it.write(s.export().toByteArray())};toast("CSV exportiert")}catch(e:Exception){toast("Export fehlgeschlagen")}}}
    override fun onBackPressed(){if(page!="home")home() else super.onBackPressed()}
    override fun onDestroy(){handler.removeCallbacksAndMessages(null);io.shutdown();super.onDestroy()}
}
