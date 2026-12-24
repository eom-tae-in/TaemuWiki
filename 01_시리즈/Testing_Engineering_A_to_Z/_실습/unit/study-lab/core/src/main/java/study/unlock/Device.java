package study.unlock;

import java.util.concurrent.TimeoutException;

// #region device
/** 자물쇠 장치에게 할 수 있는 일은 둘뿐이에요. 장치 안에서 정말 열렸는지는 여기로 알 수 없어요. */
public interface Device {
    void send(String command) throws TimeoutException;     // 응답이 없으면 TimeoutException
    Result lookup(String command);                         // 그 명령의 결과를 물어요
}
// #endregion
