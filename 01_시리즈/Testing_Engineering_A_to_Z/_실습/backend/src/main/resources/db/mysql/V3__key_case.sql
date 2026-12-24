-- MySQL은 기본으로 k1과 K1을 같은 글자로 봐요. 키는 글자 그대로 비교하기로 했어요
ALTER TABLE approval
    MODIFY idem_key VARCHAR(64)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL;
