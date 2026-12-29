package modutta;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.*;

/** 검사가 정말 잡는지도 시험해요. 일부러 어긴 앱(sample)을 넣어 봐요. */
class BrokenWallsTest {
    @Test void 어기면_잡아요() {
        var broken = ApplicationModules.of(sample.SampleApp.class,
            new com.tngtech.archunit.core.importer.ImportOption.OnlyIncludeTests());     // 시험 폴더의 클래스를 읽게 해요
        assertThatThrownBy(broken::verify).isInstanceOfSatisfying(Violations.class, v -> v.getMessages().forEach(m -> System.out.println("- " + m.strip())));
    }
}
