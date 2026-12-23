// 노트: 40-06_자바_프로젝트의_코틀린_전환
package interop.moving;

import java.util.List;

// region java
public class JavaReceipt {
    public static String summary(List<Item> items) {
        int total = 0;
        String gift = null;
        for (Item item : items) {
            if (item.getPrice() == 0) {
                if (gift == null) gift = item.getName();
            } else {
                total += item.getPrice();
            }
        }
        if (gift != null) return total + "원, 사은품 " + gift;
        return total + "원";
    }
}
// endregion
