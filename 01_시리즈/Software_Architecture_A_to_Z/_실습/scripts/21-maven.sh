#!/usr/bin/env bash
# 한 프로젝트(lab09)와 네 개로 나눈 프로젝트(multi-maven)에 같은 실수를 넣어 봐요. 임시 복사본에서만 고쳐요.
cd "$(dirname "$0")/.." || exit 2
export LC_ALL=C.UTF-8; w=$(mktemp -d); trap 'rm -rf "$w"' EXIT; mvn="mvn -B -ntp -q ${OFFLINE:+-o}"
diff -r <(cd lab09/src/main/java && find . -name '*.java' | sort | xargs cat) <(cd multi-maven && find . -path '*/src/main/*' -name '*.java' | sed 's,.*/java/,,' | sort -u | while read -r f; do cat */src/main/java/"$f"; done) > /dev/null && echo "자바 소스는 두 프로젝트가 똑같아요. pom.xml만 나눴어요."
#region changes
one_line() {                                    # 어느 모듈에 무엇을 넣나
  case $1 in
    door)  echo 'rewards  ride.delivery.Relay x;';;        # 의존에 안 적은 모듈
    inner) echo 'delivery ride.rental.domain.Rental x;';;  # 적은 모듈의 속
    loop)  echo 'rental   ride.rewards.Credits x;';;       # 서로 알게 함
  esac
}
#endregion
plant() { read -r m line <<< "$(one_line "$2")"; local d=$1/src/main/java/ride/$m; [ -d "$1/$m" ] && d=$1/$m/src/main/java/ride/$m; printf 'package ride.%s;\nclass Leak { %s }\n' "$m" "$line" > "$d/Leak.java"; }
try() { # 결과파일, 폴더
  local s; if (cd "$2" && $mvn compile) > "$2/log" 2>&1; then s="컴파일됨"; else s="컴파일 안 됨"; fi
  if [ "$s" = "컴파일됨" ] && [ -n "$3" ]; then (cd "$2" && $mvn verify) > "$2/log2" 2>&1 && s="$s, 시험 통과" || s="$s, 시험에서 $(grep -oE 'modulesUseOnlyPublicContracts' "$2/log2" | head -1 | sed 's/.*/모듈 규칙 실패/')"; fi
  echo "$s" > "$w/$1"; }
for c in door inner; do
  mkdir "$w/s-$c" "$w/m-$c"; cp -r lab09/pom.xml lab09/src "$w/s-$c"; cp -r multi-maven/. "$w/m-$c"
  plant "$w/s-$c" $c; plant "$w/m-$c" $c
  try "$c.s" "$w/s-$c" test & try "$c.m" "$w/m-$c" test &
done
mkdir "$w/s-loop"; cp -r lab09/pom.xml lab09/src "$w/s-loop"; plant "$w/s-loop" loop; try loop.s "$w/s-loop" test &
cp -r multi-maven "$w/cycle"; sed -i 's|<dependencies>|<dependencies>\n    <dependency><groupId>study</groupId><artifactId>rewards</artifactId><version>${project.version}</version></dependency>|' "$w/cycle/rental/pom.xml"
cp -r multi-maven "$w/m-through"; sed -i "/<artifactId>rental</d" "$w/m-through/delivery/pom.xml"
(cd "$w/cycle" && $mvn compile) > "$w/cycle.log" 2>&1 & try through "$w/m-through" & wait
printf '\n[보상이 전달 모듈을 부름]\n  한 프로젝트: %s\n  나눈 프로젝트: %s\n' "$(cat "$w/door.s")" "$(cat "$w/door.m")"
grep -m1 -oE 'package ride.delivery does not exist' "$w/m-door/log" | sed 's/^/    /'
printf '\n[전달이 대여의 속(domain.Rental)을 부름]\n  한 프로젝트: %s\n  나눈 프로젝트: %s\n' "$(cat "$w/inner.s")" "$(cat "$w/inner.m")"
printf '\n[대여가 보상에도 의존하게 함]\n  한 프로젝트: %s\n  나눈 프로젝트: 빌드를 시작하지 않음\n' "$(cat "$w/loop.s")"; grep -m1 -oE 'The projects in the reactor contain a cyclic reference' "$w/cycle.log" | sed 's/^/    /'
printf '\n[전달이 대여를 의존에서 뺌. 코드에서는 계속 씀]\n  나눈 프로젝트(Maven): %s\n' "$(cat "$w/through")"
