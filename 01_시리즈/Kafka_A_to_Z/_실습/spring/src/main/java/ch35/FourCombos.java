package ch35;

import static lab.Lab.*;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.avro.Schema;
import org.apache.avro.generic.*;
import org.apache.avro.io.*;
import tools.jackson.databind.json.JsonMapper;

/** F05: 1판과 2판의 쓰는 쪽, 읽는 쪽을 네 가지로 짝지어요. 2판은 memo를 없애고 station을 더했어요. */
public class FourCombos {
    // #region json
    record JsonV1(String eventId, String rideId, int minutes, String memo) {}
    record JsonV2(String eventId, String rideId, int minutes, String station) {
        JsonV2 { if (station == null) station = "모름"; }     // 기본값은 내 코드가 채워요
    }
    // #endregion
    static final JsonMapper JSON = JsonMapper.builder().build();

    // #region avro
    static final Schema V1 = schema("ride_v1"), V2 = schema("ride_v2");

    static byte[] write(Schema mine, GenericRecord value) throws Exception {
        var out = new ByteArrayOutputStream();
        var encoder = EncoderFactory.get().binaryEncoder(out, null);
        new GenericDatumWriter<GenericRecord>(mine).write(value, encoder);
        encoder.flush();
        return out.toByteArray();                // 칸 이름은 들어가지 않아요
    }
    static GenericRecord read(Schema writers, Schema mine, byte[] bytes)
            throws Exception {
        var decoder = DecoderFactory.get().binaryDecoder(bytes, null);
        var reader = new GenericDatumReader<GenericRecord>(writers, mine);
        return reader.read(null, decoder);
    }
    // #endregion
    static Schema schema(String name) { try (var in = FourCombos.class.getResourceAsStream("/avro/" + name + ".avsc")) { return new Schema.Parser().parse(in); } catch (Exception e) { throw new IllegalStateException(e); } }

    static byte[] avroV1() throws Exception { return write(V1, new GenericRecordBuilder(V1).set("eventId", "E1").set("rideId", "R1").set("minutes", 40).set("memo", "바퀴 소리").build()); }
    static byte[] avroV2() throws Exception { return write(V2, new GenericRecordBuilder(V2).set("eventId", "E1").set("rideId", "R1").set("minutes", 40).set("station", "시청역").build()); }
    static ch35.v1.RideReturned protoV1() { return ch35.v1.RideReturned.newBuilder().setEventId("E1").setRideId("R1").setMinutes(40).setMemo("바퀴 소리").build(); }
    static ch35.v2.RideReturned protoV2() { return ch35.v2.RideReturned.newBuilder().setEventId("E1").setRideId("R1").setMinutes(40).setStation("시청역").build(); }

    public static void main(String[] args) throws Exception {
        byte[] j1 = JSON.writeValueAsBytes(new JsonV1("E1", "R1", 40, "바퀴 소리")), j2 = JSON.writeValueAsBytes(new JsonV2("E1", "R1", 40, "시청역"));
        byte[] a1 = avroV1(), a2 = avroV2(), p1 = protoV1().toByteArray(), p2 = protoV2().toByteArray();
        say("%s%s%s%s", wide("쓴 쪽 → 읽는 쪽", 18), wide("JSON", 22), wide("Avro", 22), "Protobuf");
        say("%s%s%s%s", wide("1판 → 1판", 18), wide("memo=" + v1(j1).memo(), 22), wide("memo=" + read(V1, V1, a1).get("memo"), 22), "memo=" + ch35.v1.RideReturned.parseFrom(p1).getMemo());
        say("%s%s%s%s", wide("1판 → 2판", 18), wide("station=" + v2(j1).station(), 22), wide("station=" + read(V1, V2, a1).get("station"), 22), "station=" + quote(ch35.v2.RideReturned.parseFrom(p1).getStation()));
        say("%s%s%s%s", wide("2판 → 1판", 18), wide("memo=" + v1(j2).memo(), 22), wide("memo=" + read(V2, V1, a2).get("memo"), 22), "memo=" + quote(ch35.v1.RideReturned.parseFrom(p2).getMemo()));
        say("%s%s%s%s%n", wide("2판 → 2판", 18), wide("station=" + v2(j2).station(), 22), wide("station=" + read(V2, V2, a2).get("station"), 22), "station=" + ch35.v2.RideReturned.parseFrom(p2).getStation());

        say("한 건의 크기      %s%s%s", wide(j2.length + "바이트", 22), wide(a2.length + "바이트", 22), p2.length + "바이트");
        // #region roundtrip
        // 1판 프로그램이 2판 사건을 읽어서 그대로 다시 보내면 station이 남을까요?
        byte[] jsonAgain = JSON.writeValueAsBytes(v1(j2));
        byte[] avroAgain = write(V1, read(V2, V1, a2));
        byte[] protoAgain = ch35.v1.RideReturned.parseFrom(p2).toByteArray();
        // #endregion
        say("1판을 거친 뒤     %s%s%s", wide("station=" + v2(jsonAgain).station(), 22), wide("station=" + read(V1, V2, avroAgain).get("station"), 22), "station=" + ch35.v2.RideReturned.parseFrom(protoAgain).getStation());

        say("%n2판을 Jackson으로 읽는 1판 (모르는 칸 station이 있음)");
        say("  Jackson 3 기본값   읽힘, rideId=%s", v1(j2).rideId());
        String old; try { old = "읽힘, rideId=" + new com.fasterxml.jackson.databind.ObjectMapper().readValue(j2, JsonV1.class).rideId(); } catch (Exception e) { old = e.getClass().getSimpleName(); }
        say("  Jackson 2 기본값   %s", old);
        String blind; try { blind = "" + read(V1, V1, a2); } catch (Exception e) { blind = e.getClass().getSimpleName(); }
        say("%nAvro 2판의 바이트를 1판이 썼다고 믿고 읽으면%n  %s", blind);
    }
    static JsonV1 v1(byte[] b) { return JSON.readValue(b, JsonV1.class); }
    static JsonV2 v2(byte[] b) { return JSON.readValue(b, JsonV2.class); }
    static String quote(String s) { return s.isEmpty() ? "\"\"(빈 글자)" : s; }
}
