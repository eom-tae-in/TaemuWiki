# 62장: 인수 시나리오를 쿠버네티스에서. 정상 기준, 응답 유실, 늦은 장치, 다시 온 사건, AI 폭주, 장부
. "$(dirname "$0")/../common.sh"; . "$LAB/k8s/kcap-lab.sh"; use_kcap
$PY capstone/accept.py k8s
