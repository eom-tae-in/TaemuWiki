package shop;

import java.util.ArrayList;
import java.util.List;

public final class OrderRegistry {
    static final List<Order> ALL = new ArrayList<>();
    static void add(Order o) { ALL.add(o); }
}
