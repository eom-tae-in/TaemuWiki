package study.unlock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;

/** 메모리 안의 자물쇠. 어느 줄이 어떤 역할인지 옆에 적었어요. */
public class FakeDevice implements Device {
    // #region scene
    public enum Scene { ACK, LOST_KNOWN, LOST_UNKNOWN, NOT_DELIVERED }
    // #endregion

    // #region fake
    private final Scene scene;
    public final List<String> sent = new ArrayList<>();          // 스파이: 무엇을 보냈나 적어요
    public final List<String> asked = new ArrayList<>();         // 스파이: 무엇을 물었나 적어요
    public int effects;                                          // 페이크: 장치가 정말 움직인 횟수

    public FakeDevice(Scene scene) { this.scene = scene; }

    @Override public void send(String command) throws TimeoutException {
        sent.add(command);
        if (scene != Scene.NOT_DELIVERED) effects++;
        if (scene != Scene.ACK) throw new TimeoutException("응답 없음");   // 스텁: 정해 둔 답
    }

    @Override public Result lookup(String command) {
        asked.add(command);
        boolean found = scene == Scene.LOST_KNOWN && sent.contains(command);
        return found ? Result.OPENED : Result.PENDING;           // 스텁: 정해 둔 답
    }
    // #endregion
}
