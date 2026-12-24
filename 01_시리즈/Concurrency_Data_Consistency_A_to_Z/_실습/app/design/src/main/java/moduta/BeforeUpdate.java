package moduta;

import java.lang.reflect.*;
import java.sql.Connection;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.*;

/** 시험에서만 끼우는 부품: 자전거를 바꾸는 UPDATE가 나가기 직전에 세워요. JDBC든 JPA든 같은 자리예요. */
@Configuration
class BeforeUpdate {
    static volatile Runnable then = () -> { };

    @Bean static BeanPostProcessor watch() {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean, String name) {
                if (!(bean instanceof DataSource real)) return bean;
                return proxy(DataSource.class, real, (m, a, out) -> out instanceof Connection c ? proxy(Connection.class, c, (m2, a2, o2) -> {
                    if (m2.getName().equals("prepareStatement") && ((String) a2[0]).strip().toLowerCase().startsWith("update bike ")) then.run();
                    return o2;
                }) : out);
            }
        };
    }
    interface After { Object see(Method m, Object[] args, Object out); }
    @SuppressWarnings("unchecked") static <T> T proxy(Class<T> type, T real, After after) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (p, m, a) -> {
            try { return after.see(m, a, m.invoke(real, a)); } catch (InvocationTargetException e) { throw e.getCause(); }
        });
    }
    /** n개가 모두 쓰기 직전까지 오면 함께 보내요. 다른 쪽이 못 오면 ms만 기다리고 혼자 가요. */
    static Runnable meet(int n, long ms) {
        var gate = new CyclicBarrier(n);
        return () -> { try { gate.await(ms, TimeUnit.MILLISECONDS); } catch (TimeoutException | BrokenBarrierException alone) { gate.reset(); } catch (InterruptedException e) { throw new IllegalStateException(e); } };
    }
    /** 딱 한 번만 끼어들어요. */
    static Runnable once(Runnable what) { var left = new java.util.concurrent.atomic.AtomicBoolean(true); return () -> { if (left.getAndSet(false)) what.run(); }; }
}
