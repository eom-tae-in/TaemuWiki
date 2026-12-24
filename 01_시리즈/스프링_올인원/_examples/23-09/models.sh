#!/bin/bash
# 대화 모델과 임베딩 모델을 받아요 (약 3.4GB)
set -euo pipefail
cd "$(dirname "$0")"
docker compose exec ollama ollama pull qwen3.5:4b
docker compose exec ollama ollama pull qwen3-embedding:0.6b
