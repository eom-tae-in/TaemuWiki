// @Deprecated: since와 forRemoval (JDK 9+)
public class Api {
    /** @deprecated {@link #newWay()}를 쓰세요 */
    @Deprecated(since = "2.0")
    public static void oldWay() {}

    /** @deprecated 3.0에서 삭제 예정 */
    @Deprecated(since = "2.5", forRemoval = true)
    public static void doomed() {}

    public static void newWay() {}
}
