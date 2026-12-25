package ride.rewards;

/** 같은 지급을 가리키는데 내용이 달라요. 다시 보내도 낫지 않아요. */
public class ConflictingFact extends IllegalStateException {
    public ConflictingFact(String words) { super(words); }
}
