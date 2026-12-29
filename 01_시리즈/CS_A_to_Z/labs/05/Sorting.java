import java.util.*;

/** 정렬의 안정성, 비교 횟수, 그리고 정렬된 배열에서 할 수 있는 일들이에요. */
public class Sorting {
    record Rental(String id, int minutes) { @Override public String toString() { return id + "(" + minutes + ")"; } }
    static long compares;

    // region merge
    /** 병합 정렬. 반으로 나눠 각각 정렬하고 합쳐요. 같으면 왼쪽 것을 먼저 써서 안정적이에요. */
    static void mergeSort(int[] a, int[] tmp, int lo, int hi) {      // [lo, hi)
        if (hi - lo < 2) return;
        int mid = (lo + hi) >>> 1;
        mergeSort(a, tmp, lo, mid);
        mergeSort(a, tmp, mid, hi);
        int i = lo, j = mid;
        for (int k = lo; k < hi; k++) {
            boolean left = j >= hi || (i < mid && less(a[i], a[j]));
            tmp[k] = left ? a[i++] : a[j++];
        }
        System.arraycopy(tmp, lo, a, lo, hi - lo);
    }
    // endregion
    static boolean less(int x, int y) { compares++; return x <= y; }

    // region quick
    /** 퀵 정렬. 기준값보다 작은 것을 왼쪽으로 모으고 양쪽을 다시 정렬해요. 추가 배열이 필요 없어요. */
    // [lo, hi)
    static int quickSort(int[] a, int lo, int hi, boolean randomPivot, int depth, Random r) {
        if (hi - lo < 2) return depth;
        if (randomPivot) swap(a, lo + r.nextInt(hi - lo), hi - 1);
        int pivot = a[hi - 1], cut = lo;
        for (int i = lo; i < hi - 1; i++) { compares++; if (a[i] < pivot) swap(a, i, cut++); }
        swap(a, cut, hi - 1);
        return Math.max(quickSort(a, lo, cut, randomPivot, depth + 1, r), quickSort(a, cut + 1, hi, randomPivot, depth + 1, r));
    }
    // endregion
    static void swap(int[] a, int i, int j) { int t = a[i]; a[i] = a[j]; a[j] = t; }

    static void insertionSort(int[] a) {
        for (int i = 1; i < a.length; i++)
            for (int j = i; j > 0; j--) { compares++; if (a[j - 1] <= a[j]) break; swap(a, j - 1, j); }
    }

    // region window
    /** 연속한 k분 동안의 대여 수 중 가장 큰 값. 창을 한 칸 밀 때 들어온 것을 더하고 나간 것을 빼요. */
    static int busiest(int[] perMinute, int k) {
        int sum = 0, best = 0;
        for (int i = 0; i < perMinute.length; i++) {
            sum += perMinute[i];
            if (i >= k) sum -= perMinute[i - k];
            if (i >= k - 1) best = Math.max(best, sum);
        }
        return best;
    }

    /** 앞에서부터 더한 값. [from, to)의 합은 prefix[to] - prefix[from]이에요. */
    static int[] prefix(int[] a) {
        int[] p = new int[a.length + 1];
        for (int i = 0; i < a.length; i++) p[i + 1] = p[i] + a[i];
        return p;
    }

    /** 오름차순 배열에서 합이 target인 두 자리. 양 끝에서 좁혀요. */
    static int[] pair(int[] a, int target) {
        int i = 0, j = a.length - 1;
        while (i < j) {
            int sum = a[i] + a[j];
            if (sum == target) return new int[]{i, j};
            // a[i]는 가장 큰 짝을 만나도 모자라요. 버려도 돼요
            if (sum < target) i++;
            // a[j]는 가장 작은 짝을 만나도 넘쳐요. 버려도 돼요
            else j--;
        }
        return new int[0];
    }
    // endregion

    public static void main(String[] args) {
        System.out.println("[1] 안정성. 이미 시각순인 대여를 이용 시간으로 정렬");
        List<Rental> byTime = List.of(new Rental("R1", 30), new Rental("R2", 10), new Rental("R3", 30), new Rental("R4", 10));
        List<Rental> stable = new ArrayList<>(byTime);
        stable.sort(Comparator.comparingInt(Rental::minutes));
        System.out.println("  원래            " + byTime);
        System.out.println("  안정 정렬       " + stable + "  같은 시간끼리는 원래 순서");
        Rental[] arr = byTime.toArray(new Rental[0]);
        for (int i = 0; i < arr.length; i++) { int m = i; for (int j = i + 1; j < arr.length; j++) if (arr[j].minutes() < arr[m].minutes()) m = j; Rental t = arr[i]; arr[i] = arr[m]; arr[m] = t; }
        System.out.println("  선택 정렬       " + Arrays.toString(arr) + "  R1과 R3이 뒤바뀜");

        System.out.println("\n[2] 비교 횟수 (n = 4,000)");
        int n = 4000; Random r = new Random(3);
        int[] shuffled = r.ints(n, 0, 1_000_000).toArray(), sorted = shuffled.clone(); Arrays.sort(sorted);
        System.out.printf("  %-26s %12s %12s%n", "", "섞인 입력", "정렬된 입력");
        System.out.printf("  %-24s %,12d %,16d%n", "삽입 정렬", count(shuffled, Sorting::insertionSort), count(sorted, Sorting::insertionSort));
        System.out.printf("  %-24s %,12d %,16d%n", "병합 정렬", count(shuffled, a -> mergeSort(a, new int[n], 0, n)), count(sorted, a -> mergeSort(a, new int[n], 0, n)));
        System.out.printf("  %-24s %,12d %,16d%n", "퀵 정렬, 끝을 기준값으로", count(shuffled, a -> quickSort(a, 0, n, false, 0, r)), count(sorted, a -> quickSort(a, 0, n, false, 0, r)));
        System.out.printf("  %-24s %,12d %,16d%n", "퀵 정렬, 무작위 기준값", count(shuffled, a -> quickSort(a, 0, n, true, 0, r)), count(sorted, a -> quickSort(a, 0, n, true, 0, r)));

        System.out.println("\n[3] 분마다의 대여 수");
        int[] perMinute = {3, 1, 4, 1, 5, 9, 2, 6};
        System.out.println("  " + Arrays.toString(perMinute));
        System.out.println("  연속 3분의 최대      " + busiest(perMinute, 3) + "  (5+9+2, 5번째부터)");
        int[] p = prefix(perMinute);
        System.out.println("  누적합               " + Arrays.toString(p));
        System.out.println("  2분~5분(끝 제외)의 합 " + (p[5] - p[2]) + "  = " + p[5] + " - " + p[2]);
        System.out.println("  합이 1,000인 쿠폰 두 장 " + Arrays.toString(pair(new int[]{100, 300, 400, 600, 900}, 1000)) + "번 자리");
    }

    static long count(int[] input, java.util.function.Consumer<int[]> sort) {
        int[] a = input.clone(); compares = 0; sort.accept(a);
        for (int i = 1; i < a.length; i++) if (a[i - 1] > a[i]) throw new AssertionError("정렬이 틀렸어요");
        return compares;
    }
}
