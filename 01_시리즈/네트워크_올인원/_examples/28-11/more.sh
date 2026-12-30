# 28-11에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-11/more.sh
BOX2811="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
image()   { bash "$BOX2811/image.sh" "$BOX2811"; }                                                          # image            이미지에 비밀이 남나
runtime() { bash "$BOX2811/runtime.sh"; }                                                                   # runtime          켠 컨테이너의 어디에서 보이나
rotate()  { docker exec net28 sh /ex/28-11/pay.sh; on app python3 -B /ex/28-11/rotate.py "$1"; }                 # rotate now       now, overlap
certs()   { docker exec net28 sh /ex/28-11/certs.sh; }                                                      # certs            인증서가 다른 결제사 넷을 켜요
call()    { on app python3 -B /ex/28-11/call.py "$1"; }                                                     # call full        none, chain, full
share()   { bash "$BOX2811/share.sh"; }                                                                     # share            Redis 열쇠를 훔쳤을 때 읽히는 것
javaname() { bash "$BOX2811/name.sh" "$BOX2811"; }                                                          # javaname         자바가 이름이 다른 인증서를 받나 (JDK 필요)
