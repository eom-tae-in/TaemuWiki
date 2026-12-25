package reward;

public class Rewards {
    public String wallet(String area) { return common.AreaId.check(area) + ":U1"; }
    public String receipt() { return common.Money.won(200); }
}
