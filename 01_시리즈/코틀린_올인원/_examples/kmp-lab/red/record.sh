#!/bin/bash
# 45-04가 읽는 기록(golden/kmp-tests.txt)을 다시 만든다. 테스트를 고쳤으면 실행한다.
set -uo pipefail
cd "$(dirname "$0")"

run() {
    rm -rf build/test-results
    ../../gradlew -p . "$2" --tests "$1" --console=plain -q </dev/null > build/record.log 2>&1
    python3 - "$1" "$2" <<'P'
import glob, sys, xml.etree.ElementTree as xml
name, task = sys.argv[1:]
cases = [c for f in glob.glob(f"build/test-results/{task}/*.xml") for c in xml.parse(f).getroot().iter("testcase")]
for case in cases:
    failure = case.find("failure")
    text = "통과" if failure is None else "실패: " + failure.get("message").split("For async")[0].strip().splitlines()[0]
    print(f"{name} | {task} | {text}")
if not cases:
    print(f"{name} | {task} | 결과 없음")
P
}

mkdir -p build
{
    for test in RateLabelTest LostResultTest SlowTest; do
        for task in jvmTest jsNodeTest wasmJsNodeTest; do run "$test" "$task"; done
    done
} > ../../golden/kmp-tests.txt
