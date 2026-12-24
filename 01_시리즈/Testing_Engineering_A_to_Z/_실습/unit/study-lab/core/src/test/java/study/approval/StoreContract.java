package study.approval;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// #region contract
public abstract class StoreContract {
    protected abstract ApprovalStore store() throws Exception;

    @Test void 같은_키를_두_번_저장하면_거절하고_한_건만_남긴다() throws Exception {
        ApprovalStore store = store();
        store.save("K1", "B17");

        assertThrows(ApprovalStore.DuplicateKey.class, () -> store.save("K1", "B42"));
        assertEquals(1, store.count("K1"));
    }
}
// #endregion
