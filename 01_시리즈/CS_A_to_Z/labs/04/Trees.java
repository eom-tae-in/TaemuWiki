import java.util.*;

/** 균형을 잡지 않는 트리와 잡는 트리의 높이를 비교해요. */
public class Trees {
    static final class Node {
        final int key; Node left, right; int height = 1;
        Node(int key) { this.key = key; }
    }
    static int h(Node n) { return n == null ? 0 : n.height; }
    static Node fix(Node n) { n.height = 1 + Math.max(h(n.left), h(n.right)); return n; }

    static int rotations;

    // region rotate
    /** y의 왼쪽 자식 x를 위로 올려요. 가운데 부분(x.right)만 주인이 바뀌어요. */
    static Node rotateRight(Node y) {
        Node x = y.left;
        y.left = x.right;      // x보다 크고 y보다 작은 것들
        x.right = y;
        rotations++;
        fix(y);
        return fix(x);         // 이제 x가 이 자리의 주인이에요
    }
    // endregion
    static Node rotateLeft(Node x) {
        Node y = x.right;
        x.right = y.left;
        y.left = x;
        rotations++;
        fix(x);
        return fix(y);
    }

    static Node insertBalanced(Node n, int key) {
        if (n == null) return new Node(key);
        if (key < n.key) n.left = insertBalanced(n.left, key); else n.right = insertBalanced(n.right, key);
        fix(n);
        int diff = h(n.left) - h(n.right);
        if (diff > 1) {                                  // 왼쪽이 두 칸 더 깊어졌어요
            if (h(n.left.left) < h(n.left.right)) n.left = rotateLeft(n.left);
            return rotateRight(n);
        }
        if (diff < -1) {
            if (h(n.right.right) < h(n.right.left)) n.right = rotateRight(n.right);
            return rotateLeft(n);
        }
        return n;
    }

    // 균형을 안 잡아요. 깊어질 수 있어 반복문으로 써요
    static int plainHeight(int[] keys) {
        Node root = new Node(keys[0]); int max = 1;
        for (int i = 1; i < keys.length; i++) {
            Node cur = root; int depth = 1;
            while (true) {
                depth++;
                if (keys[i] < cur.key) { if (cur.left == null) { cur.left = new Node(keys[i]); break; } cur = cur.left; }
                else { if (cur.right == null) { cur.right = new Node(keys[i]); break; } cur = cur.right; }
            }
            max = Math.max(max, depth);
        }
        return max;
    }

    static String shape(Node n) {
        if (n == null) return ".";
        if (n.left == null && n.right == null) return "" + n.key;
        return n.key + "(" + shape(n.left) + " " + shape(n.right) + ")";
    }

    public static void main(String[] args) {
        System.out.println("[1] 3, 2, 1을 차례로 넣기. 표기는 부모(왼쪽 오른쪽)");
        Node chain = new Node(3); chain.left = new Node(2); chain.left.left = new Node(1);
        System.out.println("  회전 전: " + shape(chain));
        System.out.println("  회전 후: " + shape(rotateRight(chain)));

        System.out.println("\n[2] 넣는 순서에 따른 높이");
        System.out.printf("  %-10s %14s %14s %14s %12s%n", "개수", "정렬된 순서", "섞은 순서", "균형 트리(AVL)", "AVL 회전 수");
        for (int n : new int[]{15, 1_000, 20_000}) {
            int[] sorted = new int[n]; Arrays.setAll(sorted, i -> i);
            List<Integer> list = new ArrayList<>(); for (int k : sorted) list.add(k);
            Collections.shuffle(list, new Random(7));
            int[] shuffled = list.stream().mapToInt(Integer::intValue).toArray();
            rotations = 0;
            Node root = null; for (int k : sorted) root = insertBalanced(root, k);
            System.out.printf("  %,-10d %,14d %,17d %,17d %,14d%n", n, plainHeight(sorted), plainHeight(shuffled), root.height, rotations);
        }

        System.out.println("\n[3] TreeMap으로 범위 묻기. 대여 시각이 09:00 이상 12:00 미만인 것");
        TreeMap<java.time.LocalTime, String> byTime = new TreeMap<>();
        for (String s : new String[]{"08:55 R1", "09:00 R2", "10:20 R3", "11:59 R4", "12:00 R5"})
            byTime.put(java.time.LocalTime.parse(s.substring(0, 5)), s.substring(6));
        System.out.println("  " + byTime.subMap(java.time.LocalTime.of(9, 0), java.time.LocalTime.of(12, 0)));
    }
}
