public class Quiz {
    static class Heavy extends RuntimeException { }
    static class Light extends RuntimeException { Light() { super(null, null, false, false); } }   // 스택 트레이스를 안 채움

    static RuntimeException dig(int depth, boolean light) {
        return depth == 0 ? (light ? new Light() : new Heavy()) : dig(depth - 1, light);
    }

    public static void main(String[] args) {
        System.out.println(dig(10, false).getStackTrace().length + " "
                + dig(10, true).getStackTrace().length + " "
                + dig(5000, false).getStackTrace().length);
    }
}
