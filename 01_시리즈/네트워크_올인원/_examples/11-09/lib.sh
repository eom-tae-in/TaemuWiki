# . ./lib.sh 로 읽어요
DC="docker compose"
pc() { $DC exec -T pc "$@"; }
# both forged: 서명을 확인하지 않는 리졸버(.53)와 확인하는 리졸버(.54)에 www.forged.test를 물어요
both() {
  for server in 53 54; do
    [ $server = 53 ] && echo -n "확인 안 함  " || echo -n "확인함      "
    pc dig @172.28.63.$server "www.$1.test" | awk '
      /status:/ { sub(",", "", $6); code = $6 }
      /flags:.* ad[; ]/ { ad = " AD" }
      /^www/ { ip = " " $5 }
      END { print code ip ad }'
  done
}
# size 172.28.63.10 good.test ANY: 질문과 답의 크기를 견줘요
size() {
  pc dig "@$1" "$2" "$3" +dnssec +qr +ignore | awk -v q="$2 $3" '
    /QUERY SIZE/ { a = $4 } /MSG SIZE/ { b = $5 }
    END { printf "%s: 질문 %d바이트, 답 %d바이트, %.0f배\n", q, a, b, b / a }'
}
# flood 172.28.63.11: 우리 서버에 같은 질문 50개를 한꺼번에 보내 어떻게 답하는지 세요
flood() {
  pc sh -c "for i in \$(seq 50); do
    dig @$1 www.good.test +nocookie +ignore +tries=1 +time=1 &
  done; wait" | awk '
    /flags:.* tc/ { short++ } /flags:/ && !/ tc/ && /ANSWER: 1/ { full++ }
    END { printf "답함 %d, 짧게 답함(TC) %d, 답 안 함 %d\n", full, short, 50 - full - short }'
}
