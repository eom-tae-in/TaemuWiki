package bike.map;

/** 대여소의 이름과 자리. 거의 안 바뀌어요. */
public record Place(String id, String name, double lat, double lon) { }
