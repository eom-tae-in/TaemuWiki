# 셋이 한꺼번에 말을 걸고, 한 명은 말없이 5초를 넘겨요
java /ex/17-02/Echo.java & sleep 2
for who in mina jun boss; do printf "안녕 $who\n" | nc -N 127.0.0.1 8080 & done; sleep 1
sleep 7 | nc 127.0.0.1 8080; pkill java; true
