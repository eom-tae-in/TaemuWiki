import java.util.logging.*;

public class Quiz {
    static Handler printer(String prefix, Level level) {
        Handler h = new Handler() {
            @Override public void publish(LogRecord r) { if (isLoggable(r)) System.out.println(prefix + r.getLoggerName() + ":" + r.getLevel() + ":" + r.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        };
        h.setLevel(level);
        return h;
    }

    public static void main(String[] args) {
        Logger root = Logger.getLogger("");
        for (Handler h : root.getHandlers()) root.removeHandler(h);
        root.addHandler(printer("", Level.ALL));

        Logger app = Logger.getLogger("app"), db = Logger.getLogger("app.db"), sql = Logger.getLogger("app.db.sql");
        app.setLevel(Level.WARNING);
        db.setLevel(Level.FINE);
        sql.fine("1");
        db.info("2");
        app.info("3");
        Logger.getLogger("app.cache").info("4");

        db.addHandler(printer("db>", Level.INFO));
        sql.fine("5");
        sql.warning("6");
        db.setUseParentHandlers(false);
        sql.severe("7");
    }
}
