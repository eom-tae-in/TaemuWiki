-- 지갑. 점수를 바꿀 때마다 버전이 하나씩 올라요
CREATE TABLE wallet (
    tenant_id VARCHAR(8) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    points INTEGER NOT NULL,
    version_no INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, rider_id)
);
-- 받은 이벤트마다 한 줄. 같은 이벤트가 다시 온 것을 알아봐요
CREATE TABLE inbox (
    tenant_id VARCHAR(8) NOT NULL,
    consumer_name VARCHAR(24) NOT NULL,
    event_id VARCHAR(24) NOT NULL,
    meaning VARCHAR(200) NOT NULL,
    PRIMARY KEY (tenant_id, consumer_name, event_id)
);
-- 지급마다 한 줄. 이벤트 번호가 달라도 같은 대여의 같은 보상은 한 번이에요
CREATE TABLE reward_grant (
    tenant_id VARCHAR(8) NOT NULL,
    ride_id VARCHAR(24) NOT NULL,
    rule_code VARCHAR(16) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    points INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, ride_id, rule_code)
);
-- 번호는 같은데 내용이 다른 이벤트. 사람이 확인해요
CREATE TABLE event_conflict (
    tenant_id VARCHAR(8) NOT NULL,
    event_id VARCHAR(24) NOT NULL,
    first_meaning VARCHAR(200) NOT NULL,
    second_meaning VARCHAR(200) NOT NULL
);
