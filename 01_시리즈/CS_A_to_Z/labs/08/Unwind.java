/** 예외가 던져지면 호출 스택이 어떤 순서로 접히는지 봐요. */
public class Unwind {
    // region code
    record Resource(String name) implements AutoCloseable {
        Resource { System.out.println("  열기 " + name); }
        public void close() { System.out.println("  닫기 " + name); throw new IllegalStateException(name + " 닫기 실패"); }
    }

    static void approve() {
        try (var connection = new Resource("연결"); var statement = new Resource("문장")) {
            System.out.println("  승인하다가 문제가 생김");
            throw new RuntimeException("자전거 갱신 실패");
        } finally {
            System.out.println("  approve의 finally");
        }
    }
    // endregion
    static int depth;
    static void down() { depth++; down(); }

    public static void main(String[] args) {
        try { approve(); System.out.println("  이 줄은 실행되지 않아요"); }
        catch (RuntimeException e) {
            System.out.println("  main이 받은 것: " + e.getMessage());
            for (Throwable s : e.getSuppressed()) System.out.println("    덧붙은 것: " + s.getMessage());
        }
        try { down(); } catch (StackOverflowError e) { System.out.println("  끝없는 재귀: " + (depth > 1_000 ? "수천 번 이상" : depth + "번") + " 들어간 뒤 " + e.getClass().getSimpleName()); }
    }
}
