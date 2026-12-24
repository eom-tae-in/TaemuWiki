package gate;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import java.util.regex.Pattern;

/** 증거에서 사람을 알아볼 수 있는 것을 가려요. 같은 사람은 한 묶음 안에서 같은 별명이 돼요. */
public class Mask {
    private final byte[] salt;                          // 묶음마다 새로 뽑고 함께 저장하지 않아요
    public Mask(byte[] salt) { this.salt = salt.clone(); }

    // #region mask
    public String line(String text) {
        text = text.replaceAll("(?i)(authorization: *\\S+ +)\\S+", "$1(가림)");
        text = text.replaceAll("01\\d-?\\d{3,4}-?\\d{4}", "(전화번호)");
        return Pattern.compile("rider=(\\w+)").matcher(text)
                .replaceAll(m -> "rider=사람-" + nickname(m.group(1)));
    }
    // #endregion
    private String nickname(String rider) {
        try {
            var sha = MessageDigest.getInstance("SHA-256"); sha.update(salt);
            return HexFormat.of().formatHex(sha.digest(rider.getBytes(StandardCharsets.UTF_8)), 0, 3);
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
