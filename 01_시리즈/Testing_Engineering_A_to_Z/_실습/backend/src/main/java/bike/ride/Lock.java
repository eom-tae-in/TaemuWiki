package bike.ride;

/** 자물쇠 장치에게 말하는 창구. 여는 일과 묻는 일이 따로예요. */
public interface Lock {
    /** 장치가 확인해 준 것. 열린 시각을 모르면 아직 모르는 거예요. */
    record Told(Long openedAt) {
        static final Told UNKNOWN = new Told(null);
        boolean opened() { return openedAt != null; }
    }
    Told open(String command, String bikeId);
    Told ask(String command);
}
