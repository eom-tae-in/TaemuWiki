public class Quiz {
    public static void main(String[] args) throws Exception {
        byte[] b = Quiz.class.getResourceAsStream("Quiz.class").readAllBytes();
        int magic = ((b[0] & 0xFF) << 24) | ((b[1] & 0xFF) << 16) | ((b[2] & 0xFF) << 8) | (b[3] & 0xFF);
        int major = ((b[6] & 0xFF) << 8) | (b[7] & 0xFF);
        System.out.println(Integer.toHexString(magic) + " " + major + " " + (major - 44) + " "
                + Runtime.version().feature() + " " + System.getProperty("java.vm.specification.version"));
    }
}
