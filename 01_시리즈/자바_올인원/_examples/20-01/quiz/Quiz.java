import java.io.*;
import java.util.jar.*;

public class Quiz {
    public static void main(String[] args) throws IOException {
        String[] texts = {
            "Manifest-Version: 1.0\nMain-Class: app.Main",
            "Manifest-Version: 1.0\nMain-Class: app.Main\n",
            "Manifest-Version: 1.0\nMain-Class: app.Main\n\nName: app/\nSealed: true\n",
            "Manifest-Version: 1.0\nClass-Path: a.jar b.j\n ar  c.jar\n",
        };
        for (String t : texts) {
            Manifest m = new Manifest(new ByteArrayInputStream(t.getBytes()));
            Attributes main = m.getMainAttributes();
            System.out.println(main.getValue("Main-Class") + " | " + main.getValue("Class-Path") + " | " + m.getEntries().keySet());
        }
    }
}
