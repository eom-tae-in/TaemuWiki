package gate;

import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

class MaskTests {
    final Mask mask = new Mask(new byte[]{1, 2, 3});

    // #region mask
    @Test void 토큰과_전화번호가_남지_않는다() {
        String out = mask.line(
                "rider=U1 Authorization: Bearer test-U1 010-1234-5678");
        for (String secret : new String[]{"U1", "test-", "1234"})
            assertFalse(out.contains(secret), out);
    }
    @Test void 같은_사람인지는_알_수_있다() {
        assertEquals(mask.line("rider=U1"), mask.line("rider=U1"));
        assertNotEquals(mask.line("rider=U1"), mask.line("rider=U2"));
    }
    // #endregion
}
