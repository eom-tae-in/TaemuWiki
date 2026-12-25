-- 밤마다 도는 정리. 1년에 한 번도 안 고쳤어요
UPDATE s52.point SET amount = 0, why = 'EXPIRED' WHERE amount > 0 AND why = 'OLD';
