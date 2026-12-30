# . ./run.sh   도구를 컨테이너에서 실행하는 짧은 이름들
crypto() { docker run --rm -v "$PWD:/w:ro" eclipse-temurin:25-jdk java /w/Crypto.java "$@"; }
box()    { docker run --rm -v "$PWD/keys:/k" -w /k nginx:1.29 "$@"; }
