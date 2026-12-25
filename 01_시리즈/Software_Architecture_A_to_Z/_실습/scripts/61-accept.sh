# 변경마다 그 변경이 꼭 지켜야 할 상황만 골라 돌려요. 옛 판과 새 판을 섞어 켜는 시험이 들어 있어요
cd "$(dirname "$0")/../capstone" || exit 2; . ../.runtime/"${BOX:-box}".env 2> /dev/null; export PG_URL
C=../.runtime/cap; [ -d $C/3 ] || ${PY:-python3} change.py make > /dev/null; t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
one() { CAP_DIR=$C/$1 CAP_OLD=$C/$(($1 - 1)) ${PY:-python3} accept.py $2 --only=$3 > "$t/$1-$2" 2>&1; }
one 1 v1 5,14 & one 1 v2 5,14 & one 1 v3 5,14 & wait; one 2 v1 15 & one 2 v2 11,15 & one 2 v3 11,15 & wait; one 3 v2 16 & one 3 v3 16 & wait
for n in 1 2 3; do echo "== 변경 $n"; cat "$t"/$n-*; done
