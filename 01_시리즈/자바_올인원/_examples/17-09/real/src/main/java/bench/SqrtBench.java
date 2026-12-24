package bench;

import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** ⑨ 본편의 거짓말 ①②③을 진짜 JMH로. 시간을 줄이려고 반복을 짧게 잡았어요(보통은 1초 이상) */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 300, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 5, time = 300, timeUnit = TimeUnit.MILLISECONDS)
@Fork(2)
@State(Scope.Thread)
public class SqrtBench {
    static final double CONST = 42.0;
    double x = 42.0;

    @Benchmark public void baseline() { }                                   // 기준선: 아무것도 안 함
    @Benchmark public void dead() { Math.sqrt(x); }                         // ① 결과를 버림
    @Benchmark public double constant() { return Math.sqrt(CONST); }        // ② 상수 입력
    @Benchmark public double field() { return Math.sqrt(x); }               // 바르게 짠 것
    @Benchmark public double log() { return Math.log(x); }
    @Benchmark @OperationsPerInvocation(1000)
    public double loop() { double s = 0; for (int i = 0; i < 1000; i++) s += Math.sqrt(x); return s; }   // ③ 직접 짠 반복문
}
