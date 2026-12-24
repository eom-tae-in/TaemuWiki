package moduta;

/** 커밋됐는지 아직 몰라요. 실패도 성공도 아니에요. 같은 키로 다시 물어보면 알 수 있어요. */
public class OutcomeUnknown extends RuntimeException {
    public OutcomeUnknown(Throwable cause) { super("결과를 확인하고 있어요", cause); }
}
