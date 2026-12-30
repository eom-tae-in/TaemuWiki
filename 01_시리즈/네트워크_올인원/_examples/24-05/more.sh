# 24-05 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-05/more.sh && up
. "$T/../24-03/more.sh"                                               # sea 25 0    긴 선이 한쪽마다 25ms 늦춰요(왕복 50ms)
steps() { on laptop curl -s -o /dev/null -w '%{json}' "$@" | town jq -rf /ex/24-05/steps.jq; }      # steps 주소   단계마다의 시간
