import java.io.*;
import java.net.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        InetAddress lo = InetAddress.getByName("127.0.0.1");
        try (ServerSocket ss = new ServerSocket(0, 50, lo);
             Socket c = new Socket(lo, ss.getLocalPort());
             Socket s = ss.accept()) {
            OutputStream out = c.getOutputStream();
            out.write(new byte[] { 0, 0, 0, 5 });
            out.write("hello world".getBytes());
            c.shutdownOutput();

            DataInputStream in = new DataInputStream(s.getInputStream());
            int len = in.readInt();
            String first = new String(in.readNBytes(len));
            String rest = new String(in.readAllBytes());
            int after = in.read();
            String more;
            try { in.readInt(); more = "읽음"; } catch (EOFException e) { more = "EOFException"; }
            System.out.println(len + " " + first + " [" + rest + "] " + after + " " + more);

            System.out.println((s.getPort() == c.getLocalPort()) + " " + (s.getLocalPort() == ss.getLocalPort()));

            s.close();
            System.out.println(c.getInputStream().read() + " " + c.isConnected() + " " + c.isClosed());
        }
    }
}
