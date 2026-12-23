package cafe.notification;

import java.util.UUID;

/** 손님에게 실제로 알리는 일. 문자나 푸시 회사로 바꿔 끼워요. */
public interface Notifier {
    /** 같은 key로 두 번 부르면 받는 쪽이 한 번만 보내 줘야 해요. */
    void send(UUID key, Long memberId, String message);
}
