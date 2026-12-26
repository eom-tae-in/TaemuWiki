# 39장: 커밋 둘의 CI가 거꾸로 끝나요. 늦게 온 옛 버전이 운영을 되돌리지 못하게 막아요 (G06)
. "$(dirname "$0")/../common.sh"; cd "$TMP"; export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_NOSYSTEM=1
app() { lgit init -q app; cd app; for i in 1 2; do echo $i > f; lgit add f; lgit commit -qm "커밋 $i"; done; A=$(git rev-parse HEAD~1); B=$(git rev-parse HEAD); cd ..; }; app
s() { cut -c1-7 <<< "$1"; }
naive() { echo "commit: $1" > deploy.yaml; lgit commit -qam "배포 $(s "$1")"; echo "올림"; }
#region guard
guarded() {                                    # $1: 올리려는 앱의 커밋
  local now; now=$(sed 's/commit: //' deploy.yaml)
  if [ "$now" != "$1" ] && git -C ../app merge-base --is-ancestor "$1" "$now"; then
    echo "막음: 이미 더 새것($(s "$now"))이 있어요"; return
  fi
  echo "commit: $1" > deploy.yaml; lgit commit -qam "배포 $(s "$1")"; echo "올림"
}
#endregion guard
which_() { [ "$(sed 's/commit: //' $1/deploy.yaml)" = $A ] && echo "커밋 1 (옛것)" || echo "커밋 2"; }
{ printf '때\t일어난 일\t그냥 적기\t순서를 확인하고 적기\n'
  for w in naive guarded; do lgit init -q $w; (cd $w; echo "commit: 없음" > deploy.yaml; sed -i "s/없음/$(git -C ../app rev-parse HEAD~1)/" deploy.yaml; lgit add .; lgit commit -qm "처음"); done
  printf '1분\t커밋 1(%s)의 CI가 시작. 오래 걸려요\t\t\n' "$(s $A)"; printf '2분\t커밋 2(%s)의 CI가 시작\t\t\n' "$(s $B)"
  printf '5분\t커밋 2의 CI가 먼저 끝남\t%s\t%s\n' "$(cd naive; naive $B)" "$(cd guarded; guarded $B)"
  printf '9분\t커밋 1의 CI가 늦게 끝남\t%s\t%s\n' "$(cd naive; naive $A)" "$(cd guarded; guarded $A)"
  printf '끝\t운영에 적힌 것\t%s\t%s\n' "$(which_ naive)" "$(which_ guarded)"; } | table
head_ "일부러 되돌릴 때는"; (cd guarded; lgit revert --no-edit HEAD > /dev/null; say "설정 저장소의 커밋을 되돌려요. 이력 $(git rev-list --count HEAD)개, 운영에 적힌 것: $(cd ..; which_ guarded)")
head_ "두 작업이 한꺼번에 밀면"; git init -q --bare o.git; (cd guarded; git push -q ../o.git HEAD:main); git clone -q -b main o.git x; git clone -q -b main o.git y; (cd x; echo "# x" >> deploy.yaml; lgit commit -qam x; git push -q); (cd y; echo "# y" >> deploy.yaml; lgit commit -qam y; git push 2>&1 | grep -oE '\[rejected\].*' | sed 's/  */ /g; s/^/나중 것: /')
