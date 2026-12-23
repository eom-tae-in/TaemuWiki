package demo;

import org.slf4j.*;
import org.slf4j.bridge.SLF4JBridgeHandler;

// JUL → SLF4J 브리지와 SLF4J → JUL 바인딩을 함께 두면
public class Loop {
    public static void main(String[] a) {
        SLF4JBridgeHandler.removeHandlersForRootLogger();
        SLF4JBridgeHandler.install();
        try { LoggerFactory.getLogger("x").info("안녕"); System.out.println("찍힘"); }
        catch (StackOverflowError e) {
            System.out.println("StackOverflowError — 되풀이되는 부분:");
            java.util.Arrays.stream(e.getStackTrace()).map(f -> f.getClassName() + "." + f.getMethodName()).distinct().limit(12).forEach(s -> System.out.println("    " + s));
        }
    }
}
