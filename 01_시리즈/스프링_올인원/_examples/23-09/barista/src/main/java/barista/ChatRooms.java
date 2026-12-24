package barista;

import java.util.NoSuchElementException;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionAttributes;
import org.springframework.ai.session.SessionService;
import org.springframework.stereotype.Component;

/** 대화방. 번호는 서버가 만들고, 주인만 들어와요. */
@Component
class ChatRooms {
    private final SessionService sessions;

    ChatRooms(SessionService sessions) {
        this.sessions = sessions;
    }

    String open(String memberId) {
        return sessions.create(CreateSessionRequest.builder().metadata(SessionAttributes.PRINCIPAL_NAME, memberId).build()).id();
    }

    /** 남의 방도 "없다"고 말해요. "안 된다"고 하면 그 방이 있다는 걸 알려 주게 돼요. */
    void mustOwn(String memberId, String roomId) {
        Session room = sessions.findById(roomId);
        if (room == null || !memberId.equals(room.metadata().get(SessionAttributes.PRINCIPAL_NAME))) {
            throw new NoSuchElementException("대화방 없음: " + roomId);
        }
    }

    void close(String roomId) {
        sessions.delete(roomId);
    }
}
