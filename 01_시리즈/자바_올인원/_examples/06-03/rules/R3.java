// try가 반드시 return하면 그 뒤 코드는 도달 불가
class R3 {
    int t() {
        try { return 1; }
        finally { System.out.println("정리"); }
        System.out.println("여기는?");
    }
}
