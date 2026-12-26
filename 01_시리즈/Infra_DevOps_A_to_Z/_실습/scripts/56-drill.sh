# 56장: 합동 훈련(J06). 배포 전 점검은 통과한 r2가 대여를 저장한 뒤 7초를 더 써요. 앞문은 5초만 기다려요
. "$(dirname "$0")/../common.sh"; image moduta > /dev/null; export EDGE_PORT=$(free_port) R2_MAP=true R2_RECEIPT=7s; undo "$LAB/capstone/cap down"; "$LAB/capstone/cap" up > /dev/null || exit 1
until_ok 100 "$LAB/capstone/cap dc exec -T edge curl -sf http://api-r2:8080/api/bikes/B17"; mkdir -p "$TMP/keep"; $PY "$LAB/scripts/inside/drill.py" "$TMP/keep"
say; say "사고 중에 저장해 둔 것: $(cd "$TMP/keep" && wc -l api-r2.log edge.log | awk '$2 != "total" { printf "%s%s %s줄", (NR > 1 ? ", " : ""), $2, $1 }')"
