package com.calchider.app.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;

/** PIN = PBKDF2 hash, encrypted with a non-exportable Android Keystore AES-GCM key. Never stored in plaintext. */
public class PinManager {
    private static final String ALIAS = "calchider_pin_key";
    private static final int ITER = 120000;
    private final SharedPreferences p;

    public PinManager(Context c) {
        p = c.getApplicationContext().getSharedPreferences("secure_prefs", Context.MODE_PRIVATE);
    }

    public static boolean valid(String s) { return s != null && s.matches("\\d{4,8}"); }
    public boolean hasPin() { return p.contains("blob"); }
    public boolean biometricEnabled() { return p.getBoolean("bio", false); }
    public void setBiometricEnabled(boolean b) { p.edit().putBoolean("bio", b).apply(); }
    public long lockRemainingMs() { return Math.max(0, p.getLong("lock_until", 0) - System.currentTimeMillis()); }

    private SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build());
            return kg.generateKey();
        }
        return (SecretKey) ks.getKey(ALIAS, null);
    }

    private byte[] derive(String pin, byte[] salt) throws Exception {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec(pin.toCharArray(), salt, ITER, 256)).getEncoded();
    }

    private static String b64(byte[] b) { return Base64.encodeToString(b, Base64.NO_WRAP); }
    private static byte[] d(String s) { return Base64.decode(s, Base64.NO_WRAP); }

    public synchronized boolean setPin(String pin) {
        if (!valid(pin)) return false;
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key());
            byte[] ct = c.doFinal(derive(pin, salt));
            return p.edit().putString("blob", b64(salt) + ":" + b64(c.getIV()) + ":" + b64(ct))
                    .putInt("fails", 0).putLong("lock_until", 0).commit();
        } catch (Exception e) { return false; }
    }

    public synchronized boolean verify(String pin) {
        if (!hasPin() || !valid(pin) || lockRemainingMs() > 0) return false;
        boolean ok = false;
        try {
            String[] s = p.getString("blob", "").split(":");
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, d(s[1])));
            ok = MessageDigest.isEqual(c.doFinal(d(s[2])), derive(pin, d(s[0])));
        } catch (Exception ignored) { }
        if (ok) {
            p.edit().putInt("fails", 0).apply();
        } else {
            int f = p.getInt("fails", 0) + 1;
            long lock = f >= 5 ? Math.min(900000L, 30000L << Math.min(f - 5, 5)) : 0;
            p.edit().putInt("fails", f).putLong("lock_until", lock > 0 ? System.currentTimeMillis() + lock : 0).apply();
        }
        return ok;
    }
}
