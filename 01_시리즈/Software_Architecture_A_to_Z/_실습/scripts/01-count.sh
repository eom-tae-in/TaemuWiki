# 기준 코드(lab09)를 여섯 가지 단위로 세요. 이름은 다섯이 비슷해도 숫자는 저마다 달라요
cd "$(dirname "$0")/../lab09" || exit 2
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT; cp -r pom.xml src "$work"; (cd "$work" && mvn -q -B -ntp -DskipTests package) > /dev/null 2>&1
echo "자바 파일(시험 빼고)      $(find src/main/java -name '*.java' | wc -l)"
echo "꾸러미(package)           $(find src/main/java -name '*.java' -exec dirname {} \; | sort -u | wc -l)"
echo "업무 모듈                 $(find src/main/java/ride -mindepth 1 -maxdepth 1 -type d | wc -l)  ($(ls -d src/main/java/ride/*/ | xargs -n1 basename | xargs))"
echo "빌드 산출물(jar)          $(ls "$work"/target/*.jar | wc -l)  ($(basename "$work"/target/*.jar))"
echo "저장소(DB)                $(grep -rl 'EmbeddedDatabaseBuilder()' src/main/java | wc -l)"
