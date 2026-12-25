package ch06.misplaced.app;

import ch06.misplaced.db.ReturnsDao;

/** 3. 인터페이스로 받아요. 그런데 인터페이스가 DB 쪽 꾸러미에 있어요. */
public class CloseReturn {
    private final ReturnsDao returns;

    public CloseReturn(ReturnsDao returns) { this.returns = returns; }

    public boolean close(String rental, long at) { return returns.closeOnce(rental, at); }
}
