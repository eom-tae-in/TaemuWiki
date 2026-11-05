import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class Quiz {
    static String has(String cls) {
        try { Class.forName(cls); return "Y"; } catch (ClassNotFoundException e) { return "N"; }
    }

    @SuppressWarnings("removal")
    public static void main(String[] args) {
        System.out.println(has("java.applet.Applet") + has("org.omg.CORBA.ORB") + has("java.util.jar.Pack200") + has("java.lang.ref.Cleaner"));

        String stop;
        try { Thread.currentThread().stop(); stop = "stopped"; } catch (UnsupportedOperationException e) { stop = "UOE"; }
        System.out.println("stop:" + stop + " " + (new javax.script.ScriptEngineManager().getEngineByName("js") == null));

        System.out.println(Base64.getEncoder().encodeToString("hi".getBytes(StandardCharsets.UTF_8)) + " " + has("sun.misc.BASE64Encoder"));
    }
}
