package zt;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.util.Base64;

/**
 * Signed updates. version.txt is two lines: the version, then a signature over
 * (version + newline + jar bytes). Nothing is installed unless the signature
 * matches the public key built into this copy.
 */
final class Update {
    static final String VERSION = "1.3.0";
    static final String VERSION_URL = "https://github.com/PinkSaltDev/ZeroTelemetry/releases/latest/download/version.txt";
    static final String JAR_URL = "https://github.com/PinkSaltDev/ZeroTelemetry/releases/latest/download/ZeroTelemetry.jar";
    static final String PUBLIC_KEY = "MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAkvqSGeX+orn2MH+rTYeamOYnJR6XRx0nmkyx29Dl9T9jS0M4wTptCJLNdOLDys4NGzz/SqQcdf1vPnbhd8paJBj/K31f1vD7DTTmpU0zYOxH4o3GlLUaRdPfodxyGaD/e3z27TX3E0d5Qfz4IM6skfRAfBNFPA7DajZkBPZFY7mQoXsy49kOP09RixU3jB0/rqwNgSRxiDJNbbRIEJaesB2Pu85URgkF2wR4QUbJhNYqJ7UJ3EjBvGttncXAOWXI0XssOlYlVMpIYpjVh60celinzvEeXyy/ybulxnykuRM9//0uVLDAzuxEX4msdbCnS1LKbpqz1nKql4Gd6enyPoUokypMEts49rQnBcRGPYWP1AP7Z+P6sF5tx+O7fkAX2ZS+1ayiPwO4NuFxvheIvzOsm8hnIn7ZQXClwg8+TBp4po+N/TVZ4m7RKsj6GmsLPmqj7nwosJSsNklvG64io8AIzw9D8S48mFciEtFl5XlPmQwf1RN7Cswh239XbGELAgMBAAE=";

    static final class Release {
        final String version; final byte[] signature;
        Release(String version, byte[] signature) { this.version = version; this.signature = signature; }
    }

    static boolean configured() {
        return VERSION_URL.startsWith("https://") && JAR_URL.startsWith("https://") && !PUBLIC_KEY.isEmpty();
    }

    static boolean newer(String a, String b) {
        // "1.2.3-dev" is older than the 1.2.3 release.
        boolean devA = a.indexOf('-') >= 0, devB = b.indexOf('-') >= 0;
        String[] x = a.split("-", 2)[0].split("\\."), y = b.split("-", 2)[0].split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int m = i < x.length ? Integer.parseInt(x[i]) : 0, n = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (m != n) return m > n;
        }
        return devB && !devA;
    }

    static Release parse(String text) throws IOException {
        String[] line = text.trim().split("\\s+");
        if (line.length != 2 || !line[0].matches("\\d{1,4}(\\.\\d{1,4}){0,3}"))
            throw new IOException("version.txt is not in the expected format.");
        return new Release(line[0], Base64.getDecoder().decode(line[1]));
    }

    /** The newer release, or null if this copy is current. */
    static Release check() throws Exception {
        Release r = parse(new String(fetch(new URL(VERSION_URL), 4096), StandardCharsets.UTF_8));
        return newer(r.version, VERSION) ? r : null;
    }

    static boolean verify(Release r, byte[] jar, String publicKey) throws Exception {
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initVerify(KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(Base64.getDecoder().decode(publicKey.trim()))));
        s.update((r.version + "\n").getBytes(StandardCharsets.UTF_8));
        s.update(jar);
        return s.verify(r.signature);
    }

    /** Downloads, verifies, then lets the new version install itself. */
    static void apply(Release r) throws Exception {
        byte[] jar = fetch(new URL(JAR_URL), 20 * 1024 * 1024);
        if (!verify(r, jar, PUBLIC_KEY))
            throw new IOException("The download's signature does not match. Nothing was installed.");
        Installer.home().mkdirs();
        Path file = Files.createTempFile(Installer.home().toPath(), "update-", ".jar");
        try {
            Files.write(file, jar);
            String java = new File(System.getProperty("java.home"), "bin/java").getPath();
            Process p = new ProcessBuilder(java, "-Duser.home=" + System.getProperty("user.home"),
                    "-jar", file.toString(), "--install").inheritIO().start();
            if (p.waitFor() != 0) throw new IOException("The new version could not install itself.");
        } finally {
            try { Files.deleteIfExists(file); } catch (IOException stillOpen) { file.toFile().deleteOnExit(); }
        }
    }

    static byte[] fetch(URL url, int limit) throws IOException {
        URLConnection c = url.openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) >= 0; ) {
                out.write(buffer, 0, n);
                if (out.size() > limit) throw new IOException("Download is larger than expected.");
            }
            return out.toByteArray();
        }
    }

    // ---- publisher tools ----

    static void keygen(Path folder) throws Exception {
        Path secret = folder.resolve("private.key"), open = folder.resolve("public.key");
        if (Files.exists(secret)) throw new IOException("private.key already exists here. Not overwriting it.");
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(3072);
        KeyPair pair = g.generateKeyPair();
        Files.write(secret, Base64.getEncoder().encode(pair.getPrivate().getEncoded()));
        Files.write(open, Base64.getEncoder().encode(pair.getPublic().getEncoded()));
    }

    static void sign(Path jar, String version, Path privateKey, Path out) throws Exception {
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(
                Base64.getDecoder().decode(new String(Files.readAllBytes(privateKey), StandardCharsets.UTF_8).trim()))));
        s.update((version + "\n").getBytes(StandardCharsets.UTF_8));
        s.update(Files.readAllBytes(jar));
        Files.write(out, (version + "\n" + Base64.getEncoder().encodeToString(s.sign()) + "\n")
                .getBytes(StandardCharsets.UTF_8));
    }
}
