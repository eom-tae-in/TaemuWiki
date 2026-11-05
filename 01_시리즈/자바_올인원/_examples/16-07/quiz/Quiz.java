/** 16-07 퀴즈 2 — 출력을 예측해 보세요. (옮기지 않는 늙은 세대 vs 압축한 늙은 세대에 객체를 승격하기) */
public class Quiz {
    public static void main(String[] args) {
        int[] holes = { 5, 3, 8, 2 };          // CMS식: 쓸고 난 뒤의 빈 구멍 크기(주소 순서)
        int[] promote = { 4, 4, 3, 6, 2 };     // 젊은 GC가 차례로 승격하려는 객체 크기

        StringBuilder ff = new StringBuilder("first-fit:");
        for (int sz : promote) {
            int at = -1;
            for (int i = 0; i < holes.length; i++) if (holes[i] >= sz) { at = i; break; }   // 앞에서부터 처음 맞는 구멍
            if (at < 0) ff.append(' ').append(sz).append('✗');
            else { holes[at] -= sz; ff.append(' ').append(sz).append('@').append(at); }
        }
        int left = 0; for (int h : holes) left += h;
        System.out.println(ff + " 남은 " + left);

        int free = 5 + 3 + 8 + 2;              // 압축식: 같은 양의 빈 칸이 한 덩어리
        StringBuilder cp = new StringBuilder("compact  :");
        for (int sz : promote) {
            if (free >= sz) { free -= sz; cp.append(' ').append(sz); }
            else cp.append(' ').append(sz).append('✗');
        }
        System.out.println(cp + " 남은 " + free);
    }
}
