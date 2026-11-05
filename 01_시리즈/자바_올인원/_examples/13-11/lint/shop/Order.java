package shop;

public class Order {
    private final String id;

    public Order(String id) {
        validate();                 // 하위 클래스가 재정의할 수 있는 메서드 호출
        OrderRegistry.add(this);    // this를 밖으로 전달
        this.id = id;
    }

    protected void validate() { }

    public String id() { return id; }
}
