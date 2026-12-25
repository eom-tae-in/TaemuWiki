package ch06.injected.app;

import ch06.injected.db.H2Returns;

/** 2. 밖에서 받아요. 그런데 받는 타입이 H2예요. */
public class CloseReturn {
    private final H2Returns returns;

    public CloseReturn(H2Returns returns) { this.returns = returns; }

    public boolean close(String rental, long at) { return returns.closeOnce(rental, at); }
}
