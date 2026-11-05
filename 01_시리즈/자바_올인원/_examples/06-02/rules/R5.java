// 비교: Exception·Throwable과 unchecked 예외는 try 안에서 안 던져도 잡을 수 있어요 (오류 아님)
class R5 {
    void t() {
        try { System.out.println("hi"); }
        catch (IllegalStateException e) {}
        catch (Exception e) {}
    }
}
