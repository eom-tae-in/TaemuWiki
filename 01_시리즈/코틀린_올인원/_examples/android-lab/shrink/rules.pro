# main은 바깥에서 부르니 남긴다. 둘째 줄을 지우면 Discount를 못 찾는다.
-keep class cafe.ShopKt { public static void main(java.lang.String[]); }
-keep class cafe.Discount
-dontwarn **
