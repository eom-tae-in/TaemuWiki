package ch34;

/** 반납 사건. 받는 쪽이 쓰는 칸만 적었어요. */
public record RideReturned(String eventId, String tenantId, String rideId,
                           String bikeId, int bikeVersion) {}
