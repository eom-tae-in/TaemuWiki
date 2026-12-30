# steps.c를 돌리면서 오간 패킷을 사이사이에 함께 보여 줘요
gcc -O2 -o /tmp/steps /ex/17-02/steps.c
tcpdump -i lo -nn -t -l --immediate-mode tcp port 8080 2>/dev/null | sed -u -E 's/.*127.0.0.1.([0-9]+) > .*Flags \[([^]]*)\].*length ([0-9]+).*/   패킷 \1에서  [\2]  \3바이트/; s/\[S\]/SYN/; s/\[S\.\]/SYN-ACK/; s/\[\.\]/ACK/; s/\[P\.\]/데이터/; s/\[F\.\]/FIN/' &
sleep 1; /tmp/steps; sleep 0.5; pkill tcpdump; wait
