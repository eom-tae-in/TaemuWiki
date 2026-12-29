import java.util.Arrays;

/** 동적 배열이 커질 때 원소를 몇 번 옮기는지 세어요. */
public class Growth {
    // region array
    static class IntList {
        int[] data = new int[4];
        int size;
        long copied;                       // 지금까지 옮긴 원소의 수
        final java.util.function.IntUnaryOperator grow;

        IntList(java.util.function.IntUnaryOperator grow) { this.grow = grow; }

        void add(int value) {
            if (size == data.length) {     // 꽉 찼으면 더 큰 배열로 이사
                data = Arrays.copyOf(data, grow.applyAsInt(data.length));
                copied += size;
            }
            data[size++] = value;
        }
    }
    // endregion

    public static void main(String[] args) {
        System.out.println("처음 용량 4, 두 배씩 늘릴 때 이사가 일어나는 순간");
        IntList trace = new IntList(c -> c * 2);
        for (int i = 1; i <= 33; i++) {
            int before = trace.data.length;
            trace.add(i);
            if (trace.data.length != before)
                System.out.printf("  %2d번째를 넣을 때 용량 %2d → %2d, %2d개를 옮김%n", i, before, trace.data.length, i - 1);
        }
        System.out.printf("%n%-14s %12s %14s %12s%n", "넣은 개수", "2배씩", "1.5배씩", "100칸씩");
        for (int n : new int[]{1_000, 10_000, 100_000, 1_000_000}) {
            IntList dbl = new IntList(c -> c * 2), half = new IntList(c -> c + (c >> 1)), plus = new IntList(c -> c + 100);
            for (int i = 0; i < n; i++) { dbl.add(i); half.add(i); plus.add(i); }
            System.out.printf("%,-14d %,12d %,14d %,15d%n", n, dbl.copied, half.copied, plus.copied);
        }
        System.out.println("(칸의 수는 옮긴 원소의 총수)");
    }
}
