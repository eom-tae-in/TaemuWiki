package ch06.misplaced.db;

public interface ReturnsDao {
    boolean closeOnce(String rental, long at);
}
