package quality.ch33;

import java.util.Objects;

/** IDE가 만들어 준 코드까지 직접 가진 클래스예요. */
public final class Handmade {
    private final String ride;
    private final long won;
    public Handmade(String ride, long won) { this.ride = ride; this.won = won; }
    public String ride() { return ride; }
    public long won() { return won; }
    @Override public boolean equals(Object o) { return o instanceof Handmade h && ride.equals(h.ride) && won == h.won; }
    @Override public int hashCode() { return Objects.hash(ride, won); }
    @Override public String toString() { return "Handmade[ride=" + ride + ", won=" + won + "]"; }
}
