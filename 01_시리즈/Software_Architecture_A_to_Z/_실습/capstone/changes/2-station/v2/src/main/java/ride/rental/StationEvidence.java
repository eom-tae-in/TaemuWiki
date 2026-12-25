package ride.rental;

/** 대여소를 모른 채 끝난 반납에 나중에 찾은 증거를 붙여요. */
public interface StationEvidence { void found(String tenant, String rental, String station); }
