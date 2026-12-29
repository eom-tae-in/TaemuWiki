package pebble.bike;

import pebble.auth.Rider;

// #region command
/** 승인 요청 하나예요. 키가 같으면 같은 요청이고, 달라질 수 있는 업무 입력은 자전거 번호뿐이에요. */
public record ApproveCommand(Rider rider, String tenantId, String bikeId, String key) {}
// #endregion
