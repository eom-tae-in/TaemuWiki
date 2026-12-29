ALTER TABLE notice ADD COLUMN category VARCHAR(20) DEFAULT '일반' NOT NULL;   -- 있던 행은 '일반'으로 채워요
ALTER TABLE notice ALTER COLUMN category DROP DEFAULT;                          -- 앞으로는 꼭 적게 해요
