package ch08;

import lab.Lab;

import static lab.Lab.*;

/** 문자열이 키와 한 덩어리(embstr)로 담기는 가장 긴 길이를 재요. 키의 길이와 유효기간에 따라 달라요. */
public class EmbedLimit {
    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            say("키 길이   유효기간 없음   유효기간 있음");
            for (int k : new int[]{5, 11, 22, 30}) {
                String key = "k".repeat(k);
                int[] longest = new int[2];
                for (int ttl = 0; ttl < 2; ttl++) {
                    // #region limit
                    int len = 1;
                    while (true) {
                        redis.set(key, "v".repeat(len));
                        if (ttl == 1) redis.expire(key, 1000);
                        if (!redis.objectEncoding(key).equals("embstr")) break;
                        len++;
                    }
                    // #endregion
                    longest[ttl] = len - 1;
                }
                say("%5d %10d바이트 %10d바이트", k, longest[0], longest[1]);
            }
        }
    }
}
