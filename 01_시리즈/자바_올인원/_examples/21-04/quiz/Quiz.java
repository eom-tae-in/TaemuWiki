import org.junit.platform.engine.UniqueId;

// 실행: java -cp "junit-platform-engine-1.8.2.jar:junit-platform-commons-1.8.2.jar" Quiz.java
public class Quiz {
    public static void main(String[] args) {
        UniqueId id = UniqueId.parse("[engine:junit-jupiter]/[class:shop.OrderTest]/[nested-class:Paid]/[method:refund()]");
        System.out.println(id.getEngineId().get() + " " + id.getSegments().size() + " " + id.getLastSegment().getType() + "=" + id.getLastSegment().getValue());

        UniqueId cls = UniqueId.forEngine("junit-jupiter").append("class", "shop.OrderTest");
        System.out.println(id.hasPrefix(cls) + " " + cls.hasPrefix(id));

        UniqueId second = cls.append("test-template", "total(int)").append("test-template-invocation", "#2");
        System.out.println(second);
        System.out.println(second.removeLastSegment().equals(cls.append("test-template", "total(int)")));
    }
}
