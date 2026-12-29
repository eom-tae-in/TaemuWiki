import java.util.*;
import java.util.function.*;

/** 함수가 바깥 변수를 기억하는 방법이에요. */
public class Closure {
    // region code
    static IntSupplier counter() {
        int[] count = {0};                    // 배열의 참조는 안 바뀌고, 안의 값만 바뀌어요
        return () -> ++count[0];
    }

    public static void main(String[] args) {
        IntSupplier a = counter(), b = counter();
        System.out.println("a: " + a.getAsInt() + " " + a.getAsInt() + " " + a.getAsInt() + ",  b: " + b.getAsInt());

        var prints = new ArrayList<Supplier<String>>();
        for (String id : List.of("B17", "B18", "B19")) prints.add(() -> id);   // 돌 때마다 새 id
        for (var p : prints) System.out.print(p.get() + " ");
        System.out.println();
    }
    // endregion
}
