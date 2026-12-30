import java.io.*;

/** 같은 파일을 한 바이트씩 읽어요. 그냥 읽을 때와, 버퍼를 끼울 때를 견줘요.  Sip.java 파일 plain|buffered */
class Sip {
    public static void main(String[] args) throws Exception {
        InputStream in = new FileInputStream(args[0]);
        if (args[1].equals("buffered")) in = new BufferedInputStream(in);
        long bytes = 0, start = System.nanoTime();
        while (in.read() != -1) bytes++;
        System.out.printf("%s: %,d바이트, %,dms%n", args[1], bytes, (System.nanoTime() - start) / 1_000_000);
        in.close();
    }
}
