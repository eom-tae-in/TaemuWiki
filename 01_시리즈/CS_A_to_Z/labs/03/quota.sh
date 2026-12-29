#!/bin/bash
# CPU 한도 안에서 스레드 4개가 바쁘게 돌 때 얼마나 멈추는지 cgroup의 기록으로 본다.
cat > /tmp/Spin.java <<'J'
public class Spin {
    public static void main(String[] a) throws Exception {
        for (int i = 0; i < 4; i++) Thread.ofPlatform().daemon().start(() -> { while (true) Thread.onSpinWait(); });
        long worst = 0, prev = System.nanoTime(), end = prev + 5_000_000_000L;
        while (prev < end) { long now = System.nanoTime(); worst = Math.max(worst, now - prev); prev = now; }
        System.out.printf("한 스레드가 겪은 가장 긴 멈춤: %.0fms%n", worst / 1e6);
    }
}
J
java -XX:ActiveProcessorCount=4 /tmp/Spin.java
F=/sys/fs/cgroup/cpu.stat; [ -f $F ] || F=/sys/fs/cgroup/cpu/cpu.stat
awk '/^nr_periods/{p=$2} /^nr_throttled/{t=$2} END{printf "100ms 구간 %d개 중 %d개에서 한도를 다 써서 멈춤\n", p, t}' $F
