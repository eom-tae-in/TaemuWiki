# Netty 4.2.22와 Reactor Netty 1.3.10의 jar를 받아 target/에 둬요. 다른 저장소를 쓰려면 MAVEN=주소 bash jars.sh
cd "$(dirname "$0")" && mkdir -p target && cd target
get() { [ -s "$2-$3.jar" ] || curl -fsS --retry 6 -o "$2-$3.jar" "${MAVEN:-https://repo1.maven.org/maven2}/$1/$2/$3/$2-$3.jar" || echo "$2를 못 받았어요"; }
for a in common buffer resolver transport transport-native-unix-common transport-classes-epoll codec-base codec-compression codec-dns \
         codec-http codec-http2 codec-socks handler handler-proxy resolver-dns; do get io/netty netty-$a 4.2.22.Final; done
for a in core http; do get io/projectreactor/netty reactor-netty-$a 1.3.10; done
get io/projectreactor reactor-core 3.8.10; get org/reactivestreams reactive-streams 1.0.4; get org/jspecify jspecify 1.0.1
echo "jar $(ls | wc -l)개"
