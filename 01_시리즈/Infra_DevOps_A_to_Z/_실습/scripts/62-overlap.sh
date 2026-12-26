# 62장: 손님이 몰려 HPA가 늘리는 동안 새 버전을 올려요. Pod의 수, DB 연결, 다른 지역의 지연을 함께 재요
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; use_kcap
until_ok 600 '[ "$(kubectl -n moduta get hpa api -o jsonpath="{.status.desiredReplicas}")" = 2 ] && [ "$(kubectl -n moduta get pod -l app=api --no-headers | wc -l)" = 2 ]'      # 조용해질 때까지
$PY scripts/inside/overlap.py "$DOOR" "$C"
