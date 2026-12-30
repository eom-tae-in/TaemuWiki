# 듣는 소켓 하나, 연결된 소켓 셋. 앱이 가진 번호와 커널의 소켓을 나란히 봐요
cat > /tmp/Door.java <<'J'
class Door { public static void main(String[] a) throws Exception { var d = new java.net.ServerSocket(8080); var l = new java.util.ArrayList<Object>(); while (true) l.add(d.accept()); } }
J
java /tmp/Door.java & sleep 2
for i in 1 2 3; do sleep 3 | nc 127.0.0.1 8080 & done; sleep 1
ss -tanpH 'sport = :8080' | awk '{split($6, a, "fd="); sub(/\).*/, "", a[2]); print $1, $4, "<->", $5, " 번호", a[2]}'; pkill java
