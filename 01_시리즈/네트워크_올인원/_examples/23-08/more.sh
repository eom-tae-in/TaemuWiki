# 23-08에서만 쓰는 짧은 이름들. 23-01/lib.sh와 23-05/more.sh를 먼저 읽어요
kafka() { docker "$1" net2301-kafka1 net2301-kafka2 net2301-kafka3 >/dev/null; }     # kafka pause   세 대를 모두 멈춰요(답을 안 해요). kafka unpause로 되돌려요
# rent [설정]        대여 앱을 켜요(8080). rent --spring.kafka.producer.properties.max.block.ms=100
rent()  { app pkill -f app.jar; sleep 1; (app java -jar /ex/23-08/rent/target/app.jar "$@" &); until app curl -s localhost:8080/price >/dev/null 2>&1; do sleep 0.3; done; app curl -s -X POST localhost:8080/rent/1 >/dev/null; }
rush()  { app java /ex/23-08/Rush.java "$1"; }                                       # rush 16   16초 동안 대여와 요금표를 물어요
# reader 방법 [설정]  대여 글을 읽는 앱을 켜요. 방법은 plain, wait, dlt, topic. 읽는 묶음의 이름을 늘 새로 지어 처음부터 읽어요
reader() { app java -jar /ex/23-08/rent/target/app.jar --server.port=0 --read="$1" --group="g$RANDOM" "${@:2}"; }
put()   { k console-producer --topic "$1"; }                                         # printf '가\n나\n' | put jobs   한 줄에 글 하나씩 보내요
