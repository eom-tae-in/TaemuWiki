# 손님을 기다리는 자바가 CPU를 쓰는지 3초 동안 봐요. S는 잠든 스레드, R은 도는 스레드예요
java /ex/17-01/Hello.java & sleep 2; J=$(pgrep -f Hello.java | tail -1)
look() { sed 's/.*) //' /proc/$J/task/*/stat | awk '{n[$1]++; t += $12 + $13} END {print "잠든 스레드 " n["S"]+0 ", 도는 스레드 " n["R"]+0 ", 지금까지 쓴 CPU " t / 100 "초"}'; }
look; sleep 3; echo "3초 뒤"; look; curl -s http://127.0.0.1:8080/; wait
