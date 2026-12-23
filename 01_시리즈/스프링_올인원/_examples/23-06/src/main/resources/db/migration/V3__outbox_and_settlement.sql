-- 보낼 편지함. 주문과 같은 트랜잭션으로 적어요
create table outbox (
    id         bigint generated always as identity primary key,
    event_id   uuid         not null,
    topic      varchar(100) not null,
    msg_key    varchar(100) not null,
    payload    text         not null,
    created_at timestamptz  not null default now(),
    sent_at    timestamptz                                           -- 비어 있으면 아직 안 보냄
);
create index idx_outbox_waiting on outbox (id) where sent_at is null;

create table point_history (
    order_id   bigint      not null,
    type       varchar(10) not null,                                 -- EARN, CANCEL
    member_id  bigint      not null references member (id),
    amount     integer     not null,
    created_at timestamptz not null default now(),
    primary key (order_id, type)                                     -- 같은 주문은 한 번만 쌓여요
);
create index idx_point_history_member on point_history (member_id);

create table notification (
    event_id   uuid         primary key,                             -- 같은 사건은 한 번만 알려요
    member_id  bigint       not null references member (id),
    message    varchar(200) not null,
    created_at timestamptz  not null default now()
);

create table settlement_line (
    order_id   bigint  primary key references orders (id),
    sales_date date    not null,
    amount     integer not null,
    fee        integer not null
);
create index idx_settlement_line_date on settlement_line (sales_date);

create table daily_settlement (
    sales_date date    primary key,
    orders     integer not null,
    amount     bigint  not null,
    fee        bigint  not null
);

create index idx_orders_ordered_at on orders (ordered_at);
