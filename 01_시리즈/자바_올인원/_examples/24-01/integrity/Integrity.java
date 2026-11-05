import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.security.*;

/** JDK 25에서 Security Manager가 사라진 자리와 '기본으로 무결성'(integrity by default) 경고를 확인해요. ModelLab이 옵션을 바꿔 가며 띄워요. */
@SuppressWarnings("removal")
public class Integrity {
    public static void main(String[] args) throws Throwable {
        switch (args[0]) {
            case "sm" -> {
                System.out.println("    System.getSecurityManager() = " + System.getSecurityManager());
                try { System.setSecurityManager(new SecurityManager()); System.out.println("    setSecurityManager 성공?"); }
                catch (Throwable e) { System.out.println("    System.setSecurityManager(...) → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
                System.out.println("    AccessController.doPrivileged(...) → " + AccessController.doPrivileged((PrivilegedAction<String>) () -> "그냥 실행됨"));
                try { AccessController.checkPermission(new java.io.FilePermission("/etc/passwd", "read")); System.out.println("    AccessController.checkPermission(FilePermission) → 통과"); }
                catch (Throwable e) { System.out.println("    AccessController.checkPermission(FilePermission) → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
                try { System.out.println("    Policy.getPolicy() → " + Policy.getPolicy().getClass().getName()); }
                catch (Throwable e) { System.out.println("    Policy.getPolicy() → " + e.getClass().getSimpleName()); }
            }
            case "ffm" -> {
                Linker linker = Linker.nativeLinker();
                MethodHandle strlen = linker.downcallHandle(linker.defaultLookup().find("strlen").orElseThrow(), FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
                try (Arena a = Arena.ofConfined()) { System.out.println("    C 함수 strlen(\"보안\") = " + (long) strlen.invokeExact(a.allocateFrom("보안")) + "바이트"); }
            }
            case "unsafe" -> {
                Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                f.setAccessible(true);
                sun.misc.Unsafe u = (sun.misc.Unsafe) f.get(null);
                long addr = u.allocateMemory(8);
                u.putLong(addr, 42);
                System.out.println("    Unsafe로 힙 밖에 쓰고 읽은 값 = " + u.getLong(addr));
                u.freeMemory(addr);
            }
            case "deep" -> {
                try { String.class.getDeclaredField("value").setAccessible(true); System.out.println("    String.value 열기 성공"); }
                catch (Exception e) { System.out.println("    String.value.setAccessible(true) → " + e.getClass().getSimpleName()); }
            }
            default -> throw new IllegalArgumentException(args[0]);
        }
    }
}
