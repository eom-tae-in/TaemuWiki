import java.security.KeyStore;
import java.util.Arrays;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;

public class Quiz {
    public static void main(String[] args) throws Exception {
        SSLContext d = SSLContext.getDefault();
        System.out.println(String.join(",", d.getDefaultSSLParameters().getProtocols()) + " " + KeyStore.getDefaultType());

        SSLSocket s = (SSLSocket) d.getSocketFactory().createSocket();
        System.out.println(s.getSSLParameters().getEndpointIdentificationAlgorithm() + " " + s.getUseClientMode());

        SSLContext t12 = SSLContext.getInstance("TLSv1.2");
        t12.init(null, null, null);
        System.out.println(String.join(",", t12.getDefaultSSLParameters().getProtocols()) + " "
                + Arrays.asList(d.getSupportedSSLParameters().getProtocols()).contains("TLSv1.1"));
    }
}
