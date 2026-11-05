package demo;

// 네 가지 로깅 API → 브리지 → SLF4J → 바인딩 하나
public class BridgeDemo {
    public static void main(String[] a) {
        org.slf4j.bridge.SLF4JBridgeHandler.removeHandlersForRootLogger();
        org.slf4j.bridge.SLF4JBridgeHandler.install();                                    // JUL → SLF4J
        java.util.logging.Logger.getLogger("jul.legacy").info("JUL로 찍음");
        org.apache.commons.logging.LogFactory.getLog("jcl.legacy").info("JCL(commons-logging) API로 찍음");   // jcl-over-slf4j
        org.apache.log4j.Logger.getLogger("log4j1.legacy").info("Log4j 1 API로 찍음");                       // log4j-over-slf4j
        org.slf4j.LoggerFactory.getLogger("slf4j.new").info("SLF4J로 찍음");
        System.getLogger("system.logger").log(System.Logger.Level.INFO, "System.Logger로 찍음");              // → JUL → SLF4J
    }
}
