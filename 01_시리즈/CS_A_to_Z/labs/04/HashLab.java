import java.util.*;

/** 해시 테이블을 직접 만들어 충돌과 이사를 눈으로 봐요. */
public class HashLab {
    // region table
    static class Table {
        record Entry(String key, int value) {}
        List<Entry>[] buckets;
        int size, compared, moved;
        final java.util.function.ToIntFunction<String> hash;

        Table(int capacity, java.util.function.ToIntFunction<String> hash) {
            this.buckets = newBuckets(capacity);
            this.hash = hash;
        }

        int indexOf(String key, int capacity) {
            int h = hash.applyAsInt(key);
            h ^= h >>> 16;                      // 윗자리의 정보를 아랫자리에 섞어요
            return h & (capacity - 1);          // 용량이 2의 거듭제곱이라 나머지와 같아요
        }

        void put(String key, int value) {
            List<Entry> bucket = buckets[indexOf(key, buckets.length)];
            for (int i = 0; i < bucket.size(); i++) {
                if (bucket.get(i).key().equals(key)) { bucket.set(i, new Entry(key, value)); return; }
            }
            bucket.add(new Entry(key, value));
            if (++size > buckets.length * 0.75) resize();
        }

        Integer get(String key) {
            for (Entry e : buckets[indexOf(key, buckets.length)]) {
                compared++;                     // equals를 부른 횟수
                if (e.key().equals(key)) return e.value();
            }
            return null;
        }

        void resize() {
            List<Entry>[] bigger = newBuckets(buckets.length * 2);
            for (List<Entry> bucket : buckets)
                for (Entry e : bucket) { bigger[indexOf(e.key(), bigger.length)].add(e); moved++; }
            buckets = bigger;
        }
        // endregion

        @SuppressWarnings("unchecked")
        static List<Entry>[] newBuckets(int n) {
            List<Entry>[] b = new List[n];
            Arrays.setAll(b, i -> new ArrayList<>(2));
            return b;
        }
    }

    static final class MutableKey {
        String region, id;
        MutableKey(String region, String id) { this.region = region; this.id = id; }
        @Override public boolean equals(Object o) { return o instanceof MutableKey k && k.region.equals(region) && k.id.equals(id); }
        @Override public int hashCode() { return Objects.hash(region, id); }
    }
    static final class NoHashCode {
        final String id;
        NoHashCode(String id) { this.id = id; }
        @Override public boolean equals(Object o) { return o instanceof NoHashCode k && k.id.equals(id); }
    }
    record BikeKey(String region, String id) {}

    public static void main(String[] args) {
        System.out.println("[1] 자전거 5대를 칸 8개에 넣기");
        Table small = new Table(8, String::hashCode);
        for (int i = 15; i <= 19; i++) {
            String key = "B" + i;
            small.put(key, i);
            System.out.printf("  %s  hashCode=%d  칸 %d%n", key, key.hashCode(), small.indexOf(key, 8));
        }

        System.out.println("\n[2] 100,000개를 넣고 모두 찾기");
        report("String.hashCode", new Table(16, String::hashCode), 100_000);
        report("길이만 보는 나쁜 해시", new Table(16, String::length), 10_000);

        System.out.println("\n[3] 같은 해시값을 가진 다른 글자");
        System.out.println("  \"Aa\".hashCode() = " + "Aa".hashCode() + ", \"BB\".hashCode() = " + "BB".hashCode() + ", equals = " + "Aa".equals("BB"));

        // region keys
        System.out.println("\n[4] 넣은 뒤에 키를 바꾸면");
        Map<MutableKey, String> map = new HashMap<>();
        MutableKey key = new MutableKey("A", "B17");
        map.put(key, "AVAILABLE");
        System.out.println("  바꾸기 전 찾기: " + map.get(key));
        key.region = "B";
        System.out.println("  바꾼 뒤 같은 객체로 찾기: " + map.get(key)
                + ", 원래 값으로 찾기: " + map.get(new MutableKey("A", "B17")) + ", 크기: " + map.size());

        System.out.println("\n[5] equals만 고치고 hashCode를 안 고치면");
        Set<NoHashCode> set = new HashSet<>();
        set.add(new NoHashCode("B17"));
        System.out.println("  equals = " + new NoHashCode("B17").equals(new NoHashCode("B17"))
                + ", contains = " + set.contains(new NoHashCode("B17")));
        Set<BikeKey> bikes = new HashSet<>(Set.of(new BikeKey("A", "B17")));
        System.out.println("  record를 키로 쓰면 contains = " + bikes.contains(new BikeKey("A", "B17")));
        // endregion
    }

    static void report(String name, Table t, int n) {
        for (int i = 0; i < n; i++) t.put("ST-%06d".formatted(i), i);
        int moved = t.moved;
        long start = System.nanoTime();
        for (int i = 0; i < n; i++) if (t.get("ST-%06d".formatted(i)) != i) throw new AssertionError();
        long ms = (System.nanoTime() - start) / 1_000_000;
        int longest = 0, empty = 0;
        for (List<?> b : t.buckets) { longest = Math.max(longest, b.size()); if (b.isEmpty()) empty++; }
        System.out.printf("  %-14s  개수 %,d, 칸 %,d, 가장 붐비는 칸 %,d개, 이사로 옮김 %,d번, 한 번 찾을 때 비교 %.2f번%n",
                name, n, t.buckets.length, longest, moved, (double) t.compared / n);
    }
}
