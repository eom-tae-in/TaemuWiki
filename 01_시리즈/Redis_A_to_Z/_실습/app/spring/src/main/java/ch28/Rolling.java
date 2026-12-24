package ch28;

import org.springframework.data.redis.serializer.*;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.nio.charset.StandardCharsets;

import static lab.Lab.*;

/** 배포하는 동안에는 옛 서버와 새 서버가 같은 캐시를 함께 읽어요. 서로 읽을 수 있나요? */
public class Rolling {
    record Old(int version, String state) { }
    record Added(int version, String state, Integer battery) { }        // 칸 하나를 더함
    record AddedInt(int version, String state, int battery) { }          // 비어 있을 수 없는 숫자로 더함
    record Renamed(int version, String status) { }                       // 이름을 바꿈

    static <T> String read(Class<T> as, String json) { return told(() -> new JacksonJsonRedisSerializer<>(as).deserialize(json.getBytes(StandardCharsets.UTF_8))); }

    public static void main(String[] args) {
        String old = new String(new JacksonJsonRedisSerializer<>(Old.class).serialize(new Old(8, "HELD")), StandardCharsets.UTF_8);
        String next = new String(new JacksonJsonRedisSerializer<>(Added.class).serialize(new Added(8, "HELD", 90)), StandardCharsets.UTF_8);
        say("옛 서버가 쓴 값  %s", old);
        say("새 서버가 쓴 값  %s", next);
        say("새 값을 옛 서버가 읽기:            %s", read(Old.class, next));
        say("옛값을 새 서버가 읽기(Integer):    %s", read(Added.class, old));
        say("옛값을 새 서버가 읽기(int):        %s", read(AddedInt.class, old));
        say("이름을 바꾼 새 서버가 옛값 읽기:   %s", read(Renamed.class, old));

        var any = BasicPolymorphicTypeValidator.builder().allowIfSubType("ch28.").build();
        var generic = GenericJacksonJsonRedisSerializer.builder().enableDefaultTyping(any).build();
        String withClass = new String(generic.serialize(new BikeView(8, "HELD")), StandardCharsets.UTF_8);
        say("클래스 이름을 함께 쓴 값  %s", withClass);
        String moved = withClass.replace("ch28.BikeView", "ch28.old.BikeView");
        say("클래스를 다른 패키지로 옮긴 뒤 읽기: %s", told(() -> generic.deserialize(moved.getBytes(StandardCharsets.UTF_8))));
        byte[] jdk = RedisSerializer.java().serialize(new BikeView(8, "HELD"));
        String broken = new String(jdk, StandardCharsets.ISO_8859_1).replace("ch28.BikeView", "ch28.BikeCard");
        say("자바 직렬화 값의 클래스 이름이 바뀌면: %s", told(() -> RedisSerializer.java().deserialize(broken.getBytes(StandardCharsets.ISO_8859_1))));
    }
}
