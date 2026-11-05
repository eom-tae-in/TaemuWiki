package app;

import api.Greeter;
import java.util.ServiceLoader;

public class Main {
    public static void main(String[] args) {
        for (ServiceLoader.Provider<Greeter> p : ServiceLoader.load(Greeter.class).stream().toList()) {
            System.out.println("   공급자 " + p.type().getName() + " · 모듈 " + p.type().getModule().getName()
                    + " · 패키지 열림(exports)? " + p.type().getModule().isExported(p.type().getPackageName()));
            System.out.println("     → " + p.get().greet("민수"));
        }
    }
}
