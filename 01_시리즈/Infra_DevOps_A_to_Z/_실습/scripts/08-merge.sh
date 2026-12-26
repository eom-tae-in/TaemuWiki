# 08장: 가지 둘이 저마다 통과했는데 합치면 깨지는 까닭, 그리고 병합 방법마다 달라지는 커밋 번호
. "$(dirname "$0")/../common.sh"; cd "$TMP"
git() { command git -c user.name=lab -c user.email=lab@example.invalid -c init.defaultBranch=main -c advice.detachedHead=false -c commit.gpgsign=false -c merge.stat=false "$@"; }
at() { GIT_AUTHOR_DATE="2026-12-24T$1:00+09:00" GIT_COMMITTER_DATE="2026-12-24T$1:00+09:00" git "${@:2}"; }
check() { rm -rf out; if javac -J-Duser.language=en -d out *.java > err.txt 2>&1; then echo "컴파일 성공, $(java -cp out Fee 10)"; else echo "컴파일 실패: $(grep -m1 -o 'cannot find symbol' err.txt), $(grep -m1 -oE 'symbol: .*' err.txt | tr -s ' ')"; fi; }
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
mkdir r; cd r; git init -q; printf 'out/\nerr.txt\n' > .gitignore
cat > Fee.java <<'J'
class Fee {
    static int of(int minutes) { return 1000 + 100 * minutes; }
    public static void main(String[] a) { System.out.println(of(Integer.parseInt(a[0])) + "원"); }
}
J
git add .; at 09:00 commit -q -m "요금 계산"
#region merge
git switch -q -c rename                      # 가지 1: 메서드 이름을 고쳐요
sed -i 's/of(/total(/g' Fee.java; at 09:10 commit -qam "of를 total로"; A=$(check)
git switch -q main; git switch -q -c receipt # 가지 2: 옛 이름으로 새 파일을 만들어요
echo 'class Receipt { String text() { return "요금 " + Fee.of(10); } }' > Receipt.java
git add .; at 09:20 commit -q -m "영수증"; B=$(check)
git switch -q main; at 09:30 merge -q --no-ff rename -m "rename 병합"
at 09:40 merge -q --no-ff receipt -m "receipt 병합"; code=$?; C=$(check)
#endregion merge
say "[가지마다 따로 검사]"; say "  rename:  $A"; say "  receipt: $B"
say; say "[main에 둘 다 병합한 뒤]"; say "  git merge 종료 코드 $code, 충돌한 파일 $(git diff --name-only --diff-filter=U | wc -l)개"; say "  검사: $C"
say; say "[커밋 그래프]"; git log --graph --oneline --format='%h %s' | sed 's/^/  /'
say; say "[같은 변경, 병합 방법마다 다른 커밋]"; R=$(git rev-parse --short rename)
git switch -q -c sq main~2; at 10:00 merge -q --squash rename > /dev/null; at 10:00 commit -q -m "rename (squash)"; S=$(git rev-parse --short HEAD)
printf '%s\t%s\t%s\n' "리뷰한 커밋" "$R" "파일 내용(tree) $(git rev-parse --short rename^{tree})" "병합 커밋" "$(git rev-parse --short main~1)" "파일 내용(tree) $(git rev-parse --short main~1^{tree})" "스쿼시 커밋" "$S" "파일 내용(tree) $(git rev-parse --short sq^{tree})" | table
