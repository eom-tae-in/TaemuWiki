package cafe.order;

public enum OrderStatus {
    ORDERED,        // 받았고, 결제를 기다려요
    PAID,           // 돈을 받았어요. 이제 만들어요
    COMPLETED,
    CANCELED
}
