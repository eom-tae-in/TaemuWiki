package bike.approval;

/** 사용자에게 주는 답. id와 version은 승인됐을 때만 있어요. */
public record Answer(int status, String id, Integer version, String why) {
    static Answer created(String id, int version) { return new Answer(201, id, version, null); }
    static Answer no(int status, String why) { return new Answer(status, null, null, why); }
    @Override public String toString() { return id == null ? status + " " + why : status + " " + id + " 버전 " + version; }
}
