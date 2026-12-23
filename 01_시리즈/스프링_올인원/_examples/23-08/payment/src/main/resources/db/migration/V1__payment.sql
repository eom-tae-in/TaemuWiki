-- 카드 번호는 여기에도 없어요. 카드사가 준 열쇠(billing key)만 가져요
create table card (
    member_id   bigint primary key,
    billing_key varchar(100) not null
);

create table payment (
    order_id    bigint primary key,                                  -- 같은 주문은 한 줄. 두 번 와도 한 번
    member_id   bigint      not null,
    amount      integer     not null,
    wanted      varchar(10) not null check (wanted in ('PAY', 'CANCEL')),                               -- 바라는 상태
    status      varchar(10) not null check (status in ('REQUESTED', 'APPROVED', 'DECLINED', 'CANCELED')), -- 지금 상태
    reason      varchar(100),
    attempts    integer     not null default 0,
    next_try_at timestamptz not null default now(),
    traceparent varchar(55),                                         -- 이 결제를 시킨 주문의 추적 번호
    wanted_at   timestamptz not null default now()                    -- 언제부터 바랐나
);

-- 바라는 상태와 지금 상태가 다른 것만. 일꾼은 이 목록만 봐요
create index idx_payment_todo on payment (next_try_at)
    where (wanted = 'PAY' and status = 'REQUESTED') or (wanted = 'CANCEL' and status in ('REQUESTED', 'APPROVED'));

create table outbox (
    id          bigint generated always as identity primary key,
    topic       varchar(100) not null,
    msg_key     varchar(100) not null,
    payload     text         not null,
    traceparent varchar(55),
    created_at  timestamptz  not null default now(),
    sent_at     timestamptz
);
create index idx_outbox_waiting on outbox (id) where sent_at is null;
