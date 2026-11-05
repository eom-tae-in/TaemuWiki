import java.lang.management.ManagementFactory;
import java.util.*;
import javax.management.*;

public class Quiz {
    public interface CounterMBean {
        long getCount();
        boolean isEnabled();
        void setEnabled(boolean on);
        void setLimit(int limit);
        String getName(int index);
        void reset();
    }
    public static class Counter implements CounterMBean {
        public long getCount() { return 0; }
        public boolean isEnabled() { return true; }
        public void setEnabled(boolean on) { }
        public void setLimit(int limit) { }
        public String getName(int index) { return ""; }
        public void reset() { }
    }
    public static class Wrong implements CounterMBean {
        public long getCount() { return 0; }
        public boolean isEnabled() { return true; }
        public void setEnabled(boolean on) { }
        public void setLimit(int limit) { }
        public String getName(int index) { return ""; }
        public void reset() { }
    }

    public static void main(String[] args) throws Exception {
        MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
        ObjectName n = new ObjectName("quiz:type=Counter");
        mbs.registerMBean(new Counter(), n);
        MBeanInfo info = mbs.getMBeanInfo(n);
        List<String> attrs = new ArrayList<>();
        for (MBeanAttributeInfo a : info.getAttributes()) attrs.add(a.getName() + ":" + (a.isReadable() ? "r" : "") + (a.isWritable() ? "w" : ""));
        List<String> ops = new ArrayList<>();
        for (MBeanOperationInfo o : info.getOperations()) ops.add(o.getName());
        Collections.sort(attrs);
        Collections.sort(ops);
        System.out.println(attrs + " " + ops);
        try {
            mbs.registerMBean(new Wrong(), new ObjectName("quiz:type=Wrong"));
            System.out.println("registered");
        } catch (NotCompliantMBeanException e) {
            System.out.println(e.getClass().getSimpleName());
        }
    }
}
