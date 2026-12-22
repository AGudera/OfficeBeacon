package de.gudera.officebeacon

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

class Secrets(c: Context) {
    private val p=c.applicationContext.getSharedPreferences("secrets",0)
    fun has(name: String)=p.contains(name)
    @Synchronized fun put(name: String,value: String) {
        if(value.isEmpty()){check(p.edit().remove(name).commit());return}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(name.toByteArray())
        check(p.edit().putString(name,Base64.encodeToString(cipher.iv,Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(value.toByteArray()),Base64.NO_WRAP)).commit())
    }
    @Synchronized fun get(name: String): String {
        val parts=p.getString(name,null)?.split(":",limit=2)?:return ""
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(parts[0],Base64.DEFAULT)))
        cipher.updateAAD(name.toByteArray())
        return cipher.doFinal(Base64.decode(parts[1],Base64.DEFAULT)).toString(Charsets.UTF_8)
    }
    companion object {
        @Synchronized private fun key(): SecretKey {
            val alias="OfficeBeaconLocalKey"
            val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if(!ks.containsAlias(alias)) KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
                generateKey()
            }
            return ks.getKey(alias,null) as SecretKey
        }
    }
}
