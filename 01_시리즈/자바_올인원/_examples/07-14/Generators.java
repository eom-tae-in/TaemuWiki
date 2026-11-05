import java.security.SecureRandom;
import java.util.*;
import java.util.random.*;

/** JDK 17의 RandomGenerator와 SecureRandom */
public class Generators {
    public static void main(String[] args) throws Exception {
        RandomGenerator g = RandomGenerator.getDefault();
        System.out.println("① 기본 알고리즘: " + g.getClass().getSimpleName() + ", nextInt(1, 7) 주사위 5번: "
                + g.ints(5, 1, 7).boxed().toList());

        System.out.println("② 쓸 수 있는 알고리즘:");
        RandomGeneratorFactory.all()
                .sorted(Comparator.comparing(RandomGeneratorFactory::name))
                .forEach(f -> System.out.printf("   %-22s 상태 %4d비트  분할%s  점프%s  난수성: %s%n", f.name(), f.stateBits(),
                        f.isSplittable() ? "O" : "-", f.isJumpable() ? "O" : "-", f.isStochastic() ? "OS 엔트로피" : "알고리즘"));

        RandomGenerator lx = RandomGenerator.of("L64X128MixRandom");
        System.out.println("③ L64X128MixRandom: " + lx.nextLong());

        SecureRandom sr = new SecureRandom();
        byte[] token = new byte[16];
        sr.nextBytes(token);
        System.out.println("④ SecureRandom 기본 알고리즘: " + sr.getAlgorithm() + " (" + sr.getProvider().getName() + ")");
        System.out.println("   16바이트 토큰(Base64 URL): " + Base64.getUrlEncoder().withoutPadding().encodeToString(token));
        System.out.println("   strong 알고리즘: " + SecureRandom.getInstanceStrong().getAlgorithm());
    }
}
