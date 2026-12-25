package ch06.port.app;

/** 4. 규칙 쪽이 자기에게 필요한 약속을 가져요. */
public class CloseReturn {
    private final Returns returns;

    public CloseReturn(Returns returns) { this.returns = returns; }

    public boolean close(String rental, long at) { return returns.closeOnce(rental, at); }
}
