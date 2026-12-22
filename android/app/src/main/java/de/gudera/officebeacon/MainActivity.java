package de.gudera.officebeacon;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int BG=0xff111a20, PANEL=0xff1c2931, BORDER=0xff34434b, TEXT=0xffedf5f2, MUTED=0xffacbcbf, GREEN=0xff72dbaa, AMBER=0xffffc475;
    private static final int PERMS=41, EXPORT=42;
    private Store store;private Secrets secrets;private Handler handler=new Handler(Looper.getMainLooper());
    private ExecutorService io=Executors.newSingleThreadExecutor();
    private LinearLayout root,content;private String page="home";
    private TextView status,net,first,last,deadline,foot,gross,drop,mail,week,month,grossTotals,history;private ProgressBar progress;private Button switchButton;
    private EditText pauseField,pauseAfterField,limitField,rssiField,senderField,recipientField,passField,keyField,codeField;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);store=Store.get(this);secrets=new Secrets(this);BeaconService.channels(this);
        showHome();handler.post(refreshLoop);
        if(store.p.getBoolean("enabled",false)&&!BeaconService.running){
            handler.post(()->{if(!isFinishing()&&store.p.getBoolean("enabled",false)&&!BeaconService.running){
                if(granted(Manifest.permission.BLUETOOTH_SCAN)&&granted(Manifest.permission.BLUETOOTH_CONNECT)){
                    try{startForegroundService(new Intent(this,BeaconService.class));}catch(Exception e){store.p.edit().putBoolean("enabled",false).apply();}
                }else{store.p.edit().putBoolean("enabled",false).apply();}
            }});
        }
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius,int border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(dp(1),border);return d;}
    private TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setIncludeFontPadding(true);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    private LinearLayout card(LinearLayout parent){
        LinearLayout l=col();l.setBackground(shape(PANEL,18,BORDER));l.setPadding(dp(18),dp(15),dp(18),dp(15));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);parent.addView(l,lp);return l;
    }
    private Button btn(String label,boolean primary,Runnable r){
        Button b=new Button(this);b.setText(label);b.setTextSize(15);b.setAllCaps(false);b.setTextColor(primary?0xff10241c:TEXT);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setMinHeight(dp(48));b.setPadding(dp(12),dp(7),dp(12),dp(7));b.setBackground(shape(primary?GREEN:PANEL,12,primary?0:BORDER));b.setOnClickListener(v->r.run());return b;
    }
    private void button(LinearLayout parent,String label,boolean primary,Runnable action){Button b=btn(label,primary,action);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);parent.addView(b,lp);}
    private void flex(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private void frame(String title,String subtitle){
        root=col();root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets a=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return insets;});
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content=col();content.setPadding(dp(20),dp(18),dp(20),dp(20));scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,-1));setContentView(root);root.requestApplyInsets();
        LinearLayout head=row();LinearLayout labels=col();labels.addView(text(title,26,TEXT,true));labels.addView(text(subtitle,13,MUTED,false));flex(head,labels);
        Button nav=btn(page.equals("home")?"⚙":"Zurück",false,()->{if(page.equals("home"))showSettings();else showHome();});
        head.addView(nav,new LinearLayout.LayoutParams(-2,-2));content.addView(head);space(content,20);
    }
    private TextView metric(LinearLayout parent,String label){LinearLayout c=col();c.addView(text(label,13,MUTED,false));TextView value=text("—",23,TEXT,true);c.addView(value);flex(parent,c);return value;}
    private void showHome(){
        page="home";frame("OfficeBeacon",LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd. MMMM",Locale.GERMANY)));
        LinearLayout top=card(content);
        status=text("Erfassung gestoppt",15,GREEN,true);top.addView(status);
        space(top,12);top.addView(text("Netto-Anwesenheitszeit",15,MUTED,false));net=text("0:00 h",46,GREEN,true);top.addView(net);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(1000);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(BORDER));top.addView(progress,new LinearLayout.LayoutParams(-1,dp(9)));
        foot=text("",13,MUTED,false);top.addView(foot);gross=text("",15,TEXT,false);top.addView(gross);space(top,12);
        LinearLayout a=row();first=metric(a,"First Seen");last=metric(a,"Last Seen");top.addView(a);
        space(top,12);deadline=text("Warnzeit —",17,AMBER,true);top.addView(deadline);
        switchButton=btn("Erfassung starten",true,()->{if(BeaconService.running||store.p.getBoolean("enabled",false)){store.p.edit().putBoolean("enabled",false).apply();stopService(new Intent(this,BeaconService.class));refresh();syncAfterChange();}else requestStart();});top.addView(switchButton,new LinearLayout.LayoutParams(-1,dp(50)));
        LinearLayout totals=card(content);LinearLayout rr=row();week=metric(rr,"Woche · netto");month=metric(rr,"Monat · netto");totals.addView(rr);grossTotals=text("",13,MUTED,false);totals.addView(grossTotals);
        LinearLayout sync=card(content);sync.addView(text("Synchronisation",18,TEXT,true));space(sync,6);drop=text("",14,MUTED,false);sync.addView(drop);mail=text("",14,MUTED,false);sync.addView(mail);
        LinearLayout hist=card(content);hist.addView(text("Letzte Tage · netto",18,TEXT,true));space(hist,8);history=text("",15,TEXT,false);hist.addView(history);
        button(hist,"CSV exportieren",false,()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"OfficeBeacon.csv").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,EXPORT);});
        button(hist,"Zeiten korrigieren",false,this::editDay);
        refresh();
    }
    private void refresh(){
        if(!"home".equals(page)||status==null)return;
        long now=System.currentTimeMillis();Store.Day d=store.read(Store.day(now));
        boolean online=BeaconService.running&&now-BeaconService.lastContact<120000;
        status.setText((online?"● Im Büro · "+BeaconService.rssi+" dBm":BeaconService.running?"○ "+BeaconService.status:"○ Erfassung gestoppt"));status.setTextColor(online?GREEN:MUTED);
        long netMs=d==null?0:d.net(),lim=d==null?store.limit():d.limit;
        net.setText(Store.duration(netMs));progress.setProgress((int)Math.min(1000,netMs*1000/Math.max(1,lim*60000)));
        long planned=d==null?store.pause():d.pause, after=d==null?store.pauseAfter():d.pauseAfter;
        long deducted=d==null?0:d.appliedPause();
        foot.setText("Warnung bei "+Store.duration(lim*60000)+"\nPause: "+planned+" min ab "+Store.duration(after*60000)+" · "+deducted+" min abgezogen");
        gross.setText("Anwesenheit brutto: "+Store.duration(d==null?0:d.presence()));
        first.setText(d==null?"—":Store.time(d.first));last.setText(d==null?"—":Store.time(d.last));
        deadline.setText(d==null?"Warnzeit —":d.alarm?"Warnschwelle erreicht":"Warnzeit "+Store.time(d.deadline()));
        switchButton.setText(BeaconService.running||store.p.getBoolean("enabled",false)?"Erfassung stoppen":"Erfassung starten");
        drop.setText("Dropbox: "+store.p.getString("dropboxStatus","Nicht verbunden"));
        mail.setText("E-Mail: "+store.p.getString("mailStatus",secrets.has("smtp")?"Eingerichtet":"Nicht eingerichtet"));
        LocalDate today=LocalDate.now(),monday=today.minusDays(today.getDayOfWeek().getValue()-1);
        long w=0,m=0,wGross=0,mGross=0;StringBuilder h=new StringBuilder();int count=0;
        for(Store.Day x:store.days()){LocalDate date=LocalDate.parse(x.date);if(!date.isBefore(monday)&&!date.isAfter(today)){w+=x.net();wGross+=x.presence();}if(YearMonth.from(date).equals(YearMonth.from(today))){m+=x.net();mGross+=x.presence();}if(count++<7)h.append(date.format(DateTimeFormatter.ofPattern("dd.MM."))).append("     ").append(Store.time(x.first).substring(0,5)).append(" – ").append(Store.time(x.last).substring(0,5)).append("     ").append(Store.duration(x.net())).append("\n");}
        week.setText(Store.duration(w));month.setText(Store.duration(m));grossTotals.setText("Brutto: "+Store.duration(wGross)+" / "+Store.duration(mGross));history.setText(h.length()==0?"Noch keine Anwesenheit erfasst.":h.toString().trim());
    }
    private final Runnable refreshLoop=new Runnable(){public void run(){refresh();handler.postDelayed(this,2000);}};
    private boolean granted(String p){return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;}
    private void requestStart(){
        List<String> missing=new ArrayList<>();
        for(String p:new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION})if(!granted(p))missing.add(p);
        if(Build.VERSION.SDK_INT>=33&&!granted(Manifest.permission.POST_NOTIFICATIONS))missing.add(Manifest.permission.POST_NOTIFICATIONS);
        if(!missing.isEmpty()){requestPermissions(missing.toArray(new String[0]),PERMS);return;}
        startMonitor();
    }
    private void startMonitor(){
        if(!granted(Manifest.permission.BLUETOOTH_SCAN)||!granted(Manifest.permission.BLUETOOTH_CONNECT)){toast("Bluetooth-Berechtigung fehlt");return;}
        store.p.edit().putBoolean("enabled",true).apply();
        try{startForegroundService(new Intent(this,BeaconService.class));}catch(Exception e){store.p.edit().putBoolean("enabled",false).apply();toast("Erfassung konnte nicht gestartet werden");}
        refresh();
        if(!granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)){
            new AlertDialog.Builder(this).setTitle("Hintergrund-Erfassung").setMessage("Für zuverlässige Beacon-Erkennung bei gesperrtem Bildschirm bitte in den App-Berechtigungen den Standortzugriff auf „Immer zulassen“ stellen. Die App verwendet kein GPS.").setPositiveButton("App-Einstellungen",(d,w)->appInfo()).setNegativeButton("Später",null).show();
        }
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] a){super.onRequestPermissionsResult(r,p,a);if(r==PERMS)startMonitor();}
    private void appInfo(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    private void toast(String x){Toast.makeText(this,x,Toast.LENGTH_LONG).show();}
    private EditText field(LinearLayout l,String label,String val,int input){
        l.addView(text(label,13,MUTED,false));EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTextSize(16);e.setInputType(input);e.setText(val);e.setPadding(dp(10),dp(8),dp(10),dp(8));e.setBackground(shape(BG,10,BORDER));l.addView(e,new LinearLayout.LayoutParams(-1,dp(49)));space(l,10);return e;
    }
    private void showSettings(){
        page="settings";frame("Einstellungen","OfficeBeacon · v0.1.3");
        LinearLayout calc=card(content);calc.addView(text("Arbeitszeit",19,TEXT,true));space(calc,8);
        pauseField=field(calc,"Pauschale Pause in Minuten",""+store.pause(),InputType.TYPE_CLASS_NUMBER);
        pauseAfterField=field(calc,"Pause ab Anwesenheit (Minuten)",""+store.pauseAfter(),InputType.TYPE_CLASS_NUMBER);
        limitField=field(calc,"Warnschwelle netto in Minuten",""+store.limit(),InputType.TYPE_CLASS_NUMBER);
        rssiField=field(calc,"Minimale Signalstärke (dBm)",""+store.rssiLimit(),InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED);
        button(calc,"Arbeitszeit speichern",true,()->{
            try{long p=Long.parseLong(pauseField.getText().toString()),a=Long.parseLong(pauseAfterField.getText().toString()),l=Long.parseLong(limitField.getText().toString());int r=Integer.parseInt(rssiField.getText().toString());
                if(p<0||p>240||a<0||a>1439||l<1||l>1200||p+l>=1440||r< -127||r>0)throw new NumberFormatException();
                store.configure(p,a,l,r);toast("Gespeichert");syncAfterChange();
            }catch(Exception e){toast("Ungültige Minuten oder Signalstärke");}
        });
        button(calc,"Alarm testen",false,()->BeaconService.alarm(this,"OfficeBeacon · Testalarm","Dies ist ein Test; keine Arbeitszeitwarnung."));
        LinearLayout gmail=card(content);gmail.addView(text("Automatische E-Mail",19,TEXT,true));space(gmail,6);gmail.addView(text("Gmail: App-Passwort, nicht dein normales Passwort. Lokal verschlüsselt.",13,MUTED,false));space(gmail,8);
        senderField=field(gmail,"Absender",store.sender(),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        recipientField=field(gmail,"Empfänger",store.recipient(),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        passField=field(gmail,secrets.has("smtp")?"App-Passwort (bereits gespeichert)":"Gmail-App-Passwort","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        button(gmail,"E-Mail speichern",true,this::saveMail);
        button(gmail,"Testmail senden",false,()->{if(!saveMail())return;runTask("Testmail",()->new Cloud(this).mail("OfficeBeacon Test","Der automatische Mailversand ist eingerichtet."));});
        button(gmail,"Gmail-App-Passwort erstellen",false,()->open("https://myaccount.google.com/apppasswords"));
        button(gmail,"Mailverbindung entfernen",false,()->{try{secrets.put("smtp","");store.p.edit().putString("mailStatus","Nicht eingerichtet").apply();toast("Mailverbindung entfernt");showSettings();}catch(Exception e){toast("Entfernen fehlgeschlagen");}});
        LinearLayout db=card(content);db.addView(text("Dropbox",19,TEXT,true));space(db,6);db.addView(text("Status: "+store.p.getString("dropboxStatus","Nicht verbunden"),13,MUTED,false));
        db.addView(text("Monats-CSV je Kalenderjahr. Eigene Dropbox-App mit App-Ordner und Berechtigung files.content.write anlegen. Nur App-Key nötig.",13,MUTED,false));space(db,8);
        keyField=field(db,"Dropbox App-Key",store.p.getString("pendingKey",store.p.getString("dropboxKey","")),InputType.TYPE_CLASS_TEXT);
        button(db,"Dropbox-App anlegen",false,()->open("https://www.dropbox.com/developers/apps"));
        button(db,"1. Dropbox autorisieren",true,()->{try{open(new Cloud(this).authorizationUrl(keyField.getText().toString().trim()));}catch(Exception e){toast("App-Key oder Autorisierung prüfen");}});
        codeField=field(db,"Autorisierungscode aus dem Browser","",InputType.TYPE_CLASS_TEXT);
        button(db,"2. Code übernehmen",true,()->{String code=codeField.getText().toString();runTask("Dropbox verbinden",()->{Cloud c=new Cloud(this);c.authorize(code);c.sync();});});
        button(db,"Jetzt synchronisieren",false,()->{if(!secrets.has("refresh")){toast("Dropbox zuerst verbinden");return;}runTask("Dropbox-Synchronisation",()->new Cloud(this).sync(true));});
        button(db,"Dropbox lokal trennen",false,()->runTask("Dropbox lokal trennen",()->new Cloud(this).disconnect()));
        LinearLayout info=card(content);info.addView(text("Beacon und Berechtigungen",19,TEXT,true));space(info,8);info.addView(text("OfficeBeacon\n"+Store.UUID+"\nMajor 1 · Minor 1",14,MUTED,false));
        button(info,"Android-App-Einstellungen",false,this::appInfo);
        button(info,"Akku-Einstellungen öffnen",false,()->{try{startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e){appInfo();}});
    }
    private boolean saveMail(){
        String s=senderField.getText().toString().trim(),r=recipientField.getText().toString().trim(),p=passField.getText().toString().replace(" ","");
        if(!Cloud.validMail(s)||!Cloud.validMail(r)){toast("Gültige E-Mail-Adressen eingeben");return false;}
        if(!p.isEmpty()&&!p.matches("[A-Za-z0-9]{16}")){toast("Gmail-App-Passwort muss 16 Zeichen haben");return false;}
        try{if(!p.isEmpty()){secrets.put("smtp",p);passField.setText("");}store.p.edit().putString("sender",s).putString("recipient",r).putString("mailStatus",secrets.has("smtp")?"Eingerichtet":"App-Passwort fehlt").apply();toast("Gespeichert");return true;}catch(Exception e){toast("Speichern fehlgeschlagen");return false;}
    }
    interface Task{void run()throws Exception;}
    private void runTask(String name,Task task){toast(name+" läuft …");io.execute(()->{try{task.run();handler.post(()->{toast(name+" erfolgreich");if(page.equals("settings"))showSettings();});}catch(Exception e){handler.post(()->toast(name+": "+BeaconService.shortError(e)));}});}
    private void syncAfterChange(){
        if(!secrets.has("refresh"))return;
        store.p.edit().putString("dropboxStatus","Synchronisation ausstehend").apply();
        Context app=getApplicationContext();
        io.execute(()->{try{new Cloud(app).sync();}catch(Exception ignored){/* Cloud stores error; service retries. */}});
    }
    private void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("Kein Browser verfügbar");}}
    private void editDay(){
        List<Store.Day> ds=store.days();if(ds.isEmpty()){toast("Noch keine Daten");return;}
        String[] dates=new String[ds.size()];for(int i=0;i<dates.length;i++)dates[i]=ds.get(i).date;
        new AlertDialog.Builder(this).setTitle("Tag wählen").setItems(dates,(d,n)->{
            Store.Day x=ds.get(n);LinearLayout l=col();l.setPadding(dp(20),dp(10),dp(20),dp(10));EditText a=field(l,"First Seen (HH:mm:ss)",Store.time(x.first),InputType.TYPE_CLASS_TEXT);EditText b=field(l,"Last Seen (HH:mm:ss)",Store.time(x.last),InputType.TYPE_CLASS_TEXT);
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle(x.date)
                .setView(l).setMessage("HH:mm oder HH:mm:ss. Bei laufender Erfassung kann Last Seen am heutigen Tag weiterlaufen.")
                .setPositiveButton("Speichern",null).setNegativeButton("Abbrechen",null).create();
            dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(vv->{
                final long f,t;
                try{f=Store.parseEditTime(x.date,a.getText().toString());}catch(Exception e){a.setError("Zeitformat HH:mm oder HH:mm:ss");return;}
                try{t=Store.parseEditTime(x.date,b.getText().toString());}catch(Exception e){b.setError("Zeitformat HH:mm oder HH:mm:ss");return;}
                if(t<f){b.setError("Last Seen muss nach First Seen liegen");return;}
                if(t>System.currentTimeMillis()){b.setError("Zeit liegt in der Zukunft");return;}
                if(!store.edit(x.date,f,t)){toast("Korrektur konnte nicht gespeichert werden");return;}
                Store.Day saved=store.read(x.date);
                if(saved==null||saved.first!=f||saved.last!=t){toast("Korrektur konnte nicht bestätigt werden");return;}
                dialog.dismiss();showHome();syncAfterChange();
                toast("Gespeichert: "+x.date+" · netto "+Store.duration(saved.net()));
            }));
            dialog.show();
        }).setNegativeButton("Abbrechen",null).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==EXPORT&&result==RESULT_OK&&data!=null&&data.getData()!=null){try(OutputStream o=getContentResolver().openOutputStream(data.getData())){if(o==null)throw new Exception();o.write(store.export().getBytes(StandardCharsets.UTF_8));toast("CSV exportiert");}catch(Exception e){toast("Export fehlgeschlagen");}}}
    @Override public void onBackPressed(){if(!page.equals("home"))showHome();else super.onBackPressed();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);io.shutdown();super.onDestroy();}
}
