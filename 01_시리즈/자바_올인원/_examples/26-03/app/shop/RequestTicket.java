package shop;

import mini.Annotations.Component;
import mini.Annotations.Prototype;

@Component
@Prototype
public class RequestTicket {
    private static int next;
    public final int no = ++next;
}
