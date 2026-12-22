package de.gudera.officebeacon
import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.net.*
import java.io.*
import java.security.*
import javax.net.ssl.*

class Cloud(c: Context) {
    private val s=Store.get(c)
    private val secret=Secrets(c)
    fun authorizationUrl(key: String): String = synchronized(lock) {
        require(key.matches(Regex("[A-Za-z0-9_-]{5,100}")))
        val verifier=b64(ByteArray(48).also { SecureRandom().nextBytes(it) })
        secret.put("pkce",verifier);check(s.p.edit().putString("pendingKey",key).commit())
        "https://www.dropbox.com/oauth2/authorize?client_id=${enc(key)}&response_type=code&token_access_type=offline&code_challenge_method=S256&code_challenge=${enc(sha(verifier))}&scope=files.content.write"
    }
    fun authorize(code: String)=synchronized(lock) {
        val key=s.p.getString("pendingKey","").orEmpty();val v=secret.get("pkce")
        require(key.isNotEmpty()&&v.isNotEmpty()&&code.isNotBlank())
        val j=post(TOKEN,"application/x-www-form-urlencoded","code=${enc(code.trim())}&grant_type=authorization_code&client_id=${enc(key)}&code_verifier=${enc(v)}")
        secret.put("refresh",j.getString("refresh_token"));secret.put("pkce","")
        val e=s.p.edit().putString("dropboxKey",key).remove("pendingKey").putString("dropboxStatus","Verbunden")
        s.p.all.keys.filter { it.startsWith("sync:")||it.startsWith("syncMonth:") }.forEach { e.remove(it) };check(e.commit())
    }
    fun disconnect()=synchronized(lock) {
        secret.put("refresh","");secret.put("pkce","");s.p.edit().remove("dropboxKey").remove("pendingKey").putString("dropboxStatus","Nicht verbunden").apply()
    }
    private fun access(): String {
        val key=s.p.getString("dropboxKey","").orEmpty();val r=secret.get("refresh")
        require(key.isNotEmpty()&&r.isNotEmpty())
        return post(TOKEN,"application/x-www-form-urlencoded","grant_type=refresh_token&refresh_token=${enc(r)}&client_id=${enc(key)}").getString("access_token")
    }
    fun sync(force: Boolean=false)=synchronized(lock) {
        if(!secret.has("refresh"))return@synchronized
        try {
            var token: String?=null
            for((path,csv) in s.monthlyCsv()){
                val hash=sha(csv);val key="syncMonth:$path"
                if(!force&&hash==s.p.getString(key,""))continue
                if(token==null)token=access()
                val arg=JSONObject().put("path",path).put("mode","overwrite").put("autorename",false).put("mute",true)
                post("https://content.dropboxapi.com/2/files/upload","application/octet-stream",csv,token,arg.toString())
                check(s.p.edit().putString(key,hash).commit())
            }
            s.p.edit().putString("dropboxStatus","Synchronisiert "+Store.time(System.currentTimeMillis())).apply()
        }catch(e:Exception){s.p.edit().putString("dropboxStatus","Sync ausstehend: "+error(e)).apply();throw e}
    }
    fun mail(subject: String,message: String) {
        val user=s.sender();val to=s.recipient();val pass=secret.get("smtp")
        require(validMail(user)&&validMail(to)&&pass.isNotEmpty())
        Socket().use { raw ->
            raw.connect(InetSocketAddress("smtp.gmail.com",465),15000)
            ((SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(raw,"smtp.gmail.com",465,true) as SSLSocket).use { socket ->
                socket.soTimeout=20000;socket.sslParameters=socket.sslParameters.apply { endpointIdentificationAlgorithm="HTTPS" };socket.startHandshake()
                val input=socket.inputStream.bufferedReader(Charsets.US_ASCII);val out=socket.outputStream.bufferedWriter(Charsets.US_ASCII)
                fun expect(vararg codes: Int) { var line: String; do { line=input.readLine()?:throw IOException("SMTP Verbindung beendet") }while(line.getOrNull(3)=='-');val code=line.take(3).toInt();if(code !in codes)throw IOException("SMTP $code") }
                fun cmd(command: String,vararg codes: Int){out.write(command+"\r\n");out.flush();expect(*codes)}
                expect(220);cmd("EHLO officebeacon.local",250);cmd("AUTH PLAIN "+Base64.encodeToString(("\u0000"+user+"\u0000"+pass).toByteArray(),Base64.NO_WRAP),235)
                cmd("MAIL FROM:<$user>",250);cmd("RCPT TO:<$to>",250,251);cmd("DATA",354)
                val subj=Base64.encodeToString(subject.toByteArray(),Base64.NO_WRAP)
                out.write("From: $user\r\nTo: $to\r\nSubject: =?UTF-8?B?$subj?=\r\nMIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: base64\r\n\r\n")
                Base64.encodeToString(message.toByteArray(),Base64.NO_WRAP).chunked(76).forEach { out.write(it+"\r\n") }
                out.write(".\r\n");out.flush();expect(250)
                runCatching { out.write("QUIT\r\n");out.flush() }
            }
        }
    }
    fun pendingMail()=synchronized(mailLock) {
        if(!secret.has("smtp"))return@synchronized
        for(d in s.days().asReversed().filter { it.alarm&&!it.mail }){
            mail("OfficeBeacon: Arbeitszeit-Warnung","Datum: ${d.date}\nFirst Seen: ${Store.time(d.first)}\nLast Seen: ${Store.time(d.last)}\nNetto: ${Store.duration(d.net())}\nAbgezogene Pause: ${d.appliedPause()} Minuten\nBitte Arbeitszeit prüfen.\n")
            s.markMail(d.date);s.p.edit().putString("mailStatus","Versendet "+Store.time(System.currentTimeMillis())).apply()
        }
    }
    companion object {
        private val lock=Any();private val mailLock=Any()
        private const val TOKEN="https://api.dropboxapi.com/oauth2/token"
        fun validMail(x: String)=x.matches(Regex("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"))
        fun error(e: Exception)=e.message?.takeIf { it.startsWith("HTTP ")||it.startsWith("SMTP ") }?:"Verbindung oder Einstellungen prüfen"
        private fun enc(x: String)=URLEncoder.encode(x,"UTF-8")
        private fun b64(x: ByteArray)=Base64.encodeToString(x,Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE)
        private fun sha(x: String)=b64(MessageDigest.getInstance("SHA-256").digest(x.toByteArray()))
        private fun post(url: String,type: String,body: String,token: String?=null,arg: String?=null): JSONObject {
            val c=URL(url).openConnection() as HttpsURLConnection
            try {
                c.requestMethod="POST";c.doOutput=true;c.instanceFollowRedirects=false;c.connectTimeout=15000;c.readTimeout=20000
                c.setRequestProperty("Content-Type",type);token?.let { c.setRequestProperty("Authorization","Bearer $it") };arg?.let { c.setRequestProperty("Dropbox-API-Arg",it) }
                val bytes=body.toByteArray();c.setFixedLengthStreamingMode(bytes.size);c.outputStream.use { it.write(bytes) }
                if(c.responseCode !in 200..299)throw IOException("HTTP "+c.responseCode)
                return c.inputStream.use { input -> val out=ByteArrayOutputStream(); val b=ByteArray(4096);while(true){val n=input.read(b);if(n<0)break;out.write(b,0,n);require(out.size()<=1048576)};JSONObject(out.toString("UTF-8")) }
            }finally{c.disconnect()}
        }
    }
}
