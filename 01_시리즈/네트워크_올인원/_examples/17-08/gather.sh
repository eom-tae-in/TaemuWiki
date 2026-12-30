tcpdump -i lo -nn -t -l --immediate-mode 'tcp dst port 8080 and tcp[13] & 8 != 0' 2>/dev/null | sed -u -E 's/.*length ([0-9]+).*/   패킷: \1바이트/' &
sleep 1; /tmp/gather; sleep 0.3; pkill tcpdump; wait
