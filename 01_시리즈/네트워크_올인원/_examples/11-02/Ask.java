import java.util.*;
import javax.naming.*;
import javax.naming.directory.*;

/** java Ask.java <DNS 서버> <이름> <종류>    표준 라이브러리만으로 원하는 서버에 물어요 */
public class Ask {
    public static void main(String[] args) throws Exception {
        var env = new Hashtable<String, String>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        env.put(Context.PROVIDER_URL, "dns://" + args[0]);
        env.put("com.sun.jndi.dns.timeout.initial", "1000");   // 첫 시도에서 기다릴 ms
        env.put("com.sun.jndi.dns.timeout.retries", "2");
        var dns = new InitialDirContext(env);
        try {
            Attribute found = dns.getAttributes(args[1], new String[] {args[2]}).get(args[2]);
            System.out.println(found == null ? "이름은 있지만 " + args[2] + "는 없어요" : found);
        } catch (NamingException e) {
            System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally {
            dns.close();
        }
    }
}
