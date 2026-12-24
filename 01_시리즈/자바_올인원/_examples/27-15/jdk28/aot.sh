# JDK 28 컨테이너 안에서: 캐시 없음 / AOT 캐시(코드 포함) / AOT 캐시에서 코드만 끔
set -e
mkdir -p /tmp/o && javac -d /tmp/o AotApp.java && jar cf /tmp/app.jar -C /tmp/o .
java -XX:AOTCacheOutput=/tmp/app.aot -cp /tmp/app.jar AotApp > /tmp/train.log 2>&1
ls -l /tmp/app.aot | awk '{printf "캐시 크기 %.1fMB\n", $5/1048576}'
t() { s=$(date +%s%N); r=$(java -Dstdout.encoding=UTF-8 "$@" -cp /tmp/app.jar AotApp); e=$(date +%s%N); echo "전체 $(( (e-s)/1000000 ))ms | ${r%%, 결과*}"; }
for i in 1 2 3; do
  echo "$i회 캐시 없음            $(t)"
  echo "$i회 AOT 캐시(코드 포함)  $(t -XX:AOTCache=/tmp/app.aot)"
  echo "$i회 AOT 캐시(코드 끔)    $(t -XX:AOTCache=/tmp/app.aot -XX:+UnlockDiagnosticVMOptions -XX:-AOTCodeCaching)"
done
echo "컴파일 건수: 없음 $(java -XX:+PrintCompilation -cp /tmp/app.jar AotApp | grep -cE '^ *[0-9]+ +[0-9]+ ') · 캐시 $(java -XX:AOTCache=/tmp/app.aot -XX:+PrintCompilation -cp /tmp/app.jar AotApp | grep -cE '^ *[0-9]+ +[0-9]+ ')"
