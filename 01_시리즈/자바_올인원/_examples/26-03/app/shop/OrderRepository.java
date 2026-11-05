package shop;

public interface OrderRepository {
    void save(String who, int total);
    int count();
}
