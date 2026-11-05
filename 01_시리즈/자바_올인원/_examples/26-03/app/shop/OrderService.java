package shop;

import java.io.IOException;

public interface OrderService {
    int place(String who, int qty);
    void audit(String message);
    int importAll(String csv) throws IOException;
}
