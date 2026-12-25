# 진짜 gRPC 서버와 고객을 내 컴퓨터에서 켜요. 처음에는 protoc와 라이브러리를 내려받아요.
cd "$(dirname "$0")/../grpc" || exit 2
mvn -q -B -ntp ${OFFLINE:+-o} process-classes 2>&1 | grep -v '^Picked'; [ "${PIPESTATUS[0]}" = 0 ] || exit 1
java -Dstdout.encoding=UTF-8 -Dfile.encoding=UTF-8 -cp "target/classes:$(cat target/run.path)" wire.Compare 2>&1 | grep -v '^Picked'
