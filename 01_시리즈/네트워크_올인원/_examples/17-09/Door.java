import java.net.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import jdk.net.ExtendedSocketOptions;

/** 파일로 된 문을 열고, 누가 들어왔는지 커널에게 물어봐요.  Door.java 권한 */
class Door {
    public static void main(String[] args) throws Exception {
        Path file = Path.of("/tmp/shop.sock");
        try (var door = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
            door.bind(UnixDomainSocketAddress.of(file));
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString(args[0]));
            System.out.println("문을 열었어요: " + file + " " + args[0]);
            while (true) try (var guest = door.accept()) {
                var who = guest.getOption(ExtendedSocketOptions.SO_PEERCRED);
                System.out.println("들어온 사람: " + who.user() + " (" + who.group() + ")");
            }
        }
    }
}
