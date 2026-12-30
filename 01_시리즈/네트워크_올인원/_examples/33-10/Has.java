import java.net.http.HttpClient;
import java.util.*;
import javax.net.ssl.SSLContext;

/** 이 JDK에 무엇이 들어 있나 */
class Has {
    public static void main(String[] a) throws Exception {
        var groups = SSLContext.getDefault().getDefaultSSLParameters().getNamedGroups();
        System.out.printf("JDK %-9s HTTP/3 %s   양자 대비 TLS %s%n", Runtime.version().toString().split("\\+")[0], Arrays.toString(HttpClient.Version.values()).contains("HTTP_3") ? "있음" : "없음", groups != null && Arrays.asList(groups).contains("X25519MLKEM768") ? "기본으로 켜짐" : "없음");
    }
}
