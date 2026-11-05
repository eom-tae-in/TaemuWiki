import java.math.BigInteger;

/** BigInteger: 넘치지 않는 정수 */
public class BigInts {
    public static void main(String[] args) {
        BigInteger f = BigInteger.ONE;
        for (int i = 2; i <= 100; i++) f = f.multiply(BigInteger.valueOf(i));
        System.out.println("① 100! = " + f.toString().substring(0, 20) + "… (" + f.toString().length() + "자리, " + f.bitLength() + "비트)");
        System.out.println("② long 20! = " + factorialLong(20) + ", long 21! = " + factorialLong(21) + "  ← 넘침");
        System.out.println("③ 2^100 = " + BigInteger.TWO.pow(100) + ", sqrt(2^100) = " + BigInteger.TWO.pow(100).sqrt());

        // ④ 작은 RSA: 암호화·복호화는 modPow
        BigInteger p = BigInteger.valueOf(61), q = BigInteger.valueOf(53);
        BigInteger n = p.multiply(q), phi = p.subtract(BigInteger.ONE).multiply(q.subtract(BigInteger.ONE));
        BigInteger e = BigInteger.valueOf(17), dKey = e.modInverse(phi);
        BigInteger msg = BigInteger.valueOf(65), enc = msg.modPow(e, n), dec = enc.modPow(dKey, n);
        System.out.println("④ RSA n=" + n + " e=" + e + " d=" + dKey + " : 65 → " + enc + " → " + dec);
        System.out.println("⑤ 2^127-1 소수? " + BigInteger.TWO.pow(127).subtract(BigInteger.ONE).isProbablePrime(50)
                + ", 다음 소수(10^18 이후) = " + BigInteger.TEN.pow(18).nextProbablePrime());
        try { BigInteger.TEN.pow(30).longValueExact(); }
        catch (ArithmeticException ex) { System.out.println("⑥ 10^30.longValueExact() → " + ex.getMessage() + ", longValue() = " + BigInteger.TEN.pow(30).longValue()); }
    }
    static long factorialLong(int n) { long r = 1; for (int i = 2; i <= n; i++) r *= i; return r; }
}
