package study.approval;

/** 승인을 저장해요. 같은 멱등 키가 이미 있으면 거절해야 해요. */
public interface ApprovalStore {
    void save(String key, String bike);
    int count(String key);

    class DuplicateKey extends RuntimeException {
        public DuplicateKey(String key) { super("이미 쓴 키예요: " + key); }
    }
}
