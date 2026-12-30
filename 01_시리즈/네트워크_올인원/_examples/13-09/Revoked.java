import java.io.FileInputStream;
import java.net.URI;
import java.net.http.*;
import java.security.KeyStore;
import java.security.cert.*;
import java.util.*;
import javax.net.ssl.*;
import static java.security.cert.PKIXRevocationChecker.Option.*;

/** 폐기 목록까지 확인하는 손님.  java Revoked.java <루트 인증서> <주소> [soft] */
public class Revoked {
    public static void main(String[] a) throws Exception {
        var roots = KeyStore.getInstance("PKCS12");
        roots.load(null, null);
        roots.setCertificateEntry("root", CertificateFactory.getInstance("X.509").generateCertificate(new FileInputStream(a[0])));

        var check = (PKIXRevocationChecker) CertPathBuilder.getInstance("PKIX").getRevocationChecker();
        var how = EnumSet.of(ONLY_END_ENTITY, PREFER_CRLS, NO_FALLBACK);     // 서버 인증서만, CRL로만 확인해요
        if (a.length > 2) how.add(SOFT_FAIL);                                // 목록을 못 받으면 그냥 넘어가요
        check.setOptions(how);
        var rules = new PKIXBuilderParameters(roots, new X509CertSelector());
        rules.addCertPathChecker(check);

        var trust = TrustManagerFactory.getInstance("PKIX");
        trust.init(new CertPathTrustManagerParameters(rules));
        var tls = SSLContext.getInstance("TLS");
        tls.init(null, trust.getTrustManagers(), null);
        try (var client = HttpClient.newBuilder().sslContext(tls).build()) {
            var r = client.send(HttpRequest.newBuilder(URI.create(a[1])).build(), HttpResponse.BodyHandlers.ofString());
            System.out.println(r.statusCode() + " " + r.body().strip());
        } catch (SSLException e) {
            Throwable t = e; while (t.getCause() != null) t = t.getCause();
            System.out.println(t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }
}
