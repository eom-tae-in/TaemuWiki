import java.lang.annotation.*;

public class Quiz {
    @Inherited @Retention(RetentionPolicy.RUNTIME) @interface Tag { String value(); }
    @Retention(RetentionPolicy.RUNTIME) @Repeatable(Roles.class) @interface Role { String value(); }
    @Retention(RetentionPolicy.RUNTIME) @interface Roles { Role[] value(); }

    @Tag("base") @Role("a") @Role("b") static class Base { @Tag("m") public void run() {} }
    static class Child extends Base { @Override public void run() {} }

    public static void main(String[] args) throws Exception {
        Tag t = Child.class.getAnnotation(Tag.class);
        System.out.println((t == null ? null : t.value()) + " "
                + Child.class.getDeclaredAnnotation(Tag.class) + " "
                + Base.class.getAnnotation(Role.class) + " "
                + Base.class.getAnnotationsByType(Role.class).length + " "
                + Child.class.getAnnotationsByType(Role.class).length + " "
                + Child.class.getMethod("run").getAnnotation(Tag.class));
    }
}
