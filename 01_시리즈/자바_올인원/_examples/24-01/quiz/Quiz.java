import java.security.*;

@SuppressWarnings("removal")
public class Quiz {
    public static void main(String[] args) throws Exception {
        System.out.println(System.getSecurityManager() + " " + String.class.getProtectionDomain().getCodeSource());
        try { System.setSecurityManager(new SecurityManager()); } catch (UnsupportedOperationException e) { System.out.print("UOE "); }
        String r = AccessController.doPrivileged((PrivilegedAction<String>) () -> "run");
        try { AccessController.checkPermission(new RuntimePermission("exitVM")); System.out.println(r + " ok"); }
        catch (AccessControlException e) { System.out.println(r + " " + (e instanceof SecurityException)); }
        try { String.class.getDeclaredField("value").setAccessible(true); System.out.println("open"); }
        catch (RuntimeException e) { System.out.println(e.getClass().getSimpleName()); }
    }
}
