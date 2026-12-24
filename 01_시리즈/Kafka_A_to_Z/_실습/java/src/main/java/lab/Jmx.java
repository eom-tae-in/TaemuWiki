package lab;

import com.sun.tools.attach.VirtualMachine;
import java.nio.file.*;
import java.util.*;
import javax.management.*;
import javax.management.remote.*;

/** 같은 컴퓨터에서 도는 브로커의 계기판(JMX)을 프로세스 번호로 열어 봐요. 네트워크에 문을 열지 않아요. */
public final class Jmx implements AutoCloseable {
    private final JMXConnector line;
    public final MBeanServerConnection at;

    public Jmx(long pid) throws Exception {
        var vm = VirtualMachine.attach(Long.toString(pid));
        try { line = JMXConnectorFactory.connect(new JMXServiceURL(vm.startLocalManagementAgent())); } finally { vm.detach(); }
        at = line.getMBeanServerConnection();
    }
    /** single/start.sh로 켠 브로커 */
    public static Jmx single() throws Exception { return new Jmx(Long.parseLong(System.getenv("BROKER_PID"))); }
    /** replicas/cluster.py로 켠 것 가운데 하나. 껐다 켜면 번호가 바뀌니 그때마다 다시 읽어요. */
    public static Jmx node(int id) throws Exception {
        String state = Files.readString(Path.of(".runtime", System.getenv("KF_NAME") + ".json"));
        String pids = state.substring(state.indexOf("\"pid\""));
        return new Jmx(Long.parseLong(pids.replaceAll("(?s)^.*?\"" + id + "\": *(\\d+).*$", "$1")));
    }

    public Object raw(String name, String what) throws Exception { return at.getAttribute(new ObjectName(name), what); }
    public double number(String name, String what) throws Exception { return ((Number) raw(name, what)).doubleValue(); }
    /** 아직 한 번도 안 쓰여서 없는 것은 0으로 봐요. */
    public double orZero(String name, String what) throws Exception { try { return number(name, what); } catch (InstanceNotFoundException none) { return 0; } }
    /** 이름의 모양에 맞는 것을 모두 찾아요. */
    public Set<ObjectName> like(String pattern) throws Exception { return new TreeSet<>(at.queryNames(new ObjectName(pattern), null)); }

    @Override public void close() throws Exception { line.close(); }
}
