#!/bin/bash
# 출입증에 서명할 개인 키를 만들어요. 저장소에는 올리지 않아요
set -euo pipefail
cd "$(dirname "$0")"; mkdir -p keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out keys/local.pem 2>/dev/null
echo "keys/local.pem을 만들었어요"
