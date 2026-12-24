package bike.ch16.cache;

import bike.approval.*;
import bike.security.SecurityConfig;
import bike.web.ApprovalController;
import org.junit.jupiter.api.*;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.*;

/** 설정이 조금씩 다른 테스트 클래스. 스프링이 몇 번 켜지는지 세요. */
class CacheTests {
    // #region base
    @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
    static abstract class Base {
        @MockitoBean ApprovalDesk desk;
        @Test void t() {}
    }
    static class A extends Base {}
    static class B extends Base {}                                              // A와 똑같아요
    // #endregion

    // #region other
    @TestPropertySource(properties = "note=1")
    static class 속성을_더함 extends Base {}

    @ActiveProfiles("test")
    static class 프로필을_바꿈 extends Base {}

    static class 대역을_하나_더 extends Base { @MockitoBean AttemptLog log; }

    @DirtiesContext                                                            // 끝나면 버려요
    static class 버리고_끝냄 extends Base {}
    // #endregion

    // #region name
    /** 바꾼 빈은 같고 필드 이름만 달라요. */
    @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
    static class 필드_이름만_다름 { @MockitoBean ApprovalDesk service; @Test void t() {} }
    // #endregion
}
