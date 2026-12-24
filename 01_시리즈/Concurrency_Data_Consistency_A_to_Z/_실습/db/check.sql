-- 사용 불가인데 그 번호의 승인이 정확히 한 건이 아닌 자전거
SELECT b.tenant_id, b.bike_id, b.version_no, COUNT(a.approval_id) AS matching
FROM bike AS b
LEFT JOIN approval AS a
  ON a.tenant_id = b.tenant_id
 AND a.bike_id = b.bike_id
 AND a.held_version = b.version_no
WHERE b.bike_state = 'HELD'
GROUP BY b.tenant_id, b.bike_id, b.version_no
HAVING COUNT(a.approval_id) <> 1;
-- 자전거보다 앞선 번호를 가진 승인, 또는 사용 가능인데 지금 번호의 승인이 있는 것
SELECT a.tenant_id, a.approval_id, a.bike_id, a.held_version
FROM approval AS a
JOIN bike AS b ON b.tenant_id = a.tenant_id AND b.bike_id = a.bike_id
WHERE a.held_version > b.version_no
   OR (a.held_version = b.version_no AND b.bike_state <> 'HELD');
