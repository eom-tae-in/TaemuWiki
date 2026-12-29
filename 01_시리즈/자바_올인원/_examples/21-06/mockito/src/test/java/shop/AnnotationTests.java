package shop;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 애너테이션으로 목을 만들고 넣는 법. 실행은 AnnotationLab이 맡는다. */
public class AnnotationTests {
    interface PaymentGateway { String charge(String orderId, long amount); }
    interface OrderRepository { Optional<String> status(String orderId); void save(String orderId, String status); }
    interface Notifier { void send(String user, String text); }

    /** 생성자 하나로 의존성을 받는 서비스 */
    static class OrderService {
        final PaymentGateway pg; final OrderRepository repo; final Notifier notifier;
        OrderService(PaymentGateway pg, OrderRepository repo, Notifier notifier) { this.pg = pg; this.repo = repo; this.notifier = notifier; }
        String pay(String user, String id, long amount) {
            if (repo.status(id).filter("PAID"::equals).isPresent()) return "이미 결제됨";
            String tx = pg.charge(id, amount);
            repo.save(id, "PAID");
            notifier.send(user, id + " 결제 완료");
            return tx;
        }
    }

    // ── ⑫ 기본형: 확장이 @Mock을 만들고 @InjectMocks에 넣는다
    @ExtendWith(MockitoExtension.class)
    static class OrderServiceTest {
        @Mock PaymentGateway pg;
        @Mock OrderRepository repo;
        @Mock Notifier notifier;
        @InjectMocks OrderService service;
        @Captor ArgumentCaptor<String> text;

        @Test @DisplayName("결제하면 저장하고 알린다")
        void pays() {
            when(repo.status("A-17")).thenReturn(Optional.empty());
            when(pg.charge("A-17", 9_000)).thenReturn("TX-9");

            assertEquals("TX-9", service.pay("kim", "A-17", 9_000));

            verify(repo).save("A-17", "PAID");
            verify(notifier).send(eq("kim"), text.capture());
            assertTrue(text.getValue().contains("A-17"));
        }

        @Test @DisplayName("결제가 실패하면 저장도 알림도 없다")
        void fails() {
            when(repo.status("A-17")).thenReturn(Optional.empty());
            when(pg.charge(anyString(), anyLong())).thenThrow(new IllegalStateException("한도 초과"));

            assertThrows(IllegalStateException.class, () -> service.pay("kim", "A-17", 9_000));

            verify(repo, never()).save(any(), any());
            verifyNoInteractions(notifier);
        }

        @Test @DisplayName("이미 결제된 주문 — 안 쓰는 스텁을 남겨 둠")
        void unusedStub() {
            when(repo.status("A-17")).thenReturn(Optional.of("PAID"));
            when(pg.charge("A-17", 9_000)).thenReturn("TX-9");            // 이 경로에선 불리지 않는다
            assertEquals("이미 결제됨", service.pay("kim", "A-17", 9_000));
        }

        static final java.util.Set<Integer> seen = new java.util.HashSet<>();
        @RepeatedTest(value = 2, name = "목은 테스트마다 새것 {currentRepetition}/{totalRepetitions}")
        void freshMock() {
            assertTrue(seen.add(System.identityHashCode(pg)), "앞 테스트의 목이 다시 쓰임");
            assertNull(pg.charge("A-17", 9_000), "앞 테스트의 스텁이 남음");
        }
    }

    // ── ⑬ 확장을 빼먹으면 @Mock 필드는 그냥 null
    static class NoExtension {
        @Mock PaymentGateway pg;
        @InjectMocks OrderService service;
        @Test @DisplayName("@ExtendWith 없음") void t() { when(pg.charge("A-17", 9_000)).thenReturn("TX-9"); }
    }

    // ── ⑭ 의존성이 하나 늘었는데 테스트에 @Mock을 안 더함 → 생성자에 null이 들어간다
    @ExtendWith(MockitoExtension.class)
    static class MissingMock {
        @Mock PaymentGateway pg;
        @Mock OrderRepository repo;                                       // Notifier의 @Mock이 빠짐
        @InjectMocks OrderService service;
        @Test @DisplayName("Notifier의 @Mock이 빠짐") void t() {
            assertNull(service.notifier);                                 // 조용히 null
            when(repo.status("A-17")).thenReturn(Optional.empty());
            when(pg.charge("A-17", 9_000)).thenReturn("TX-9");
            service.pay("kim", "A-17", 9_000);
        }
    }
}
