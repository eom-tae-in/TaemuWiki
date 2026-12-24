package moduta;

/** 일시적인 이유로 끝내지 못했어요. 거절이 아니에요. 같은 키로 다시 보내면 돼요. */
public class TryAgain extends RuntimeException {
    public TryAgain(Throwable cause) { super("잠시 뒤 같은 요청을 다시 보내 주세요", cause); }
}
