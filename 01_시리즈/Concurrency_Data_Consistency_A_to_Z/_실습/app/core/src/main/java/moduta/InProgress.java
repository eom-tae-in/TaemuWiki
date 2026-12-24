package moduta;

/** 같은 명령을 다른 요청이 처리하고 있어요. 거절도 실패도 아니에요. 같은 키로 다시 물어보면 돼요. */
public class InProgress extends RuntimeException {
    public InProgress() { super("같은 요청을 처리하고 있어요"); }
}
