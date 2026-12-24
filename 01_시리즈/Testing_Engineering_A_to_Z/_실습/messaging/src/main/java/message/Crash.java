package message;

/** 고른 자리에서 프로세스를 정말 끝내요. finally도, 종료 훅도 돌지 않아요. */
public interface Crash {
    void at(String place);

    static Crash none() { return place -> {}; }

    // #region halt
    static Crash halt(String chosen) {
        return place -> {
            if (!place.equals(chosen)) return;
            System.out.println("여기서 죽음: " + place);
            System.out.flush();
            Runtime.getRuntime().halt(137);
        };
    }
    // #endregion
}
