# 09장: Gradle Wrapper가 도구의 버전과 해시를 저장소에 적어 두는 일, Maven과 Gradle이 도는 순서
. "$(dirname "$0")/../common.sh"; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; export GRADLE_USER_HOME=$TMP/home GRADLE_OPTS="-Dorg.gradle.daemon=false -Dorg.gradle.welcome=never"
D=${GRADLE_DIST:-$LAB/.runtime/gradle}; mkdir -p "$D" "$TMP/g"; V=9.2.1
[ -s "$D/gradle-$V-bin.zip" ] || curl -sSL -o "$D/gradle-$V-bin.zip" "https://services.gradle.org/distributions/gradle-$V-bin.zip" || exit 1
cd "$TMP/g"; mkdir -p src/main/java src/test/java; echo 'rootProject.name = "fee"' > settings.gradle.kts; echo 'plugins { java }' > build.gradle.kts; echo 'class Fee {}' > src/main/java/Fee.java
SUM=$(sha256sum "$D/gradle-$V-bin.zip" | cut -d' ' -f1)
gradle -q wrapper --gradle-distribution-url "file://$D/gradle-$V-bin.zip" --gradle-distribution-sha256-sum "$SUM" --no-validate-url 2>&1 | grep -v '^$' | head -3
say "[저장소에 함께 넣는 파일]"; find gradlew gradlew.bat gradle -type f | sort | sed 's/^/  /'
say; say "[gradle-wrapper.properties]"; grep -E '^distribution(Url|Sha256Sum)' gradle/wrapper/gradle-wrapper.properties | sed -E "s#file\\\\?:.*/#https\\\\://services.gradle.org/distributions/#; s/(=[0-9a-f]{12})[0-9a-f]+/\1…/; s/^/  /"
say; say "[누가 도나]"; say "  gradle     $(gradle --version | grep -E '^Gradle')  (이 컴퓨터에 깔린 것)"; say "  ./gradlew  $(./gradlew --version | grep -E '^Gradle')  (저장소에 적힌 것)"
say; say "[받은 파일의 해시가 적힌 것과 다르면]"; sed -i -E 's/(Sha256Sum=)..../\10000/' gradle/wrapper/gradle-wrapper.properties; rm -rf "$TMP/home"
./gradlew --version > bad.txt 2>&1; say "  종료 코드 $?"; grep -m1 -i 'verification' bad.txt | sed 's/.*RuntimeException: /  /'
