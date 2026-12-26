package kit;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/** 이 컴퓨터 안에서만 쓰는 작은 인증 기관. 키는 켤 때마다 새로 만들고 임시 폴더에 둬요. */
public final class Tls {
    private Tls() { }
    /** 키 저장소의 비밀번호. 켤 때마다 달라요. */
    public static final String PASSWORD = UUID.randomUUID().toString();

    /** 인증 기관 하나. */
    public record Ca(Path dir) {
        /** 이름이 적힌 인증서를 내줘요. days가 음수면 이미 기한이 지난 것이에요. */
        public Path issue(String host, int days) {
            Path store = dir.resolve(host + days + ".p12"), req = dir.resolve(host + ".csr"), cert = dir.resolve(host + ".crt");
            String[] when = days > 0 ? new String[]{"-validity", "" + days} : new String[]{"-startdate", days - 1 + "d", "-validity", "1"};
            tool(store, "-genkeypair", "-alias", "it", "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=" + host);
            tool(store, "-certreq", "-alias", "it", "-file", "" + req);
            var sign = new ArrayList<>(List.of("-gencert", "-alias", "ca", "-infile", "" + req, "-outfile", "" + cert, "-ext", "SAN=dns:" + host, "-rfc")); sign.addAll(List.of(when));
            tool(dir.resolve("ca.p12"), sign.toArray(String[]::new));
            tool(store, "-importcert", "-noprompt", "-alias", "ca", "-file", "" + dir.resolve("ca.crt"));
            tool(store, "-importcert", "-noprompt", "-alias", "it", "-file", "" + cert);
            return store;
        }
        public X509Certificate root() { try { return (X509Certificate) open(dir.resolve("ca.p12")).getCertificate("ca"); } catch (Exception e) { throw new IllegalStateException(e); } }
        /** 이 인증 기관만 믿는 설정. mine이 있으면 부르는 쪽도 자기 인증서를 내요. */
        public SSLContext client(Path mine) { return context(mine, root()); }
        public SSLContext client() { return client(null); }
        public SSLContext server(Path mine) { return context(mine, root()); }
    }

    public static Ca ca(String name) {
        try {
            Path dir = Files.createTempDirectory("as-ca"); dir.toFile().deleteOnExit();
            tool(dir.resolve("ca.p12"), "-genkeypair", "-alias", "ca", "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=" + name, "-ext", "bc:c", "-validity", "30");
            tool(dir.resolve("ca.p12"), "-exportcert", "-alias", "ca", "-rfc", "-file", "" + dir.resolve("ca.crt"));
            return new Ca(dir);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static void tool(Path store, String... args) {
        var cmd = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "keytool").toString())); cmd.addAll(Arrays.asList(args));
        cmd.addAll(List.of("-keystore", store.toString(), "-storetype", "PKCS12", "-storepass:env", "AS_STORE"));
        try {
            var b = new ProcessBuilder(cmd).redirectErrorStream(true); b.environment().put("AS_STORE", PASSWORD); b.environment().remove("JAVA_TOOL_OPTIONS");
            var p = b.start(); String said = new String(p.getInputStream().readAllBytes()); if (p.waitFor() != 0) throw new IllegalStateException(said);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** nginx처럼 PEM을 읽는 프로그램에 줄 파일 셋(it.key, it.crt, ca.crt)을 새 폴더에 적어요. */
    public static Path pem(Path p12) {
        try {
            var s = open(p12); Path dir = Files.createTempDirectory("as-pem"); dir.toFile().deleteOnExit();
            Files.writeString(dir.resolve("it.key"), pem("PRIVATE KEY", s.getKey("it", PASSWORD.toCharArray()).getEncoded()));
            Files.writeString(dir.resolve("it.crt"), pem("CERTIFICATE", s.getCertificate("it").getEncoded()));
            Files.writeString(dir.resolve("ca.crt"), pem("CERTIFICATE", s.getCertificate("ca").getEncoded())); return dir;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static String pem(String what, byte[] der) {
        return "-----BEGIN " + what + "-----\n" + java.util.Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der) + "\n-----END " + what + "-----\n";
    }

    public static KeyStore open(Path p12) {
        try (InputStream in = Files.newInputStream(p12)) { var s = KeyStore.getInstance("PKCS12"); s.load(in, PASSWORD.toCharArray()); return s; } catch (Exception e) { throw new IllegalStateException(e); }
    }

    public static SSLContext context(Path mine, Certificate... trusted) {
        try {
            var keys = KeyManagerFactory.getInstance("PKIX"); if (mine != null) keys.init(open(mine), PASSWORD.toCharArray());
            var store = KeyStore.getInstance("PKCS12"); store.load(null, null); for (int i = 0; i < trusted.length; i++) store.setCertificateEntry("t" + i, trusted[i]);
            var trust = TrustManagerFactory.getInstance("PKIX"); trust.init(trusted.length == 0 ? null : store);
            var c = SSLContext.getInstance("TLS"); c.init(mine == null ? null : keys.getKeyManagers(), trust.getTrustManagers(), null); return c;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** 절대 쓰면 안 되는 설정. 무엇이 뚫리는지 보여 줄 때만 써요. */
    public static SSLContext blind() {
        try {
            var c = SSLContext.getInstance("TLS"); c.init(null, new TrustManager[]{new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] chain, String how) { }
                @Override public void checkServerTrusted(X509Certificate[] chain, String how) { }
                @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            }}, null); return c;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** 이름으로 부르면 이 컴퓨터로 가게 해요. 다른 주소를 쓰기 전에 불러야 해요. */
    public static void hosts(String... names) {
        try { Path f = Files.createTempFile("as-hosts", ""); f.toFile().deleteOnExit(); Files.writeString(f, "127.0.0.1 " + String.join(" ", names) + "\n"); System.setProperty("jdk.net.hosts.file", f.toString()); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** https로 한 번 불러요. 토큰 자리에는 표식을 넣어요. */
    public static String call(SSLContext how, boolean anyName, String url, String token) throws Exception {
        var c = (HttpsURLConnection) URI.create(url).toURL().openConnection(java.net.Proxy.NO_PROXY);
        c.setSSLSocketFactory(how.getSocketFactory()); if (anyName) c.setHostnameVerifier((h, s) -> true);
        c.setRequestProperty("Authorization", "Bearer " + token); c.setConnectTimeout(3000); c.setReadTimeout(3000);
        int status = c.getResponseCode(); var in = status < 400 ? c.getInputStream() : c.getErrorStream();
        return status + " " + (in == null ? "" : new String(in.readAllBytes()));
    }
}
