# stock.example.net의 인증서를 만들고 자바로 불러 봐요. JDK가 있는 컴퓨터에서 해요
d=$(mktemp -d); keytool -genkeypair -alias stock -keyalg EC -dname CN=stock.example.net -ext san=dns:stock.example.net -validity 30 -storetype PKCS12 -keystore "$d/stock.p12" -storepass lab-pass >/dev/null 2>&1
java "$1/Name.java" "$d/stock.p12"; rm -r "$d"
