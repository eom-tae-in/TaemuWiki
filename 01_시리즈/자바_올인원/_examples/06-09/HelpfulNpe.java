/** 도움말 NPE(JDK 14, 15부터 기본): 무엇이 null이었는지 알려 줘요. -g 여부에 따라 변수 이름이 달라져요 */
public class HelpfulNpe {
    static class Order { Customer customer; }
    static class Customer { Address address; }
    static class Address { String city; }

    static String cityOf(Order order) { return order.customer.address.city.trim(); }
    static int firstLen(String[] names) { return names[1].length(); }

    public static void main(String[] args) {
        Order o = new Order(); o.customer = new Customer();
        try { cityOf(o); } catch (NullPointerException e) { System.out.println("① " + e.getMessage()); }
        try { firstLen(new String[] {"a", null}); } catch (NullPointerException e) { System.out.println("② " + e.getMessage()); }
        Integer boxed = null;
        try { int x = boxed; } catch (NullPointerException e) { System.out.println("③ " + e.getMessage()); }
    }
}
