package interop.compiled;

/** null 표시가 없는 자바 클래스 (11-09). */
public final class LooseMember {
    private final String name;

    public LooseMember(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }
}
