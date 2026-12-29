package pebble.bike;

/** 이미 다른 자전거에 쓴 멱등 키예요. API에서는 409 KEY_REUSED예요. */
public class KeyReusedException extends RuntimeException {
    public KeyReusedException() { super("이미 다른 요청에 쓴 키예요"); }
}
