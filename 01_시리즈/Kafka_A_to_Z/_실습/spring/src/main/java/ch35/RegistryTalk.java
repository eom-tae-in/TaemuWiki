package ch35;

import static lab.Lab.*;

import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.util.*;
import org.apache.avro.Schema;
import org.apache.avro.generic.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 스키마 레지스트리와 HTTP로 직접 이야기해요. 전용 라이브러리가 속에서 하는 일과 같아요. */
public class RegistryTalk {
    static final String URL = Objects.requireNonNull(System.getenv("REGISTRY"), "./registry/start.sh 를 먼저 실행해요");
    static final HttpClient http = HttpClient.newHttpClient();
    static final JsonMapper JSON = JsonMapper.builder().build();

    // #region http
    static JsonNode call(String method, String path, Object body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(URL + path))
                .header("Content-Type", "application/vnd.schemaregistry.v1+json")
                .method(method, body == null ? BodyPublishers.noBody()
                        : BodyPublishers.ofString(JSON.writeValueAsString(body)))
                .build();
        return JSON.readTree(http.send(request, BodyHandlers.ofString()).body());
    }

    /** 등록하고 번호를 받아요. 규칙에 어긋나면 409와 까닭이 와요. */
    static JsonNode register(String subject, Schema schema) throws Exception {
        return call("POST", "/subjects/" + subject + "/versions",
                Map.of("schema", schema.toString()));
    }
    // #endregion

    // #region wire
    /** 값의 앞 5바이트: 표시 0 한 바이트 + 스키마 번호 네 바이트 */
    static byte[] pack(int schemaId, byte[] avro) {
        return ByteBuffer.allocate(5 + avro.length)
                .put((byte) 0).putInt(schemaId).put(avro).array();
    }
    static GenericRecord unpack(byte[] value, Schema mine) throws Exception {
        var in = ByteBuffer.wrap(value);
        if (in.get() != 0)
            throw new IllegalArgumentException("레지스트리 형식이 아니에요");
        var found = call("GET", "/schemas/ids/" + in.getInt(), null);
        var writers = new Schema.Parser().parse(found.get("schema").asString());
        var avro = new byte[in.remaining()]; in.get(avro);
        return FourCombos.read(writers, mine, avro);         // 쓴 쪽의 것과 내 것을 함께
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        var base = Changes.avro("ride", "minutes", "memo");
        var changes = new LinkedHashMap<String, Schema>();
        changes.put("칸 더하기(기본값 있음)", Changes.avro("ride", "minutes", "memo", "station"));
        changes.put("칸 더하기(기본값 없음)", Changes.avro("ride", "minutes", "memo", "station!"));
        changes.put("칸 빼기(기본값 있던 memo)", Changes.avro("ride", "minutes"));
        changes.put("칸 빼기(기본값 없던 ride)", Changes.avro("minutes", "memo"));
        changes.put("단위 바꾸기 분 → 초", base);
        var levels = List.of("BACKWARD", "FORWARD", "FULL", "NONE");
        say("%s%s%s%s%s", wide("", 28), wide("BACKWARD", 11), wide("FORWARD", 11), wide("FULL", 11), "NONE");
        int n = 0;
        for (var c : changes.entrySet()) {
            var row = new StringBuilder(wide(c.getKey(), 28));
            for (String level : levels) {
                String subject = "ride-" + n++ + "-value";
                register(subject, base);
                call("PUT", "/config/" + subject, Map.of("compatibility", level));
                row.append(wide(register(subject, c.getValue()).has("id") ? "받음" : "거절", 11));
            }
            say("%s", row.toString().stripTrailing());
        }
        var no = register("ride-4-value", Changes.avro("ride", "minutes", "memo", "station!"));
        say("%n거절의 답  %s", no.get("error_code"));
        say("  %s", no.get("message").asString().replaceAll("(?s).*(READER_FIELD\\w+)', description:'([^']*'\\w+')?.*", "$1 ($2)"));

        say("%n아무것도 안 정했을 때의 규칙  %s", call("GET", "/config", null).get("compatibilityLevel").asString());
        for (String level : List.of("BACKWARD", "BACKWARD_TRANSITIVE")) {              // 1판: 역 없음 → 2판: 역(기본값 있음) → 3판: 역(기본값 없음)
            String subject = "station-" + level; call("PUT", "/config/" + subject, Map.of("compatibility", level));
            register(subject, Changes.avro("ride", "minutes")); register(subject, Changes.avro("ride", "minutes", "station"));
            say("  %s3판을 등록하면 %s", wide(level, 21), register(subject, Changes.avro("ride", "minutes", "station!")).has("id") ? "받음(2판하고만 견줌)" : "거절(1판과도 견줌)");
        }

        String topic = topic("wire", 1);
        int id = register(topic + "-value", FourCombos.V1).get("id").asInt();
        byte[] value = pack(id, FourCombos.avroV1());
        try (var p = new KafkaProducer<>(config("bootstrap.servers", BS), new StringSerializer(), new ByteArraySerializer())) { p.send(new ProducerRecord<>(topic, "A:R1", value)).get(); }
        say("%n값의 앞 5바이트  %s (스키마 번호 %d)", HexFormat.ofDelimiter(" ").formatHex(value, 0, 5), id);
        say("1판으로 쓴 것을 2판으로 읽음  station=%s", unpack(value, FourCombos.V2).get("station"));
        say("브로커가 막나요?  아무 바이트나 보내 봄 → %s", anything(topic));
        try (var admin = admin()) { say("레지스트리가 쓰는 토픽  %s", admin.listTopics().names().get().stream().filter(t -> t.startsWith("_sch")).toList()); }
    }
    static String anything(String topic) throws Exception { try (var p = producer()) { return "저장됨, 위치 " + send(p, topic, 0, "A:R1", "스키마와 상관없는 글자").offset(); } }
}
