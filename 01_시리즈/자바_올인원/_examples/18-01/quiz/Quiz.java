import java.util.spi.ToolProvider;

public class Quiz {
    public static void main(String[] args) {
        StringBuilder sb = new StringBuilder();
        for (String name : new String[] { "javac", "jar", "jcmd", "jstack", "jlink", "jps" })
            sb.append(name).append('=').append(ToolProvider.findFirst(name).isPresent() ? "O" : "X").append(' ');
        System.out.println(sb.toString().trim());
    }
}
