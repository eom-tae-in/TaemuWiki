WITH actual AS (
    SELECT tenant_id, ride_id, rule_code, COUNT(*) AS n, SUM(points) AS total
    FROM grant_import
    GROUP BY tenant_id, ride_id, rule_code
), all_keys AS (
    SELECT tenant_id, ride_id, rule_code FROM reward_due
    UNION
    SELECT tenant_id, ride_id, rule_code FROM actual
)
SELECT k.tenant_id, k.ride_id, k.rule_code,
       d.expected_points, COALESCE(a.n, 0) AS grant_count,
       COALESCE(a.total, 0) AS granted_points
FROM all_keys k
LEFT JOIN reward_due d
  ON d.tenant_id = k.tenant_id AND d.ride_id = k.ride_id AND d.rule_code = k.rule_code
LEFT JOIN actual a
  ON a.tenant_id = k.tenant_id AND a.ride_id = k.ride_id AND a.rule_code = k.rule_code
WHERE d.tenant_id IS NULL OR COALESCE(a.n, 0) <> 1
   OR COALESCE(a.total, 0) <> d.expected_points
ORDER BY k.tenant_id, k.ride_id, k.rule_code;
