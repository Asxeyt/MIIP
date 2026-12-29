package miip.core;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Locale;

/** native/src/lib.rs içindeki P2P katmanı. */
final class Native {
    private static boolean loaded;

    private Native() {}

    static native long start(byte[] secretKey) throws IOException;
    static native String id(long h) throws IOException;
    static native boolean checkId(String id) throws IOException;
    static native void setFriends(long h, String commaSeparatedIds) throws IOException;
    static native String poll(long h, int timeoutMs) throws IOException;
    static native void send(long h, String id, String message) throws IOException;
    static native void host(long h, int lanPort) throws IOException;
    static native int join(long h, String id) throws IOException;
    static native String status(long h, String id) throws IOException;

    static synchronized void load(Path dir) throws IOException {
        if (loaded) return;
        String dev = System.getProperty("miip.native");
        if (dev != null) {
            System.load(new File(dev).getAbsolutePath());
            loaded = true;
            return;
        }
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        if (!os.contains("win") || !(arch.equals("amd64") || arch.equals("x86_64"))) {
            throw new IOException(T.t("MIIP yalnızca 64 bit Windows ve 64 bit Java ile çalışır",
                    "MIIP only supports 64-bit Windows with 64-bit Java"));
        }
        byte[] data;
        try (InputStream in = Native.class.getResourceAsStream("/miip/native/miip-win-x64.dll")) {
            if (in == null) throw new IOException("miip-win-x64.dll missing from jar");
            data = Io.readAll(in);
        }
        // Dosya adı içeriğin özetidir: farklı mod sürümleri birbirinin DLL'ini ezmez.
        Path file = dir.resolve("native").resolve("miip-" + sha256(data).substring(0, 16) + ".dll");
        if (!Files.isRegularFile(file) || !sha256(Files.readAllBytes(file)).equals(sha256(data))) {
            Io.writeAtomic(file, data);
        }
        System.load(file.toAbsolutePath().toString());
        loaded = true;
    }

    private static String sha256(byte[] data) throws IOException {
        try {
            StringBuilder sb = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
