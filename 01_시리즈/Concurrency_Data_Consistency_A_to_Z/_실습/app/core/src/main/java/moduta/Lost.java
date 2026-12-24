package moduta;

/** 이번 시도가 졌어요. 왜 졌는지는 아직 몰라요. 트랜잭션을 되돌리고 새 트랜잭션에서 이유를 찾아요. */
public class Lost extends RuntimeException {
    public Lost() { super("읽은 상태가 더는 맞지 않아요"); }
}
