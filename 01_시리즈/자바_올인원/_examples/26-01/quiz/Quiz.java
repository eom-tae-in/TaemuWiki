import java.util.ServiceLoader;
import java.util.spi.ToolProvider;

public class Quiz {
    static boolean has(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static void main(String[] args) {
        System.out.println(ToolProvider.findFirst("javac").isPresent() + " " + ToolProvider.findFirst("jshell").isPresent() + " "
                + ModuleLayer.boot().findModule("java.desktop").isPresent() + " " + ModuleLayer.boot().findModule("javafx.base").isPresent());
        System.out.println(has("javax.annotation.processing.Processor") + " " + has("javax.annotation.PostConstruct") + " "
                + has("javax.xml.bind.JAXBContext") + " " + has("jakarta.servlet.Servlet"));
        System.out.println(new javax.script.ScriptEngineManager().getEngineFactories().size() + " "
                + ServiceLoader.load(java.sql.Driver.class).stream().count() + " " + java.sql.DriverManager.drivers().count());
    }
}
