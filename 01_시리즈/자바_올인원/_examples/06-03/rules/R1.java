// try 블록 안에서 선언한 변수는 catch·finally에서 안 보여요
class R1 {
    void t() {
        try { java.io.Reader r = new java.io.FileReader("x"); r.read(); }
        catch (java.io.IOException e) {}
        finally { r.close(); }
    }
}
