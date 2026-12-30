# 30-35에서 쓰는 짧은 이름들.  30-24의 lib.sh를 읽은 뒤에 읽어요
calm()   { until [ "$(me curl -s 'http://lb:90/;csv' | grep -c '/app[1-3],.*,UP,\|,app[1-3],.*,UP,')" = 6 ]; do sleep 1; done; }      # 두 묶음의 앱이 모두 살아날 때까지 기다려요
# freeze 80 app   1초에 55명씩 40초 동안 오게 하고, 4초부터 8초 동안 app1을 멈춰요. 80번은 끝없이 보내는 앞문, 81번은 앱의 일손만큼만 보내는 앞문이에요
freeze() { calm; me python3 /ex/30-35/load.py "http://lb:$1/report?ms=200" 55 40 "$2" & sleep 4; docker pause codelab-app1-1 >/dev/null; sleep 8; docker unpause codelab-app1-1 >/dev/null; wait; }
marks()  { docker logs codelab-lb 2>/dev/null | grep "^Server $1/" | sed 's/, code.*check/, check/; s/ and 0 backup servers//; s/ sessions active.*/ sessions active/; s/ online.*/ online/' | head -n "${2:-6}"; }      # marks app 6   한 묶음의 앱이 빠지고 돌아온 기록
