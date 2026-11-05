"""ManyLambdas.java와 ManyAnon.java를 만들어요: python3 gen.py [개수]"""
import sys
N = int(sys.argv[1]) if len(sys.argv) > 1 else 300
def write(name, desc, item):
    lines = ["import java.util.function.IntSupplier;", f"/** 11-06 ⑦ — {desc} {N}개 (gen.py로 생성) */", f"public class {name} {{",
             "    static IntSupplier[] all() {", "        return new IntSupplier[] {"]
    lines += ["            " + item(i) + "," for i in range(N)]
    lines += ["        };", "    }", "    public static void main(String[] a) {",
              "        var bean = java.lang.management.ManagementFactory.getClassLoadingMXBean();",
              "        long before = bean.getTotalLoadedClassCount(), t = System.nanoTime();",
              "        long sum = 0; for (IntSupplier s : all()) sum += s.getAsInt();",
              f'        System.out.printf("{desc} %d개: 처음 만들기 %.1f ms, 새로 로드된 클래스 %d개 (합 %d)%n", all().length, (System.nanoTime() - t) / 1e6, bean.getTotalLoadedClassCount() - before, sum);',
              "    }", "}"]
    open(f"{name}.java", "w", encoding="utf-8").write("\n".join(lines) + "\n")
write("ManyLambdas", "람다", lambda i: f"() -> {i}")
write("ManyAnon", "익명 클래스", lambda i: f"new IntSupplier() {{ public int getAsInt() {{ return {i}; }} }}")
