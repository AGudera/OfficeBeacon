package de.gudera.officebeacon;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class Store {
    static final String UUID="42A00000-2026-4000-8000-000000000001";
    static final String DEFAULT_MAIL="";
    static final long DEFAULT_PAUSE=45, DEFAULT_PAUSE_AFTER=360, DEFAULT_LIMIT=570;
    static final DateTimeFormatter HMS=DateTimeFormatter.ofPattern("HH:mm:ss");
    final SharedPreferences p;
    private static Store instance;
    static synchronized Store get(Context c){if(instance==null)instance=new Store(c);return instance;}
    private Store(Context c){p=c.getApplicationContext().getSharedPreferences("office",0);}
    static String day(long t){return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate().toString();}
    static String time(long t){return t<=0?"—":HMS.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()));}
    long pause(){return p.getLong("pause",DEFAULT_PAUSE);}
    long pauseAfter(){return p.getLong("pauseAfter",DEFAULT_PAUSE_AFTER);}
    long limit(){return p.getLong("limit",DEFAULT_LIMIT);}
    String sender(){return p.getString("sender",DEFAULT_MAIL);}
    String recipient(){return p.getString("recipient",DEFAULT_MAIL);}
    int rssiLimit(){return p.getInt("rssi",-100);}
    static class Day {
        String date; long first,last,pause,pauseAfter,limit; boolean alarm,mail;
        Day(String d,long t,long p,long a,long l){date=d;first=last=t;pause=p;pauseAfter=a;limit=l;}
        Day(String d,JSONObject j){date=d;first=j.optLong("first");last=j.optLong("last");pause=j.optLong("pause",DEFAULT_PAUSE);pauseAfter=j.optLong("pauseAfter",DEFAULT_PAUSE_AFTER);limit=j.optLong("limit",DEFAULT_LIMIT);alarm=j.optBoolean("alarm");mail=j.optBoolean("mail");}
        long presence(){return Math.max(0,last-first);}
        long appliedPause(){return presence()>=pauseAfter*60000L?pause:0;}
        long net(){return Math.max(0,presence()-appliedPause()*60000L);}
        long deadline(){return first+(limit+(limit>=pauseAfter?pause:0))*60000L;}
        String csv(){return date+";"+time(first)+";"+time(last)+";"+presence()/60000+";"+appliedPause()+";"+net()/60000+";"+(alarm?1:0)+";"+(mail?1:0)+"\n";}
        JSONObject json(){JSONObject j=new JSONObject();try{j.put("first",first);j.put("last",last);j.put("pause",pause);j.put("pauseAfter",pauseAfter);j.put("limit",limit);j.put("alarm",alarm);j.put("mail",mail);}catch(Exception e){throw new IllegalStateException(e);}return j;}
    }
    static final String HEADER="Datum;FirstSeen;LastSeen;Anwesenheit_min;Pause_min;Netto_min;Alarm;Mail\n";
    synchronized Day read(String d){String s=p.getString("day:"+d,null);if(s==null)return null;try{return new Day(d,new JSONObject(s));}catch(Exception e){return null;}}
    synchronized boolean save(Day d){return p.edit().putString("day:"+d.date,d.json().toString()).commit();}
    synchronized List<Day> days(){ArrayList<Day> a=new ArrayList<>();for(String k:p.getAll().keySet())if(k.startsWith("day:")){Day d=read(k.substring(4));if(d!=null)a.add(d);}a.sort((x,y)->y.date.compareTo(x.date));return a;}
    synchronized boolean observe(long now){
        String date=day(now); Day d=read(date);
        if(d==null)d=new Day(date,now,pause(),pauseAfter(),limit());
        else {d.first=Math.min(d.first,now);d.last=Math.max(d.last,now);d.pause=pause();d.pauseAfter=pauseAfter();d.limit=limit();}
        boolean fire=!d.alarm&&d.net()>=d.limit*60000;
        if(fire)d.alarm=true;
        save(d); return fire;
    }
    synchronized void configure(long pMin,long after,long warning,int rssi){
        p.edit().putLong("pause",pMin).putLong("pauseAfter",after).putLong("limit",warning).putInt("rssi",rssi).commit();
        Day d=read(day(System.currentTimeMillis()));
        if(d!=null){d.pause=pMin;d.pauseAfter=after;d.limit=warning;save(d);}
    }
    synchronized void markMail(String date){Day d=read(date);if(d!=null){d.mail=true;save(d);}}
    synchronized String export(){StringBuilder s=new StringBuilder(HEADER);List<Day>a=days();Collections.reverse(a);for(Day d:a)s.append(d.csv());return s.toString();}
    // Each month is exported from a single snapshot, in chronological order.
    static Map<String,String> monthlyCsv(List<Day> days){
        Map<String,Day> sorted=new TreeMap<>();
        for(Day d:days)sorted.put(d.date,d);
        Map<String,StringBuilder> builders=new TreeMap<>();
        for(Day d:sorted.values()){
            String month=YearMonth.from(LocalDate.parse(d.date)).toString();
            String path="/"+month.substring(0,4)+"/OfficeBeacon_"+month+".csv";
            StringBuilder csv=builders.get(path);
            if(csv==null){csv=new StringBuilder(HEADER);builders.put(path,csv);}
            csv.append(d.csv());
        }
        Map<String,String> result=new LinkedHashMap<>();
        for(Map.Entry<String,StringBuilder> e:builders.entrySet())result.put(e.getKey(),e.getValue().toString());
        return result;
    }
    synchronized Map<String,String> monthlyCsv(){return monthlyCsv(days());}
    synchronized boolean edit(String date,long first,long last){Day d=read(date);if(d==null||last<first||!day(first).equals(date)||!day(last).equals(date)||last>System.currentTimeMillis())return false;d.first=first;d.last=last;return save(d);}
    static long parseEditTime(String date,String value){
        String[] parts=value.trim().split(":",-1);
        if(parts.length<2||parts.length>3)throw new IllegalArgumentException("HH:mm oder HH:mm:ss");
        for(String part:parts)if(!part.matches("[0-9]{1,2}"))throw new IllegalArgumentException("Ungültige Zeit");
        LocalTime time=LocalTime.of(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),parts.length==3?Integer.parseInt(parts[2]):0);
        return LocalDateTime.of(LocalDate.parse(date),time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
    static String duration(long ms){long m=Math.max(0,ms/60000);return String.format(Locale.GERMANY,"%d:%02d h",m/60,m%60);}
}
