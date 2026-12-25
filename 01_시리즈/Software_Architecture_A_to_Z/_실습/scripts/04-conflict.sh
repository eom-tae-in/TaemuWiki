# 보상과 대여 운영이 같은 날 다른 부탁을 받았어요. 임시 git 저장소에서 두 가지를 합쳐 봐요
src=$(cd "$(dirname "$0")/../java/src/main/java/ch04" && pwd); work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
g() { git -c user.name=lab -c user.email=lab@example.invalid -c init.defaultBranch=main -c commit.gpgsign=false "$@"; }
try() { # 이름, 폴더, 보상이 고칠 파일, 운영이 고칠 파일
  mkdir "$work/$2"; cp "$src/$2"/*.java "$work/$2"; cd "$work/$2" || exit 2
  g init -q; g add .; g commit -qm base
  g checkout -qb reward; sed -i 's/200 : 300/200 : 350/' "$3"; g commit -qam "350점"
  g checkout -q main; g checkout -qb ops; sed -i 's/closed.putIfAbsent(rental, at)/closed.putIfAbsent(rental.trim(), at)/' "$4"; g commit -qam "번호의 빈칸 지우기"
  echo "[$1]"; echo "보상이 고친 파일 $3, 운영이 고친 파일 $4"
  if g merge -q reward -m merged > out.txt 2>&1; then echo "합치기: 그대로 합쳐짐"; else grep -h CONFLICT out.txt | sed 's/^/합치기: /'; echo "부딪힌 줄: $(sed -n '/^<<<<<<</,/^>>>>>>>/p' "$3" | grep -vc '^[<=>]')줄"; fi
}
try "한 클래스" one ReturnDesk.java ReturnDesk.java
try "셋으로 나눈 판" split ReturnPoints.java ReturnRule.java
