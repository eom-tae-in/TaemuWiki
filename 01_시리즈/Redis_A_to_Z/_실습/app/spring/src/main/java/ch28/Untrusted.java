package ch28;

import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import static lab.Lab.*;

/** 값 안에 적힌 클래스 이름을 그대로 믿으면, 값을 쓴 사람이 우리 서버에서 만들 객체를 골라요. */
public class Untrusted {
    /** 만들어지기만 해도 일을 하는 클래스. 여기서는 표시만 남겨요. */
    public static class RunsWhenMade {
        static boolean made;
        public RunsWhenMade() { made = true; }
        public String name;
    }

    public static void main(String[] args) {
        byte[] planted = "{\"@class\":\"ch28.Untrusted$RunsWhenMade\",\"name\":\"누가 심은 값\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        // #region allow
        var trusting = GenericJacksonJsonRedisSerializer.builder()
                .enableUnsafeDefaultTyping().build();            // 적힌 대로 만들어요
        var only = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType(BikeView.class).build();         // 허락한 종류만
        var careful = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(only).build();
        // #endregion
        String a = told(() -> trusting.deserialize(planted).getClass().getSimpleName());
        say("적힌 대로 만들면:   %s, 생성자가 돌았나: %s", a, RunsWhenMade.made);
        RunsWhenMade.made = false;
        String b = told(() -> careful.deserialize(planted));
        say("허락한 종류만:      %s, 생성자가 돌았나: %s", b, RunsWhenMade.made);
        check(!RunsWhenMade.made, "막혔어요");
    }
}
