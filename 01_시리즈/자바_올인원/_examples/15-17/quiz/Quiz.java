import java.lang.foreign.*;

import static java.lang.foreign.ValueLayout.JAVA_INT;

public class Quiz {
    public static void main(String[] args) {
        MemorySegment kept;
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment s = arena.allocate(JAVA_INT, 4);      // int 4개
            s.setAtIndex(JAVA_INT, 3, 7);
            MemorySegment tail = s.asSlice(8);                  // 8바이트째부터 끝까지
            tail.set(JAVA_INT, 0, 5);
            System.out.print(s.byteSize() + " " + tail.byteSize() + " "
                    + s.getAtIndex(JAVA_INT, 2) + " " + s.getAtIndex(JAVA_INT, 3) + " ");
            kept = tail;
        }
        System.out.println(kept.scope().isAlive());
    }
}
