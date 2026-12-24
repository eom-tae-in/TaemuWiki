#!/bin/bash
# 24장의 복제본이 원본에 붙을 수 있게 해요. 실습 컨테이너 안에서만 써요
echo "host replication all all scram-sha-256" >> "$PGDATA/pg_hba.conf"
