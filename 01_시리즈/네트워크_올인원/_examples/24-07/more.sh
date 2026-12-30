# 24-07 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-07/more.sh && up
shops() { town bash /ex/24-07/shops.sh; }                                # 포트마다 한 곳씩 틀린 HTTPS 서버를 켜요
ask() { on laptop openssl s_client "$@" < /dev/null 2>&1; }              # ask -connect 주소:포트 …   묻고 바로 끊어요
days() { docker exec -i net2401 openssl x509 -noout -checkend $(($1 * 86400)); }   # … | days 14   받은 인증서가 이 날 안에 끝나면 1
