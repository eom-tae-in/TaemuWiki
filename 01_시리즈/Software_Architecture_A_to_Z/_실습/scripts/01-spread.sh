# "지역 B는 4월부터 250점"을 두 판에 적용해요. 원본은 그대로 두고 임시 사본에서 바꿔요
cd "$(dirname "$0")/.." || exit 2
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
fresh() { rm -rf "$work/src"; mkdir -p "$work/src"; cp -r java/src/main/java/ch01 "$work/src/"; }
try() { rm -rf "$work/out"; (cd "$work/src" && javac -encoding UTF-8 -d ../out $(find ch01 -name '*.java')) 2>&1 | grep -v '^Picked'; java -Dstdout.encoding=UTF-8 -cp "$work/out" ch01.Spread "$1" 2>&1 | grep -v '^Picked'; }
change() { sed -i 's/? 200 : 300/? 200 : tenant.equals("B") ? 250 : 300/' "$work/src/ch01/$1"; }
echo "[규칙이 네 곳에 있는 판]"; fresh
echo "바꾸기 전           $(try tangled)"
change tangled/service/ReturnHandler.java
echo "한 곳만 바꿈        $(try tangled)"
for f in tangled/web/ReturnScreen tangled/report/MonthlyReport tangled/batch/LedgerCheck; do change $f.java; done
echo "네 곳을 다 바꿈     $(try tangled)"
echo "바뀐 파일 $(diff -rq java/src/main/java/ch01 "$work/src/ch01" | wc -l)개, 폴더 $(diff -rq java/src/main/java/ch01 "$work/src/ch01" | awk '{print $2}' | xargs -n1 dirname | sort -u | wc -l)개"
echo "[규칙이 한 곳에 있는 판]"; fresh
echo "바꾸기 전           $(try gathered)"
change gathered/reward/ReturnPoints.java
echo "한 곳만 바꿈        $(try gathered)"
echo "바뀐 파일 $(diff -rq java/src/main/java/ch01 "$work/src/ch01" | wc -l)개, 폴더 1개"
