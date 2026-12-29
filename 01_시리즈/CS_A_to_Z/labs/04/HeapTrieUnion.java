import java.util.*;

/** 힙, 트라이, 유니온 파인드를 작은 입력으로 손추적해요. */
public class HeapTrieUnion {
    // region heap
    static int[] heap = new int[16];
    static int size;

    static void add(int v) {                       // 맨 끝에 놓고 부모보다 작으면 올려요
        int i = size++;
        heap[i] = v;
        while (i > 0 && heap[i] < heap[(i - 1) / 2]) { swap(i, (i - 1) / 2); i = (i - 1) / 2; }
    }

    // 맨 위를 빼고, 끝의 것을 올린 뒤 내려요
    static int poll() {
        int top = heap[0];
        heap[0] = heap[--size];
        int i = 0;
        while (true) {
            int left = 2 * i + 1, right = left + 1, small = i;
            if (left < size && heap[left] < heap[small]) small = left;
            if (right < size && heap[right] < heap[small]) small = right;
            if (small == i) return top;
            swap(i, small);
            i = small;
        }
    }
    // endregion
    static void swap(int a, int b) { int t = heap[a]; heap[a] = heap[b]; heap[b] = t; }
    static String now() { return Arrays.toString(Arrays.copyOf(heap, size)); }

    // region trie
    static class Trie {
        final Map<Character, Trie> next = new TreeMap<>();
        boolean end;

        void add(String word) {
            Trie t = this;
            for (char c : word.toCharArray()) t = t.next.computeIfAbsent(c, k -> new Trie());
            t.end = true;
        }

        List<String> startingWith(String prefix) {
            Trie t = this;
            for (char c : prefix.toCharArray()) { t = t.next.get(c); if (t == null) return List.of(); }
            List<String> out = new ArrayList<>();
            t.collect(new StringBuilder(prefix), out);
            return out;
        }

        private void collect(StringBuilder path, List<String> out) {
            if (end) out.add(path.toString());
            next.forEach((c, child) -> { path.append(c); child.collect(path, out); path.setLength(path.length() - 1); });
        }
    }
    // endregion

    // region union
    static int[] parent;
    static int[] count;

    static int find(int x) {
        // 가는 길에 지름길을 내요
        while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x]; }
        return x;
    }

    static boolean union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return false;                    // 이미 같은 묶음
        if (count[ra] < count[rb]) { int t = ra; ra = rb; rb = t; }
        parent[rb] = ra;                               // 작은 쪽을 큰 쪽 밑에
        count[ra] += count[rb];
        return true;
    }
    // endregion

    public static void main(String[] args) {
        System.out.println("[힙] 작은 수가 급한 작업이에요");
        for (int v : new int[]{5, 3, 8, 1}) { add(v); System.out.printf("  %d를 넣음  %s%n", v, now()); }
        while (size > 0) { int v = poll(); System.out.printf("  %d를 꺼냄  %s%n", v, now()); }

        System.out.println("\n[트라이] 대여소 이름 자동 완성");
        Trie t = new Trie();
        for (String s : List.of("시청역", "시청앞", "시민공원", "서울역")) t.add(s);
        System.out.println("  '시청' → " + t.startingWith("시청"));
        System.out.println("  '시'   → " + t.startingWith("시"));
        System.out.println("  '부산' → " + t.startingWith("부산"));

        System.out.println("\n[유니온 파인드] 대여소 0~5, 길을 하나씩 연결");
        parent = new int[]{0, 1, 2, 3, 4, 5};
        count = new int[]{1, 1, 1, 1, 1, 1};
        int groups = 6;
        for (int[] road : new int[][]{{0, 1}, {2, 3}, {1, 3}, {0, 2}, {4, 5}}) {
            boolean joined = union(road[0], road[1]);
            if (joined) groups--;
            System.out.printf("  %d-%d 연결: %s, 묶음 %d개, 부모 %s%n", road[0], road[1], joined ? "합쳐짐      " : "이미 이어져 있음", groups, Arrays.toString(parent));
        }
        System.out.println("  0에서 3으로 갈 수 있나? " + (find(0) == find(3)) + ", 0에서 5로? " + (find(0) == find(5)));
    }
}
