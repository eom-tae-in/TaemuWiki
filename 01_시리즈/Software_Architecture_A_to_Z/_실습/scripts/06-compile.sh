# H2 쪽 폴더를 치우고 규칙 쪽 폴더만 컴파일해 봐요. 규칙이 정말 혼자 설 수 있는지 컴파일러가 알려 줘요
cd "$(dirname "$0")/../java/src/main/java" || exit 2
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
for v in "inside 안에서_만들기" "injected H2를_주입받기" "misplaced 인터페이스가_DB_쪽에" "port 인터페이스가_규칙_쪽에"; do
  set -- $v; name=${2//_/ }
  if javac -encoding UTF-8 -sourcepath "$work" -d "$work/$1" "ch06/$1/app"/*.java > "$work/log" 2>&1; then echo "$name: 컴파일됨"
  else echo "$name: 실패. $(grep -m1 -oE 'package ch06\.[a-z.]+ does not exist|cannot find symbol' "$work/log")"; fi
done
