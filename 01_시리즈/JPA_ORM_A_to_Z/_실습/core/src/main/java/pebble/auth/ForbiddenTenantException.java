package pebble.auth;

/** 쓸 수 없는 지역이에요. 그 지역에 무엇이 있는지는 메시지에 담지 않아요. API에서는 403이에요. */
public class ForbiddenTenantException extends RuntimeException {
    public ForbiddenTenantException() { super("이 지역을 사용할 권한이 없어요"); }
}
