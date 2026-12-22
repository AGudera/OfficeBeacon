package de.gudera.officebeacon;

import android.content.Context;
import android.util.Base64;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.net.ssl.*;
import java.util.*;

final class Cloud {
    static final String TOKEN="https://api.dropboxapi.com/oauth2/token";
    static final String UPLOAD="https://content.dropboxapi.com/2/files/upload";
    private static final Object DROPBOX_LOCK=new Object();
    final Store s;final Secrets secret;
    Cloud(Context c){s=Store.get(c);secret=new Secrets(c);}
    static String enc(String x)throws Exception{return URLEncoder.encode(x,"UTF-8");}
    static String b64(byte[] b){return Base64.encodeToString(b,Base64.NO_WRAP|Base64.NO_PADDING|Base64.URL_SAFE);}
    static String sha(String x)throws Exception{return b64(MessageDigest.getInstance("SHA-256").digest(x.getBytes(StandardCharsets.UTF_8)));}
    String authorizationUrl(String key)throws Exception{
        if(!key.matches("[A-Za-z0-9_-]{5,100}"))throw new Exception("App-Key ungültig");
        byte[] rnd=new byte[48];new SecureRandom().nextBytes(rnd);String verifier=b64(rnd);
        secret.put("pkce",verifier);s.p.edit().putString("pendingKey",key).commit();
        return "https://www.dropbox.com/oauth2/authorize?client_id="+enc(key)+"&response_type=code&token_access_type=offline&code_challenge_method=S256&code_challenge="+enc(sha(verifier))+"&scope=files.content.write";
    }
    void authorize(String code)throws Exception{synchronized(DROPBOX_LOCK){
        String key=s.p.getString("pendingKey",""),v=secret.get("pkce");
        if(key.isEmpty()||v.isEmpty()||code.trim().isEmpty())throw new Exception("Autorisierung zuerst im Browser starten");
        JSONObject j=post(TOKEN,"application/x-www-form-urlencoded","code="+enc(code.trim())+"&grant_type=authorization_code&client_id="+enc(key)+"&code_verifier="+enc(v),null,null);
        String refresh=j.getString("refresh_token");secret.put("refresh",refresh);secret.put("pkce","");
        s.p.edit().putString("dropboxKey",key).remove("pendingKey").putString("dropboxStatus","Verbunden").apply();
        // Force a new sync for every month on new authorization.
        android.content.SharedPreferences.Editor e=s.p.edit();for(String k:s.p.getAll().keySet())if(k.startsWith("sync:")||k.startsWith("syncMonth:"))e.remove(k);e.apply();
    }}
    String accessToken()throws Exception{
        String key=s.p.getString("dropboxKey",""),r=secret.get("refresh");
        if(key.isEmpty()||r.isEmpty())throw new Exception("Dropbox nicht verbunden");
        return post(TOKEN,"application/x-www-form-urlencoded","grant_type=refresh_token&refresh_token="+enc(r)+"&client_id="+enc(key),null,null).getString("access_token");
    }
    void disconnect()throws Exception{synchronized(DROPBOX_LOCK){secret.put("refresh","");secret.put("pkce","");s.p.edit().remove("dropboxKey").remove("pendingKey").putString("dropboxStatus","Nicht verbunden").apply();}}
    static JSONObject post(String url,String type,String body,String token,String arg)throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setRequestMethod("POST");c.setDoOutput(true);c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);
        c.setRequestProperty("Content-Type",type);
        if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
        if(arg!=null)c.setRequestProperty("Dropbox-API-Arg",arg);
        byte[] b=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(b.length);
        try{
            try(OutputStream o=c.getOutputStream()){o.write(b);}
            int status=c.getResponseCode();
            if(status<200||status>=300)throw new IOException("HTTP "+status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream o=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){o.write(buf,0,n);if(o.size()>1024*1024)throw new IOException("Antwort zu groß");}
                return new JSONObject(new String(o.toByteArray(),StandardCharsets.UTF_8));
            }
        }finally{c.disconnect();}
    }
    void sync()throws Exception{sync(false);}
    void sync(boolean force)throws Exception{
        // UI and background service share this lock; no stale snapshot can
        // overwrite a more recent upload from another local worker.
        synchronized(DROPBOX_LOCK){
            if(!secret.has("refresh"))return;
            try{
                Map<String,String> months=s.monthlyCsv();String access=null;
                for(Map.Entry<String,String> month:months.entrySet()){
                    String path=month.getKey(),csv=month.getValue(),hash=sha(csv);
                    String key="syncMonth:"+path;
                    if(!force&&hash.equals(s.p.getString(key,"")))continue;
                    if(access==null)access=accessToken();
                    JSONObject arg=new JSONObject().put("path",path).put("mode","overwrite").put("autorename",false).put("mute",true);
                    post(UPLOAD,"application/octet-stream",csv,access,arg.toString());
                    // Only mark a month synced after its successful upload.
                    s.p.edit().putString(key,hash).commit();
                }
                s.p.edit().putString("dropboxStatus","Synchronisiert "+Store.time(System.currentTimeMillis())).apply();
            }catch(Exception e){
                s.p.edit().putString("dropboxStatus","Sync ausstehend: "+BeaconService.shortError(e)).apply();
                throw e;
            }
        }
    }
    static boolean validMail(String x){return x!=null&&x.matches("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");}
    void mail(String subject,String message)throws Exception{
        String user=s.sender(),to=s.recipient(),pass=secret.get("smtp");
        if(!validMail(user)||!validMail(to)||pass.isEmpty())throw new Exception("Gmail App-Passwort und Adressen einrichten");
        // TLS directly, hostname verification enabled. No cleartext SMTP fallback.
        SSLSocketFactory factory=(SSLSocketFactory)SSLSocketFactory.getDefault();
        try(Socket raw=new Socket()){
            raw.connect(new InetSocketAddress("smtp.gmail.com",465),15000);
            try(SSLSocket socket=(SSLSocket)factory.createSocket(raw,"smtp.gmail.com",465,true)){
            socket.setSoTimeout(20000);
            SSLParameters params=socket.getSSLParameters();params.setEndpointIdentificationAlgorithm("HTTPS");socket.setSSLParameters(params);socket.startHandshake();
            BufferedReader in=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.US_ASCII));
            BufferedWriter out=new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.US_ASCII));
            expect(in,220);cmd(out,in,"EHLO officebeacon.local",250);
            String auth=Base64.encodeToString(("\0"+user+"\0"+pass).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP);
            cmd(out,in,"AUTH PLAIN "+auth,235);
            cmd(out,in,"MAIL FROM:<"+user+">",250);cmd(out,in,"RCPT TO:<"+to+">",250,251);cmd(out,in,"DATA",354);
            String encodedSubject="=?UTF-8?B?"+Base64.encodeToString(subject.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP)+"?=";
            String content=Base64.encodeToString(message.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP);
            out.write("From: "+user+"\r\nTo: "+to+"\r\nSubject: "+encodedSubject+"\r\nMIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n");
            for(int i=0;i<content.length();i+=76)out.write(content.substring(i,Math.min(i+76,content.length()))+"\r\n");
            out.write(".\r\n");out.flush();expect(in,250);
            // Once accepted, don't report failure if QUIT is interrupted.
            try{out.write("QUIT\r\n");out.flush();}catch(IOException ignored){}
            }
        }
    }
    private static void cmd(BufferedWriter o,BufferedReader in,String cmd,int... codes)throws Exception{o.write(cmd+"\r\n");o.flush();expect(in,codes);}
    private static void expect(BufferedReader in,int... codes)throws Exception{
        String l;int code=-1;do{l=in.readLine();if(l==null||l.length()<3)throw new IOException("SMTP Verbindung beendet");code=Integer.parseInt(l.substring(0,3));}while(l.length()>3&&l.charAt(3)=='-');
        for(int c:codes)if(code==c)return;throw new IOException("SMTP "+code);
    }
    void pendingMail()throws Exception{
        if(!secret.has("smtp"))return;
        java.util.List<Store.Day> pending=s.days();java.util.Collections.reverse(pending);
        for(Store.Day d:pending){
        if(!d.alarm||d.mail)continue;
        mail("OfficeBeacon: Arbeitszeit-Warnung",
             "Datum: "+d.date+"\nFirst Seen: "+Store.time(d.first)+"\nLast Seen: "+Store.time(d.last)+"\nNetto: "+Store.duration(d.net())+"\nAbgezogene Pause: "+d.appliedPause()+" Minuten\nBitte Arbeitszeit prüfen.\n");
        s.markMail(d.date);s.p.edit().putString("mailStatus","Versendet "+Store.time(System.currentTimeMillis())).apply();
        }
    }
}
