# 43장: 손으로 바꾼 것이 언제 되돌아오나. selfHeal을 끈 것과 켠 것 (H05)
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/argo-lab.sh"; use_cluster lab; ns=heal-$$; new_ns $ns; use_argo; repo cfg-$$; A=ride-$$
change() { case $1 in
  scale) k scale deploy ride-api --replicas=3 > /dev/null;;
  image) k set image deploy/ride-api ride=lab/ride-api:hotfix > /dev/null;;
  label) k label deploy ride-api oncall=me --overwrite > /dev/null;;
  delete) k delete service ride-api > /dev/null;; esac; }
look() { case $1 in
  scale) k get deploy ride-api -o jsonpath='{.spec.replicas}';;
  image) k get deploy ride-api -o jsonpath='{.spec.template.spec.containers[0].image}';;
  label) k get deploy ride-api -o jsonpath='{.metadata.labels.oncall}';;
  delete) k get service ride-api --ignore-not-found -o jsonpath='{.metadata.name}';; esac; }
watch_() { local was new t0; was=$(look $1); change $1; new=$(look $1); t0=$(date +%s%N); for _ in $(seq 100); do [ "$(look $1)" = "$was" ] && { echo "$($PY -c "print(f'{($(date +%s%N) - $t0) / 1e9:.1f}')")초 만에 되돌아감"; return; }; [ $(( ($(date +%s%N) - t0) / 1000000000 )) -ge 20 ] && break; sleep 0.2; done; echo "20초 뒤에도 그대로 ($(get $A '{.status.sync.status}'))"; }
: > "$TMP/off"; : > "$TMP/on"
for heal in false true; do app $A deploy/overlays/lab "{ automated: { prune: true, selfHeal: $heal } }"; sleep 2; k -n argocd patch application $A --type merge -p '{"operation":{"sync":{}}}' > /dev/null; settled $A 400
  for c in scale image label delete; do echo "$(watch_ $c)" >> "$TMP/$heal"
    k label deploy ride-api oncall- > /dev/null 2>&1; [ $heal = false ] && { k -n argocd patch application $A --type merge -p '{"operation":{"sync":{}}}' > /dev/null; sleep 3; }; settled $A 300; done; done
{ printf '손으로 바꾼 것\tselfHeal 끔\tselfHeal 켬\n'; i=1; for n in "개수 2 → 3" "이미지를 급한 고침으로" "git에 없는 라벨을 더함" "Service를 지움"; do printf '%s\t%s\t%s\n' "$n" "$(sed -n ${i}p "$TMP/false")" "$(sed -n ${i}p "$TMP/true")"; i=$((i + 1)); done; } | table
