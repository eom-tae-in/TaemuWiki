package bike.race;

import bike.approval.BikeRepository;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.lang.reflect.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static java.util.concurrent.TimeUnit.SECONDS;

/** 두 작업자가 저장소의 한 메서드를 마친 자리에서 만나게 해요. 제품 코드는 손대지 않아요. */
public class Meeting {
    public interface Stop { void here() throws Exception; }
    private static volatile String method = "";
    private static volatile Stop stop = () -> {};

    /** method를 마칠 때마다 stop을 해요. */
    public static void after(String name, Stop what) { method = name; stop = what; }
    public static void none() { after("", () -> {}); }

    // #region meet
    /** 처음 온 둘만 서로 기다려요. 진 쪽이 다시 읽을 때는 그냥 지나가요. */
    public static void bothAfter(String name) {
        var barrier = new CyclicBarrier(2);
        var turn = new AtomicInteger();
        after(name, () -> {
            if (turn.getAndIncrement() < 2) barrier.await(5, SECONDS);
        });
    }
    // #endregion

    // #region wrap
    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {
        @Bean static BeanPostProcessor meetingPoint() {
            return new BeanPostProcessor() {
                @Override public Object postProcessAfterInitialization(Object bean, String name) {
                    return bean instanceof BikeRepository real ? wrap(real) : bean;
                }
            };
        }
    }
    private static Object wrap(BikeRepository real) {
        InvocationHandler then = (proxy, m, args) -> {
            Object result;
            try { result = m.invoke(real, args); }
            catch (InvocationTargetException e) { throw e.getCause(); }
            if (m.getName().equals(method)) stop.here();            // 여기서 만나요
            return result;
        };
        return Proxy.newProxyInstance(real.getClass().getClassLoader(), new Class<?>[]{BikeRepository.class}, then);
    }
    // #endregion
}
