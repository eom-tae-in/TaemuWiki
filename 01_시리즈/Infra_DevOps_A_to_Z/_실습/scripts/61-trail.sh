# 61장: 소스 한 줄이 이용자에게 닿을 때까지 남는 것. 그리고 대여 번호 하나에서 거꾸로 소스까지
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; use_kcap; S=$TMP/src; mkdir "$S"; cp -r capstone/app/{pom.xml,Dockerfile,.dockerignore,src} "$S/"
lgit -C "$S" init -q; lgit -C "$S" add -A; lgit -C "$S" commit -qm "지금 도는 r1의 소스"; users; sleep 3
#region change
sed -i 's|^ *drawReceipt();|Thread.startVirtualThread(this::drawReceipt);|' \
  "$S/src/main/java/moduta/Api.java"
#endregion change
lgit -C "$S" commit -qam "영수증은 답한 뒤에 만들기"; src=$(lgit -C "$S" rev-parse HEAD); t0=$(date +%s); row() { printf '%s초\t%s\t%s\n' $(($(date +%s) - t0)) "$1" "$2"; }
{ printf '때\t한 일\t남은 것\n'; row "소스 커밋" "${src:0:7} $(lgit -C "$S" log -1 --format=%s)"
  (cd "$S" && mvn -B -ntp clean verify) > "$TMP/mvn" 2>&1 || { tail -20 "$TMP/mvn"; exit 1; }; row "시험" "$(grep -E 'Tests run: [0-9]+, .*[0-9]$' "$TMP/mvn" | tail -1 | sed 's/.*Tests/Tests/; s/, Skipped.*//')"
#region build
  docker build -q -t lab/moduta:r3 \
    --label "org.opencontainers.image.revision=$src" "$S" > /dev/null
  digest=$("$C" image lab/moduta:r3)       # 창고에 올리고 digest를 적어요
  "$C" set RELEASE_ID=r3 RECEIPT_TIME=7s
#endregion build
  row "이미지" "${digest:0:19}"
  "$C" push "r3: 영수증은 답한 뒤에 (소스 ${src:0:7})"; cfg=$("$C" git rev-parse HEAD); row "설정 커밋 → 배포" "${cfg:0:7}, Argo CD $(app_ '{.status.sync.status}') / $(app_ '{.status.health.status}')"
  check_said candidate | while read -r r w; do printf '\t후보에게\t%s %s\n' "$r" "$w"; done; check_said smoke | while read -r r w; do printf '\t바꾼 뒤에\t%s %s\n' "$r" "$w"; done
  ans=$(curl -s -i --noproxy '*' -X POST "$DOOR/api/rides" -H 'Host: api.moduta.example' -H 'Content-Type: application/json' -H "Idempotency-Key: t-$$" -d '{"userId":"U2","region":"A","bikeId":"L500"}' | tr -d '\r'); ride=$(grep -oE 'R-[0-9a-f]+' <<< "$ans" | head -1)
  row "이용자의 대여" "$(head -1 <<< "$ans" | cut -d' ' -f2), $(grep -i '^x-release' <<< "$ans"), $ride"; } | tee "$TMP/rows" | table; ride=$(grep -oE 'R-[0-9a-f]+' "$TMP/rows" | tail -1)
say; users_end | awk -F'\t' '{ print "그동안 이용자의 실패: 지도 " $1 ", 대여 " $2 }'
head_ "거꾸로: 대여 $ride 하나에서"
pod=$(for p in $(k get pod -l app=api -o name); do k logs "$p" | grep -q "ride=$ride" && echo "${p#pod/}"; done | head -1)
#region back
# Pod가 받아 온 이미지: 창고@sha256:…
img=$(k get pod "$pod" -o jsonpath='{.status.containerStatuses[0].imageID}')
# 그 digest를 적은 설정 커밋
cfg=$("$C" git log -1 --format=%h -S "${img#*@}" -- overlays/lab)
# 이미지에 붙여 둔 소스 커밋
src=$(docker image inspect lab/moduta:r3 -f \
  '{{index .Config.Labels "org.opencontainers.image.revision"}}')
#endregion back
{ printf '묻는 것\t어디에\t답\n'; printf '어느 Pod가 받았나\tPod의 로그\t%s\n' "$pod"; printf '무엇이 돌고 있나\tPod의 imageID\t%s\n' "$(cut -c1-19 <<< "${img#*@}")"
  printf '누가 배포를 시켰나\t설정 저장소\t%s\n' "$("$C" git log -1 --format='%h %s' "$cfg")"; printf '어느 소스인가\t이미지의 라벨\t%s\n' "$(lgit -C "$S" log -1 --format='%h %s' "$src")"
  printf '무엇을 바꿨나\t소스 저장소\t%s\n' "$(lgit -C "$S" show "$src" -U0 | grep '^+[^+]' | sed 's/^+ */+ /')"; } | table; docker rmi lab/moduta:r3 > /dev/null
