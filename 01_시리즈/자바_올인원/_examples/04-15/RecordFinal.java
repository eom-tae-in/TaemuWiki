record R(int x) {}
class U { public static void main(String[] a) throws Exception { var f = R.class.getDeclaredField("x"); f.setAccessible(true); f.setInt(new R(1), 5); } }
