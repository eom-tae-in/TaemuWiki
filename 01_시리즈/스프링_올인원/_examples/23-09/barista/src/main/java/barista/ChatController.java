package barista;

import barista.Barista.Reply;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/chats")
class ChatController {
    private final ChatRooms rooms;
    private final Barista barista;

    ChatController(ChatRooms rooms, Barista barista) {
        this.rooms = rooms;
        this.barista = barista;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Room open(@AuthenticationPrincipal Jwt login) {
        return new Room(rooms.open(login.getSubject()));
    }

    @PostMapping(path = "/{roomId}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<ServerSentEvent<Reply>> say(@AuthenticationPrincipal Jwt login, @PathVariable String roomId, @Valid @RequestBody Message message) {
        rooms.mustOwn(login.getSubject(), roomId);
        return withHeartbeat(barista.answer(Long.parseLong(login.getSubject()), login.getTokenValue(), roomId, message.text())
                .map(reply -> ServerSentEvent.<Reply>builder(reply).event(reply.getClass().getSimpleName().toLowerCase()).build()));
    }

    /** 모델이 생각하느라 조용한 동안에도 2초마다 신호를 보내요. 길목의 누구도 "죽었나?" 하고 끊지 않게요. */
    private static Flux<ServerSentEvent<Reply>> withHeartbeat(Flux<ServerSentEvent<Reply>> replies) {
        Flux<ServerSentEvent<Reply>> beats = Flux.interval(Duration.ZERO, Duration.ofSeconds(2)).onBackpressureDrop()
                .map(i -> ServerSentEvent.<Reply>builder().comment("beat").build());
        return replies.publish(shared -> Flux.merge(shared, beats.takeUntilOther(shared.ignoreElements())));
    }

    @DeleteMapping("/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@AuthenticationPrincipal Jwt login, @PathVariable String roomId) {
        rooms.mustOwn(login.getSubject(), roomId);
        rooms.close(roomId);
    }

    record Room(String id) {
    }

    record Message(@NotBlank @Size(max = 500) String text) {
    }
}
