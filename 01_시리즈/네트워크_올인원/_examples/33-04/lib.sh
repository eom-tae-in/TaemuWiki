# 33-04 실습. 손님 옆(엣지)에서 코드를 돌려 봐요.  cd _examples/33-04 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
E4="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
SEOUL=http://192.0.2.10; FRANKFURT=http://192.0.2.20; ORIGIN=http://198.51.100.20
up() { docker image inspect netlab-v:1 > /dev/null 2>&1 || docker build -q -t netlab-v:1 "$E4/../27-01" > /dev/null
  docker image inspect netlab-edge:1 > /dev/null 2>&1 || docker build -q -t netlab-edge:1 --build-arg CHIP="$(uname -m | sed 's/x86_64/64/; s/aarch64/arm64/')" "$E4" > /dev/null
  down; docker run -d --init --name net3304 --network none --cap-add NET_ADMIN --cap-add SYS_ADMIN --security-opt apparmor=unconfined --security-opt seccomp=unconfined \
    -v "$E4/..:/ex:ro" netlab-edge:1 python3 /ex/33-04/world.py > /dev/null
  box sh -c 'openssl genpkey -algorithm ed25519 -out /run/key.pem; openssl pkey -in /run/key.pem -pubout -outform DER | tail -c 32 | base64 > /run/public'      # 서명하는 열쇠는 원본에, 공개 키만 엣지에
  sleep 2; edges 10; box bash -c 'for i in $(seq 50); do ip netns exec user curl -s -m 2 -o /dev/null http://192.0.2.10/fresh && break; sleep 0.2; done'; echo "네 곳이 켜졌어요"; }
box() { docker exec -i net3304 "$@"; }
on() { box ip netns exec "$@"; }                                                    # on user curl ...   그곳에서 돌려요
down() { docker rm -f net3304 > /dev/null 2>&1; }
# edges 10   두 엣지에 코드를 올려요. 막힌 사람의 목록을 10초 동안 기억해요
edges() { local n; box pkill workerd; for n in seoul frankfurt; do docker exec -d net3304 ip netns exec $n sh -c "cd /ex/33-04 && PUBLIC_KEY=\$(cat /run/public) TTL=$1 exec workerd serve edge.capnp > /run/$n.log 2>&1"; done; sleep 1; }
# token mina [초]   원본의 열쇠로 서명한 토큰
token() { box sh -c 'b() { base64 -w0 | tr "+/" "-_" | tr -d "="; }; a=$(printf "{\"alg\":\"EdDSA\"}" | b).$(printf "{\"sub\":\"%s\",\"exp\":%s}" "$1" $(($(date +%s)+$2)) | b)
  printf %s "$a" > /run/t; echo "$a.$(openssl pkeyutl -sign -rawin -inkey /run/key.pem -in /run/t | b)"' - "$1" "${2:-3600}"; }
# ask $SEOUL/bikes [토큰]   이미 맺은 연결로 한 번 더 물을 때의 코드, 시간, 답이에요
ask() { on user curl -s -m 5 ${2:+-H "Authorization: Bearer $2"} -o /dev/null "$1" --next -s -m 5 ${2:+-H "Authorization: Bearer $2"} -o /dev/null -w '%{http_code}  %{time_total}초\n' "$1"; }
seen() { echo "원본이 받은 요청 $(on origin curl -s $ORIGIN/seen)번"; }
# crowd $SEOUL/bikes   토큰 없는 요청 100번. 원본까지 온 것이 몇 번인지 봐요
crowd() { local a b; a=$(on origin curl -s $ORIGIN/seen); on user curl -s -o /dev/null "$1?[1-100]" -Z --parallel-max 10; b=$(on origin curl -s $ORIGIN/seen); echo "100번 가운데 원본까지 온 것 $((b-a))번"; }
# spread 토큰   원본에서 막은 뒤 두 엣지가 언제부터 막는지 1초에 네 번 물어요
spread() { on user bash -c 'one() { i=0; while [ $i -lt 56 ]; do c=$(curl -s -m 2 -o /dev/null -w "%{http_code}" -H "Authorization: Bearer $1" $3/bikes); t=$(( ($(date +%s%N)-$4)/100000000 ))
    [ "$c" = 403 ] && { echo "$2  막기까지 $((t/10)).$((t%10))초"; return; }; i=$((i+1)); sleep 0.2; done; echo "$2  끝까지 안 막힘"; }
  one "$1" "서울 엣지      " $2 $4 & one "$1" "프랑크푸르트 엣지" $3 $4 & wait' - "$1" $SEOUL $FRANKFURT "$2"; }
ban() { on origin curl -s "$ORIGIN/ban/$1" > /dev/null; box date +%s%N; }              # ban mina   막고, 막은 때를 알려 줘요
unban() { on origin curl -s "$ORIGIN/unban/all" > /dev/null; on user curl -s $SEOUL/fresh $FRANKFURT/fresh > /dev/null; }
# flats 200   서로 남인 작은 코드 200개를 프로그램 하나에 넣고 모두 한 번씩 부른 뒤 메모리를 봐요
flats() { box bash -c 'rm -rf /tmp/f; mkdir /tmp/f; cd /tmp/f; echo "using Workerd = import \"/workerd/workerd.capnp\"; const config :Workerd.Config = (services = [" > c; for i in $(seq $1); do
    echo "let n = 0; export default { fetch() { n++; return new Response(\"$i번 손님의 코드, 부른 수 \" + n + \"\\n\"); } }" > $i.js; echo "(name = \"s$i\", worker = (modules = [(name = \"m\", esModule = embed \"$i.js\")], compatibilityDate = \"2026-12-01\"))," >> c; done
  echo "], sockets = [" >> c; for i in $(seq $1); do echo "(name = \"p$i\", address = \"127.0.0.1:$((9000+i))\", http = (), service = \"s$i\")," >> c; done; echo "]);" >> c; mv c c.capnp
  workerd serve c.capnp > log 2>&1 & p=$!; until curl -s -o /dev/null 127.0.0.1:$((9000+$1)); do sleep 0.1; done; for i in $(seq $1); do curl -s 127.0.0.1:$((9000+i)); done | tail -1
  echo "코드 $1개, 프로그램 하나: $(awk "/VmRSS/ {print int(\$2/1024)}" /proc/$p/status)MB"; kill $p' - "$1"; }
