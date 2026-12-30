# 28-03에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-03/more.sh
debug()  { docker exec -d net28 ip netns exec app python3 /ex/28-01/serve.py app 40000; sleep 0.5; }      # debug             app에 깜빡 켜 둔 디버그 포트 40000을 만들어요
knock()  { on fw conntrack -F >/dev/null 2>&1; on stranger python3 /ex/28-03/door.py; }                   # knock             앞 실험의 연결 기록을 지우고, 모르는 사람이 40000번을 세 가지로 두드려요
waf()    { docker exec net28 sh /ex/28-03/waf.sh "$@"; }                                                 # waf 1 On          민감도 1, 막기로 WAF를 켜요 (DetectionOnly면 기록만)
ask()    { on guest python3 /ex/28-03/ask.py "$@"; }                                                     # ask               준비한 요청을 보내고 통과와 막힘을 세요
why()    { docker exec net28 python3 /ex/28-03/why.py; }                                                 # why               마지막 묶음에서 어느 규칙이 몇 점을 줬는지 봐요
