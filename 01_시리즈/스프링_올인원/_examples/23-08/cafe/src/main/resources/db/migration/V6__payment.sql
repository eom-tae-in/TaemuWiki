alter table orders add column cancel_reason varchar(100);

-- 결제가 생기기 전의 주문은 계산대에서 이미 돈을 받았어요. 그대로 두면 "결제가 안 끝난 주문"으로 보고 모두 취소해 버려요
update orders set status = 'PAID' where status = 'ORDERED';

create index idx_orders_waiting on orders (ordered_at) where status = 'ORDERED';
