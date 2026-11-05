package forgot;

import api.Greeter;
import java.util.ServiceLoader;

public class Main {
    public static void main(String[] args) {
        try { System.out.println("   " + ServiceLoader.load(Greeter.class).findFirst()); }
        catch (Throwable e) { System.out.println("   " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
    }
}
