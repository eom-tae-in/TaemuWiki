package ch35;

import static lab.Lab.*;

import ch35.proto.*;
import com.google.protobuf.Message;
import java.util.*;
import java.util.function.Function;
import org.apache.avro.*;
import org.apache.avro.generic.*;
import tools.jackson.databind.json.JsonMapper;

/** 1판을 한 가지씩 바꿔서, 옛것을 새 쪽이 읽을 때와 새것을 옛 쪽이 읽을 때를 세 형식으로 재요. */
public class Changes {
    static final JsonMapper JSON = JsonMapper.builder().build();
    record Base(String ride, int minutes, String memo) {}
    record Added(String ride, int minutes, String memo, String station) {}
    record Removed(String ride, int minutes) {}
    record Renamed(String rental, int minutes, String memo) {}
    record Widened(String ride, long minutes, String memo) {}
    record Retyped(String ride, String minutes, String memo) {}

    // #region avro
    static Schema avro(String... fields) {
        var f = SchemaBuilder.record("Ride").fields();
        for (String s : fields) f = switch (s) {
            case "minutes" -> f.requiredInt("minutes");
            case "minutes:long" -> f.requiredLong("minutes");
            case "minutes:string" -> f.requiredString("minutes");
            case "memo" -> f.name("memo").type().stringType().stringDefault("없음");
            case "station" -> f.name("station").type().stringType().stringDefault("모름");
            case "station!" -> f.requiredString("station");              // 기본값이 없어요
            default -> f.requiredString(s);
        };
        return f.endRecord();
    }
    // #endregion

    record Case(String what, Object jsonNew, Schema avroNew, Message protoNew, String check) {}

    public static void main(String[] args) throws Exception {
        var base = new Base("R1", 40, "소리"); Schema old = avro("ride", "minutes", "memo");
        var protoBase = ch35.proto.Base.newBuilder().setRide("R1").setMinutes(40).setMemo("소리").build();
        var cases = List.of(
            new Case("칸 더하기(기본값 있음)", new Added("R1", 40, "소리", "시청"), avro("ride", "minutes", "memo", "station"), ch35.proto.Added.newBuilder().setRide("R1").setMinutes(40).setMemo("소리").setStation("시청").build(), "ride"),
            new Case("칸 더하기(기본값 없음)", new Added("R1", 40, "소리", "시청"), avro("ride", "minutes", "memo", "station!"), ch35.proto.Added.newBuilder().setRide("R1").setMinutes(40).setMemo("소리").setStation("시청").build(), "ride"),
            new Case("칸 빼기(기본값 있던 memo)", new Removed("R1", 40), avro("ride", "minutes"), ch35.proto.Removed.newBuilder().setRide("R1").setMinutes(40).build(), "ride"),
            new Case("이름 바꾸기 ride → rental", new Renamed("R1", 40, "소리"), avro("rental", "minutes", "memo"), ch35.proto.Renamed.newBuilder().setRental("R1").setMinutes(40).setMemo("소리").build(), "ride"),
            new Case("넓히기 int → long", new Widened("R1", 40, "소리"), avro("ride", "minutes:long", "memo"), ch35.proto.Widened.newBuilder().setRide("R1").setMinutes(40).setMemo("소리").build(), "minutes"),
            new Case("타입 바꾸기 int → 글자", new Retyped("R1", "40", "소리"), avro("ride", "minutes:string", "memo"), ch35.proto.Retyped.newBuilder().setRide("R1").setMinutes("40").setMemo("소리").build(), "minutes"),
            new Case("단위 바꾸기 분 → 초", new Base("R1", 2400, "소리"), old, ch35.proto.Base.newBuilder().setRide("R1").setMinutes(2400).setMemo("소리").build(), "minutes"));

        say("%s%s%s%s", wide("", 28), wide("JSON", 18), wide("Avro", 18), "Protobuf");
        say("%s%s%s%s", wide("바꾼 것", 28), wide("뒤로 / 앞으로", 18), wide("뒤로 / 앞으로", 18), "뒤로 / 앞으로");
        for (var c : cases) {
            String j = json(base, c.jsonNew, c, true) + " / " + json(c.jsonNew, base, c, false);
            String a = avro(old, c.avroNew, c, true) + " / " + avro(c.avroNew, old, c, false);
            String p = proto(protoBase, c.protoNew, c, true) + " / " + proto(c.protoNew, protoBase, c, false);
            say("%s%s%s%s", wide(c.what, 28), wide(j, 18), wide(a, 18), p);
        }
        var reused = Reused.newBuilder().setRide("R1").setMinutes(40).setStation("시청역").build();
        say("%nProtobuf에서 없앤 번호 3을 station으로 다시 쓰면, 옛 쪽이 읽은 memo = %s", ch35.proto.Base.parseFrom(reused.toByteArray()).getMemo());
        say("분을 초로 바꿨을 때: 40분 대여의 점수 %d점 → %d점", points(40), points(2400));
    }
    static int points(long minutes) { return minutes <= 180 ? 200 : 0; }

    /** 읽은 값이 맞는지 봐요. 단위를 초로 바꾼 새 쪽은 40분을 2400으로 읽어야 맞아요. */
    static String judge(Case c, Object seen, boolean back) {
        String want = c.check.equals("ride") ? "R1" : back && c.what.startsWith("단위") ? "2400" : "40", got = String.valueOf(seen);
        if (got.equals(want)) return "됨"; return seen == null || got.isEmpty() || got.equals("0") ? "빈 값" : "틀림";
    }
    static String json(Object from, Object to, Case c, boolean back) {
        try {
            var o = JSON.convertValue(JSON.readValue(JSON.writeValueAsBytes(from), to.getClass()), Map.class);
            return judge(c, c.what.startsWith("이름") && back ? o.get("rental") : o.get(c.check), back);
        } catch (Exception e) { return "오류"; }
    }
    static String avro(Schema from, Schema to, Case c, boolean back) {
        try {
            var b = new GenericData.Record(from);
            for (var f : from.getFields()) b.put(f.name(), switch (f.name()) { case "minutes" -> switch (f.schema().getType()) { case INT -> (Object) (!back && c.what.startsWith("단위") ? 2400 : 40); case LONG -> 40L; default -> "40"; }; case "memo" -> "소리"; case "station" -> "시청"; default -> "R1"; });
            var o = FourCombos.read(from, to, FourCombos.write(from, b));
            return judge(c, c.what.startsWith("이름") && back ? o.get("rental") : o.get(c.check), back);
        } catch (Exception e) { return "오류"; }
    }
    static String proto(Message from, Message to, Case c, boolean back) {
        try {
            var o = to.newBuilderForType().mergeFrom(from.toByteArray()).build();
            var f = o.getDescriptorForType().findFieldByName(c.what.startsWith("이름") && back ? "rental" : c.check);
            return judge(c, o.getField(f), back);
        } catch (Exception e) { return "오류"; }
    }
}
