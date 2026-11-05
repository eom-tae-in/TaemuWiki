import java.nio.file.*; import java.util.function.*;
public class E5_Checked { Function<Path, String> read = p -> Files.readString(p); }
