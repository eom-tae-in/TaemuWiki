package ch17.app;

import java.time.Instant;

//#region usecase
public final class CloseRental implements ReturnRental {
    private final Rentals rentals;

    public CloseRental(Rentals rentals) { this.rentals = rentals; }

    @Override
    public Outcome close(String tenant, String rentalId, Instant at) {
        if (rentals.closeIfOpen(tenant, rentalId, at)) return Outcome.CLOSED;
        var old = rentals.find(tenant, rentalId);
        if (old.isEmpty()) return Outcome.NOT_FOUND;
        boolean same = old.get().closedAt().equals(at);
        return same ? Outcome.SAME : Outcome.CONFLICT;
    }
}
//#endregion
