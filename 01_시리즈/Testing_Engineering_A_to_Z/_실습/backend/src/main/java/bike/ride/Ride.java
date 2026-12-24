package bike.ride;

/** 대여 한 건. 시각은 1970년부터 센 초이고, 반납을 아직 모르면 returnedAt이 null이에요. */
public record Ride(String tenantId, String rideId, String approvalId, String riderId, String bikeId, int heldVersion, long startedAt, Long returnedAt) {}
