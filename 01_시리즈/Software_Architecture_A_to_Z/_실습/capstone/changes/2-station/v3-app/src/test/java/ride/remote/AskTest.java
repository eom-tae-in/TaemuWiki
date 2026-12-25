package ride.remote;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import ride.rental.RentalReturned;
import ride.rewards.ConflictingFact;
import tools.jackson.databind.json.JsonMapper;

/** 부탁하는 쪽의 계약 시험. 견본과 똑같은 JSON을 보내고, 견본의 답을 읽을 수 있나. */
class AskTest {
    static final JsonMapper JSON = new JsonMapper(); static final Path SAMPLES = Path.of("../contracts");

    private RewardClient.Answer ask(int status, String answer, AtomicReference<String> sent) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/returns", x -> { sent.set(new String(x.getRequestBody().readAllBytes())); x.getResponseHeaders().add("Content-Type", "application/json"); x.sendResponseHeaders(status, answer.getBytes().length); x.getResponseBody().write(answer.getBytes()); x.close(); });
        server.start();
        try { return new RewardClient("http://127.0.0.1:" + server.getAddress().getPort()).pay(new RentalReturned("A", "E1", "R1", "U1", "B17", Instant.parse("2026-05-01T00:00:00Z"), "S1"), 2); } finally { server.stop(0); }
    }
    @Test void 견본과_같은_부탁을_보내고_견본의_답을_읽어요() throws Exception {
        var sent = new AtomicReference<String>();
        var answer = ask(200, Files.readString(SAMPLES.resolve("answer-v2.json")), sent);
        assertEquals(JSON.readTree(Files.readString(SAMPLES.resolve("return-v2.json"))), JSON.readTree(sent.get()));
        assertEquals(350, answer.line().points()); assertEquals("PAID", answer.status());
    }
    @Test void 충돌은_다시_하지_않을_실패로_바꿔요() { assertThrows(ConflictingFact.class, () -> ask(409, "{\"code\":\"CONFLICTING_FACT\"}", new AtomicReference<>())); }
}
