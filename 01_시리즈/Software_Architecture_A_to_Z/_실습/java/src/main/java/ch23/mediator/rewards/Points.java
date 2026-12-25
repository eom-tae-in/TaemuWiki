package ch23.mediator.rewards;

public class Points {
    public Runnable outage = () -> { };
    public int pay(String id, java.time.Instant at) { outage.run(); return ch23.Policy.points(at); }
}
