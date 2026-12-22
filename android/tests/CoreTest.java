package de.gudera.officebeacon;
import java.time.*;
import java.util.*;

public class CoreTest {
    static int checks=0;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;System.out.println("PASS "+label);}
    static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
    public static void main(String[] args)throws Exception{
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"));
        long start=LocalDateTime.of(2026,12,21,8,0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        Store.Day d=new Store.Day("2026-12-21",start,45,360,570);
        check(d.net()==0,"No negative duration");
        check(Store.time(d.deadline()).equals("18:15:00"),"08:00 + 45 min + 570 min = 18:15");
        d.last=start+23*60000;
        check(d.net()==23*60000L&&d.appliedPause()==0,"No pause at 23 minutes");
        d.last=start+360*60000L-1;
        check(d.net()==360*60000L-1&&d.appliedPause()==0,"No pause one millisecond before six hours");
        d.last++;
        check(d.net()==315*60000L&&d.appliedPause()==45,"Deduct 45 minutes exactly at six hours");
        d.last=start+361*60000L;
        check(d.net()==316*60000L,"Net advances normally after deduction");
        d.pauseAfter=420;
        check(d.net()==361*60000L&&d.appliedPause()==0,"Custom seven-hour threshold");
        d.last=start+420*60000L;
        check(d.net()==375*60000L,"Custom threshold reached");
        d.pauseAfter=360;d.limit=300;
        check(d.deadline()==start+300*60000L,"Early warning before pause threshold");
        d.limit=360;
        check(d.deadline()==start+405*60000L,"Warning exactly at pause threshold deferred");
        d.limit=570;
        d.last=start+23*60000L;
        check(d.csv().equals("2026-12-21;08:00:00;08:23:00;23;0;23;0;0\n"),"CSV contains actual zero deduction before threshold");

        d.last=start+615*60000L-1;
        check(d.net()<570*60000L,"Just before warning");
        d.last++;
        check(d.net()==570*60000L,"Exactly 9.5 hours net");
        check(d.presence()==615*60000L,"Gross 10.25 hours");
        check(d.csv().equals("2026-12-21;08:00:00;18:15:00;615;45;570;0;0\n"),"CSV record");
        org.json.JSONObject legacy=new org.json.JSONObject().put("first",start).put("last",start+23*60000L).put("pause",45).put("limit",570).put("alarm",true).put("mail",true);
        Store.Day upgraded=new Store.Day("2026-12-21",legacy);
        check(upgraded.pauseAfter==360&&upgraded.net()==23*60000L,"Legacy day reads with six-hour default");
        check(upgraded.alarm&&upgraded.mail&&upgraded.first==start,"Legacy alert flags and timestamps preserved");
        upgraded.pauseAfter=420;
        Store.Day restored=new Store.Day(upgraded.date,upgraded.json());
        check(restored.pauseAfter==420&&restored.net()==upgraded.net(),"Custom threshold persists in JSON");
        check(Store.parseEditTime("2026-12-21","8:00")==start,"Edit accepts single-digit hour");
        check(Store.parseEditTime("2026-12-21"," 08:00:00 ")==start,"Edit accepts surrounding whitespace");
        Store.Day corrected=new Store.Day("2026-12-21",start,45,360,570);
        corrected.last=Store.parseEditTime(corrected.date,"18:15");
        check(corrected.net()==570*60000L,"Corrected day net recalculated");
        check(new Store.Day(corrected.date,corrected.json()).net()==570*60000L,"Corrected day persisted and restored");
        try{Store.parseEditTime(corrected.date,"25:00");throw new AssertionError("Invalid hour allowed");}catch(java.time.DateTimeException expected){check(true,"Invalid hour rejected");}
        check(Store.day(start).equals("2026-12-21"),"Local date");
        check(Store.day(start+16*60*60000L).equals("2026-12-22"),"Next day boundary");
        Store.Day december22=new Store.Day("2026-12-22",Store.parseEditTime("2026-12-22","08:00"),45,360,570);
        december22.last=Store.parseEditTime(december22.date,"13:30");
        Store.Day january=new Store.Day("2027-01-01",Store.parseEditTime("2027-01-01","08:00"),45,360,570);
        january.last=Store.parseEditTime(january.date,"17:00");
        List<Store.Day> mixed=Arrays.asList(january,december22,corrected);
        String dec="/2026/OfficeBeacon_2026-12.csv",jan="/2027/OfficeBeacon_2027-01.csv";
        Map<String,String> before=Store.monthlyCsv(mixed);
        check(before.size()==2&&before.containsKey(dec)&&before.containsKey(jan),"Calendar-year/month file separation");
        check(before.get(dec).equals(Store.HEADER+corrected.csv()+december22.csv()),"Monthly CSV header once, sorted ascending");
        check(before.get(jan).equals(Store.HEADER+january.csv()),"New month contains only its own records");
        check(before.equals(Store.monthlyCsv(Arrays.asList(corrected,december22,january))),"Stable snapshot regardless of input order");
        check(Store.monthlyCsv(Arrays.asList(corrected,corrected)).get(dec).equals(Store.HEADER+corrected.csv()),"No duplicate date rows");
        check(Store.monthlyCsv(Collections.emptyList()).isEmpty(),"No empty month files");
        corrected.last=Store.parseEditTime(corrected.date,"16:00");
        Map<String,String> after=Store.monthlyCsv(mixed);
        check(!after.get(dec).equals(before.get(dec))&&after.get(dec).contains(";480;45;435;"),"Historical net correction updates month CSV");
        check(after.get(jan).equals(before.get(jan)),"Historical correction leaves unrelated month unchanged");
        check(after.get(dec).contains(december22.csv()),"Historical correction preserves other days in month");
        byte[] beacon=hex("021542a0000020264000800000000000000100010001c5");
        check(BeaconService.matches(beacon),"Exact OfficeBeacon manufacturer payload");
        beacon[21]=2;check(!BeaconService.matches(beacon),"Wrong minor rejected");beacon[21]=1;
        beacon[19]=2;check(!BeaconService.matches(beacon),"Wrong major rejected");beacon[19]=1;
        beacon[2]=0;check(!BeaconService.matches(beacon),"Different UUID rejected");
        check(!BeaconService.matches(new byte[22]),"Truncated payload rejected");
        check(!BeaconService.matches(null),"Missing payload rejected");
        System.out.println("Passed "+checks+" checks");
    }
}
