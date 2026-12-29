/** 지역마다 달라지는 것을 한곳에 모은 약속이에요. */
public interface RentalPolicy {
    String check(int active, int hour);
    int fee(int minutes);
    String notice();
}
