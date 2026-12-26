# 33장: 개수를 적은 배포와 HPA에 맡긴 배포. 최종 YAML을 견주고, 섞어 쓰면 어떻게 되는지 봐요 (F01)
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_metrics; ns=over-$$; new_ns $ns
for o in lab scale; do kubectl kustomize "$LAB08/deploy/overlays/$o" | sed "s/infra08-lab/$ns/" > "$TMP/$o.yaml"; kubeconform -strict -kubernetes-version 1.35.0 "$TMP/$o.yaml" || exit 1; done
kinds() { grep '^kind:' "$1" | awk '{print $2}' | sort | paste -sd' '; }
{ printf 'overlay\t자원\t적힌 replicas\n'; for o in lab scale; do printf '%s\t%s\t%s\n' $o "$(kinds "$TMP/$o.yaml")" "$(grep -E '^  replicas:' "$TMP/$o.yaml" | awk '{print $2}' | grep . || echo '없음 (HPA의 몫)')"; done; } | table
n() { k get deploy ride-api -o jsonpath='{.spec.replicas}'; }
k apply -f "$TMP/scale.yaml" > /dev/null; k patch hpa ride-api --type=merge -p '{"spec":{"minReplicas":4}}' > /dev/null; until_ok 200 '[ "$(n)" = 4 ]'
head_ "HPA가 4개로 늘린 뒤 다시 apply"
{ printf '다시 올린 것\t바로 뒤\t30초 뒤\n'
  k apply -f "$TMP/scale.yaml" > /dev/null; k patch hpa ride-api --type=merge -p '{"spec":{"minReplicas":4}}' > /dev/null; a=$(n); sleep 30; printf 'replicas가 없는 scale\t%s개\t%s개\n' "$a" "$(n)"
  k apply -f "$TMP/lab.yaml" > /dev/null; a=$(n); sleep 30; printf 'replicas: 2가 적힌 lab\t%s개\t%s개\n' "$a" "$(n)"
} | table
