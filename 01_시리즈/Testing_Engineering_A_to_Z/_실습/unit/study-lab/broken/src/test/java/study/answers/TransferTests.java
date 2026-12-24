package study.answers;

import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 연습문제 13. -Dtransfer=right, twice(두 번 송금), amount(수수료를 안 뺌), reread(조회를 한 번 더) */
class TransferTests {
    interface Orders { long paid(String order); }
    interface Bank { void transfer(String account, long won); }

    static String refund(Orders orders, Bank bank) {
        String mode = System.getProperty("transfer", "right");
        long won = orders.paid("O1") - 500;
        if (mode.equals("reread")) won = orders.paid("O1") - 500;
        if (mode.equals("amount")) won += 500;
        bank.transfer("A", won);
        if (mode.equals("twice")) bank.transfer("A", won);
        return "DONE";
    }

    final Orders orders = mock(Orders.class);
    final Bank bank = mock(Bank.class);
    @BeforeEach void paid() { when(orders.paid("O1")).thenReturn(3500L); }

    @Test void a() { assertEquals("DONE", refund(orders, bank)); }
    @Test void b() { refund(orders, bank); verify(bank).transfer(anyString(), anyLong()); }
    @Test void c() { refund(orders, bank); verify(bank, atLeastOnce()).transfer("A", 3000L); }
    @Test void d() { refund(orders, bank); verify(bank).transfer("A", 3000L); }
    @Test void e() { refund(orders, bank); verify(orders).paid("O1"); verify(bank).transfer("A", 3000L); }
}
