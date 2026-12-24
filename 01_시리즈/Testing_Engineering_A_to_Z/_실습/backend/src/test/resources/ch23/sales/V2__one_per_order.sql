ALTER TABLE pass_sale ADD memo VARCHAR(40);
ALTER TABLE pass_sale ADD CONSTRAINT one_per_order UNIQUE (order_no);
