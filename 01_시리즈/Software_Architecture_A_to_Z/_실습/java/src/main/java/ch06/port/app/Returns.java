package ch06.port.app;

/** 처음 닫은 사람에게만 true. 어떻게 저장하는지는 몰라요. */
public interface Returns {
    boolean closeOnce(String rental, long at);
}
