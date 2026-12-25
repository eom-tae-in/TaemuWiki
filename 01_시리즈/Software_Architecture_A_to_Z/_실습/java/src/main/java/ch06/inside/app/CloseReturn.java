package ch06.inside.app;

import ch06.inside.db.H2Returns;

/** 1. 안에서 직접 만들어요. */
public class CloseReturn {
    private final H2Returns returns = new H2Returns("jdbc:h2:mem:inside;DB_CLOSE_DELAY=-1");

    public boolean close(String rental, long at) { return returns.closeOnce(rental, at); }
}
