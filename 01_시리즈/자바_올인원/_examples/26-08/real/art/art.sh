#!/usr/bin/env bash
# ⑨ 안드로이드 시스템 이미지(redroid)에서 ART만 꺼내 OnArt를 실행해요. 화면도 에뮬레이터도 필요 없어요.
# 필요한 것: 리눅스, 도커, unzip, debugfs(e2fsprogs). 먼저 ../에서 mvn -q compile exec:exec 로 R8 도구를 build/에 받아 두세요.
# 실행: bash art.sh      (처음엔 이미지 세 개, 합쳐서 몇 GB를 받아요)
set -euo pipefail
cd "$(dirname "$0")"
R8=$(ls ../build/r8lib-*.jar); JDK=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
W=$(mktemp -d); trap 'docker rm -f java-lab-apex >/dev/null 2>&1 || true; rm -rf "$W"' EXIT
javac --release 21 -d "$W/cls" OnArt.java

# 컨테이너 안에서 도는 스크립트: ART가 찾는 폴더와 라이브러리 경로를 알려 주고 dalvikvm을 불러요
cat > "$W/run.sh" <<'S'
export ANDROID_ROOT=/system ANDROID_DATA=/data ANDROID_ART_ROOT=/apex/com.android.art ANDROID_I18N_ROOT=/apex/com.android.i18n ANDROID_TZDATA_ROOT=/apex/com.android.tzdata
A=/apex/com.android.art; F=/system/framework
if [ ! -d $A ]; then      # 안드로이드 9까지: ART가 /system 안에 그대로 있어요
  exec /system/bin/dalvikvm64 -Xbootclasspath:$F/core-oj.jar:$F/core-libart.jar:$F/conscrypt.jar:$F/okhttp.jar:$F/bouncycastle.jar:$F/apache-xml.jar -cp /w/$1 OnArt
fi
# 안드로이드 10부터: ART가 /apex 모듈로 옮겨졌고, 라이브러리 이름공간 설정(원래는 부팅 때 만들어요)이 있어야 해요
mkdir -p /linkerconfig /data/dalvik-cache
N="com_android_art com_android_i18n com_android_conscrypt com_android_runtime system"
{ echo "dir.lab = $A/bin"; echo "[lab]"; echo "additional.namespaces = $(echo $N | sed 's/ /,/g')"
  echo "namespace.default.isolated = false"; echo "namespace.default.visible = true"; echo "namespace.default.search.paths = /system/lib64"
  for d in $A/lib64 /apex/com.android.runtime/lib64/bionic /apex/com.android.*/lib64; do echo "namespace.default.search.paths += $d"; done
  for n in $N; do echo "namespace.$n.isolated = false"; echo "namespace.$n.visible = true"; echo "namespace.$n.links = default"; echo "namespace.$n.link.default.allow_all_shared_libs = true"; done
} > /linkerconfig/ld.config.txt
J=$A/javalib
exec $A/bin/dalvikvm64 -Xbootclasspath:$J/core-oj.jar:$J/core-libart.jar:$J/okhttp.jar:$J/bouncycastle.jar:$J/apache-xml.jar:/apex/com.android.i18n/javalib/core-icu4j.jar:/apex/com.android.conscrypt/javalib/conscrypt.jar -cp /w/$1 OnArt
S

for spec in "8.1.0 27" "14.0.0 34" "16.0.0 36"; do
  set -- $spec; IMG=redroid/redroid:$1-latest; B="$W/img$2"; mkdir -p "$W/dex$2" "$B/apex"
  java -cp "$R8" com.android.tools.r8.D8 --release --lib "$JDK" --min-api "$2" --output "$W/dex$2/app.jar" "$W"/cls/*.class 2>/dev/null
  echo "FROM $IMG" > "$B/Dockerfile"
  if [ "$2" -ge 29 ]; then
    echo "COPY apex /apex" >> "$B/Dockerfile"
    docker create --name java-lab-apex "$IMG" >/dev/null
    docker cp java-lab-apex:/system/apex "$W/sys$2" >/dev/null; docker rm java-lab-apex >/dev/null
    for m in art runtime i18n conscrypt tzdata os.statsd; do
      n=com.android.$m
      if [ -d "$W/sys$2/$n" ]; then cp -r "$W/sys$2/$n" "$B/apex/"
      else unzip -oq "$W/sys$2/$n.apex" apex_payload.img -d "$W"; mkdir "$B/apex/$n"; debugfs -R "rdump / $B/apex/$n" "$W/apex_payload.img" 2>/dev/null; fi
    done
    rm -rf "$W/sys$2"
  fi
  docker build -q -t "java-lab-art:$1" "$B" >/dev/null
  echo "── Android $1 (API $2), D8 --min-api $2"
  docker run --rm --entrypoint /system/bin/sh -v "$W:/w:ro" "java-lab-art:$1" /w/run.sh "dex$2/app.jar" 2>&1 | grep -v 'linker: Warning'
  docker rmi "java-lab-art:$1" >/dev/null
done
