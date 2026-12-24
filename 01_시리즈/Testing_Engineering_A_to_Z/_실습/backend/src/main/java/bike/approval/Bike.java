package bike.approval;

import jakarta.persistence.*;

@Entity
@Table(name = "bike")
public class Bike {
    public enum State { AVAILABLE, HELD }

    @EmbeddedId private BikeId id;
    @Enumerated(EnumType.STRING) @Column(name = "bike_state") private State state;
    @Column(name = "version_no") private int version;

    protected Bike() {}
    public Bike(BikeId id, State state, int version) { this.id = id; this.state = state; this.version = version; }

    public BikeId id() { return id; }
    public State state() { return state; }
    public int version() { return version; }
    public void changeState(State next) { this.state = next; }
}
