package bike.unlock;

/** 자물쇠 장치에게 보내는 창구. 진짜 장치와 말하는 어댑터는 7부에서 다뤄요. */
public interface UnlockPort { void send(String commandId, String bikeNumber); }
