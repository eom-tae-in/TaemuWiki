public class Config {
    public static final int MAX_USERS = 10;                 // 컴파일 타임 상수 → 쓰는 쪽에 값이 복사돼요
    public static final Integer MAX_USERS_BOXED = 10;       // 상수 아님(Integer 객체) → 실행할 때 읽어요
    public static final int MAX_USERS_RUNTIME = Integer.parseInt("10");  // 상수 아님(실행해야 값이 나옴)
}
