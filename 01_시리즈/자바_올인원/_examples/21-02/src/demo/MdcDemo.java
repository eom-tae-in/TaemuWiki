package demo;

import org.slf4j.MDC;
import org.slf4j.helpers.BasicMDCAdapter;
import org.slf4j.spi.MDCAdapter;
import java.util.*;
import java.util.concurrent.*;

// MDC: 스레드에 붙여 두는 "이 요청의 꼬리표"
public class MdcDemo {
    public static void main(String[] a) throws Exception {
        System.out.println("바인딩의 MDC 구현: " + MDC.getMDCAdapter().getClass().getSimpleName());
        MDC.put("req", "A");
        System.out.println("MDC.put 뒤 MDC.get(\"req\") = " + MDC.get("req"));

        // 대부분의 구현(Logback 등)과 같은 '스레드별 지도'를 SLF4J의 BasicMDCAdapter로 직접 실험
        MDCAdapter mdc = new BasicMDCAdapter();
        ExecutorService pool = Executors.newFixedThreadPool(1);
        for (String req : List.of("A", "B", "C")) {
            mdc.put("req", req);                                           // 요청 스레드(main)에서 꼬리표
            String seen = pool.submit(() -> mdc.get("req")).get();         // 풀 스레드에서 읽기
            System.out.printf("요청 %s → 풀 스레드가 본 꼬리표 %s%n", req, seen);
        }
        System.out.println("── 꼬리표를 복사해 넘기는 감싸기");
        for (String req : List.of("D", "E")) {
            mdc.put("req", req);
            Map<String, String> ctx = mdc.getCopyOfContextMap();
            String seen = pool.submit(() -> {
                Map<String, String> old = mdc.getCopyOfContextMap();
                mdc.setContextMap(ctx);
                try { return mdc.get("req"); }
                finally { if (old == null) mdc.clear(); else mdc.setContextMap(old); }
            }).get();
            System.out.printf("요청 %s → 풀 스레드가 본 꼬리표 %s%n", req, seen);
        }
        pool.shutdown();

        // JDK 25: ScopedValue — 범위가 끝나면 사라지는 꼬리표
        ScopedValue<String> REQ = ScopedValue.newInstance();
        ScopedValue.where(REQ, "F").run(() -> System.out.println("ScopedValue 범위 안: " + REQ.get()));
        System.out.println("ScopedValue 범위 밖: isBound=" + REQ.isBound());
        ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor();
        ScopedValue.where(REQ, "G").run(() -> {
            try { System.out.println("범위 안에서 띄운 가상 스레드: isBound=" + vt.submit(REQ::isBound).get()); }
            catch (Exception e) { throw new RuntimeException(e); }
        });
        vt.close();
    }
}
