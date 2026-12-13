package co.fesc.watch.core;

import com.google.gson.Gson;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * Guarda la sesion cifrada con AES-GCM. La clave se deriva con PBKDF2 a partir de
 * datos de la maquina; es ofuscacion razonable (evita texto plano en disco), no una
 * boveda de seguridad.
 */
public final class Credentials {

    private static final byte[] MAGIC = {'F', 'W', '1'};
    private static final int SALT_LEN = 16;
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;
    private static final int ITERATIONS = 120_000;
    private static final SecureRandom RND = new SecureRandom();

    private Credentials() {
    }

    public static Path path() {
        return AppData.file("session.bin");
    }

    public static void save(Account account) {
        try {
            Files.write(path(), cifrar(new Gson().toJson(account).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ignored) {
            // si falla el guardado, la app sigue pidiendo credenciales al abrir
        }
    }

    /** Cifra con la clave de esta maquina (formato MAGIC|salt|iv|datos). */
    public static byte[] cifrar(byte[] json) throws Exception {
        {
            byte[] salt = new byte[SALT_LEN];
            RND.nextBytes(salt);
            byte[] iv = new byte[IV_LEN];
            RND.nextBytes(iv);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(salt), new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(json);

            byte[] out = new byte[MAGIC.length + SALT_LEN + IV_LEN + encrypted.length];
            int p = 0;
            System.arraycopy(MAGIC, 0, out, p, MAGIC.length);
            p += MAGIC.length;
            System.arraycopy(salt, 0, out, p, SALT_LEN);
            p += SALT_LEN;
            System.arraycopy(iv, 0, out, p, IV_LEN);
            p += IV_LEN;
            System.arraycopy(encrypted, 0, out, p, encrypted.length);
            return out;
        }
    }

    public static Account load() {
        Path file = path();
        if (!Files.exists(file)) {
            return null;
        }
        try {
            byte[] json = descifrar(Files.readAllBytes(file));
            return json == null ? null : new Gson().fromJson(new String(json, StandardCharsets.UTF_8), Account.class);
        } catch (Exception e) {
            return null;
        }
    }

    /** Inverso de cifrar; null si el formato no es el esperado. */
    public static byte[] descifrar(byte[] all) throws Exception {
        {
            if (all.length < MAGIC.length + SALT_LEN + IV_LEN + 16) {
                return null;
            }
            int p = 0;
            byte[] magic = Arrays.copyOfRange(all, p, p + MAGIC.length);
            if (!Arrays.equals(magic, MAGIC)) {
                return null;
            }
            p += MAGIC.length;
            byte[] salt = Arrays.copyOfRange(all, p, p + SALT_LEN);
            p += SALT_LEN;
            byte[] iv = Arrays.copyOfRange(all, p, p + IV_LEN);
            p += IV_LEN;
            byte[] encrypted = Arrays.copyOfRange(all, p, all.length);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(salt), new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(encrypted);
        }
    }

    public static void clear() {
        try {
            Files.deleteIfExists(path());
        } catch (IOException ignored) {
            // nada
        }
    }

    private static SecretKey key(byte[] salt) throws Exception {
        char[] machine = (machineId() + "|fesc-watch|v1").toCharArray();
        PBEKeySpec spec = new PBEKeySpec(machine, salt, ITERATIONS, 256);
        try {
            byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(raw, "AES");
        } finally {
            spec.clearPassword();
        }
    }

    private static String machineId() {
        String user = System.getProperty("user.name", "user");
        String computer = System.getenv("COMPUTERNAME");
        if (computer == null || computer.isBlank()) {
            computer = "pc";
        }
        return user + "@" + computer;
    }
}
