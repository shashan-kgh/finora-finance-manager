-- Fictional FINORA demo records. Run once against a newly initialized, empty database.
-- All three accounts use the public demo password Demo@123.
PRAGMA foreign_keys = ON;
BEGIN IMMEDIATE;

INSERT INTO users (id, full_name, username, dob, email, phone, password_hash, password_salt) VALUES
(1, 'Demo Student 1', 'demo1', '2004-01-01', 'demo1@example.invalid', '0000000001', 'iETcdZOKElZSx/fktXmwu8NCjKkOTVlvoMYPqYDnfh8=', 'lyG54ciAUpMn8RbkjJaQZA=='),
(2, 'Demo Student 2', 'demo2', '2004-01-01', 'demo2@example.invalid', '0000000002', 'ahBdCrjQOnDVJhxAngwYO2lGN9yLZcINw1eLpRJ1iaI=', 'FKdcC5pO1WkiyAYtOagAEg=='),
(3, 'Demo Student 3', 'demo3', '2004-01-01', 'demo3@example.invalid', '0000000003', 'HXZl9spHWk+BhOSKckS/YZUqQNfmt03jnAmOXRXEg6I=', '4SligP5SJ7ZacZxCS8MBCg==');

-- Income and everyday expenses for the current month.
INSERT INTO transactions (user_id, type, title, amount, category, transaction_date, payment_method, description)
SELECT id, 'INCOME', 'Monthly allowance', 5000 + (id - 2) * 300, 'Allowance', date('now','localtime','start of month'), 'Bank Transfer', 'Demo income' FROM users;
INSERT INTO transactions (user_id, type, title, amount, category, transaction_date, payment_method, description)
SELECT id, 'EXPENSE', 'Campus meals', 450 + id * 50, 'Food', date('now','localtime'), 'UPI', 'Demo expense' FROM users;
INSERT INTO transactions (user_id, type, title, amount, category, transaction_date, payment_method, description)
SELECT id, 'EXPENSE', 'Bus pass', 250 + id * 25, 'Transport', date('now','localtime'), 'Cash', 'Demo expense' FROM users;
INSERT INTO transactions (user_id, type, title, amount, category, transaction_date, payment_method, description)
SELECT id, 'EXPENSE', 'Study materials', 350 + id * 30, 'Education', date('now','localtime'), 'UPI', 'Demo expense' FROM users;

-- Five prior months of transactions for the reports page.
WITH months(offset) AS (VALUES (1), (2), (3), (4), (5))
INSERT INTO transactions (user_id, type, title, amount, category, transaction_date, payment_method, description)
SELECT u.id, 'INCOME', 'Monthly allowance', 4600 + u.id * 200 + m.offset * 50, 'Allowance',
       date('now','localtime','start of month', '-' || m.offset || ' months'), 'Bank Transfer', 'Demo history'
FROM users u CROSS JOIN months m;
WITH months(offset) AS (VALUES (1), (2), (3), (4), (5))
INSERT INTO transactions (user_id, type, title, amount, category, transaction_date, payment_method, description)
SELECT u.id, 'EXPENSE', 'Monthly living costs', 1800 + u.id * 150 + m.offset * 90, 'Hostel and Rent',
       date('now','localtime','start of month', '-' || m.offset || ' months'), 'UPI', 'Demo history'
FROM users u CROSS JOIN months m;

INSERT INTO budgets (user_id, month, amount)
SELECT id, strftime('%Y-%m','now','localtime'), 3500 + id * 150 FROM users;
INSERT INTO daily_limits (user_id, amount)
SELECT id, 180 + id * 20 FROM users;
INSERT INTO savings_goals (user_id, name, target_amount, saved_amount, target_date) VALUES
(1, 'New laptop', 30000, 6500, date('now','localtime','+6 months')),
(2, 'Emergency fund', 10000, 2200, date('now','localtime','+4 months')),
(3, 'Course books', 4000, 950, date('now','localtime','+3 months'));
INSERT INTO user_settings (user_id, theme) VALUES (1,'light'), (2,'dark'), (3,'light');

-- Friendships and a pending friend request.
INSERT INTO friend_requests (sender_id, receiver_id, status) VALUES
(1,2,'ACCEPTED'), (1,3,'ACCEPTED'), (3,2,'PENDING');
INSERT INTO split_groups (id, user_id, name) VALUES (1,1,'Demo study group'), (2,2,'Demo lunch group');
INSERT INTO split_friends (group_id, name, friend_user_id) VALUES
(1,'Demo Student 2',2), (1,'Demo Student 3',3), (2,'Demo Student 1',1);

-- Two shared bills, with one paid share and other shares pending.
INSERT INTO transactions (id, user_id, type, title, amount, category, transaction_date, payment_method, description) VALUES
(101,1,'EXPENSE','Study group lunch',900,'Food',date('now','localtime'),'UPI','Demo shared bill'),
(102,2,'EXPENSE','Study group lunch',300,'Shared expense',date('now','localtime'),'Other','Demo paid share'),
(103,2,'EXPENSE','Group supplies',600,'Education',date('now','localtime'),'UPI','Demo shared bill');
INSERT INTO shared_expenses (id, group_id, title, total_amount, paid_by, expense_date, transaction_id) VALUES
(1,1,'Study group lunch',900,'Demo Student 1',date('now','localtime'),101),
(2,2,'Group supplies',600,'Demo Student 2',date('now','localtime'),103);
INSERT INTO expense_splits (shared_expense_id, friend_name, share_amount, settled, member_user_id) VALUES
(1,'Demo Student 1',300,1,1), (1,'Demo Student 2',300,1,2), (1,'Demo Student 3',300,0,3),
(2,'Demo Student 2',200,1,2), (2,'Demo Student 1',200,0,1), (2,'Demo Student 3',200,0,3);

-- Subscriptions showcase pending, awaiting confirmation and paid shares.
INSERT INTO transactions (id, user_id, type, title, amount, category, transaction_date, payment_method, description) VALUES
(104,1,'EXPENSE','Music streaming subscription',300,'Subscription',date('now','localtime'),'Other','Demo owner payment'),
(105,3,'EXPENSE','Video streaming subscription',400,'Subscription',date('now','localtime'),'Other','Demo owner payment'),
(106,3,'INCOME','Video streaming reimbursement',100,'Subscription Reimbursement',date('now','localtime'),'Other','Demo reimbursement'),
(107,1,'EXPENSE','Video streaming share',100,'Subscription',date('now','localtime'),'Other','Demo member payment');
INSERT INTO subscriptions (id, user_id, name, plan_name, monthly_cost, billing_frequency, next_date, participants, expense_transaction_id) VALUES
(1,1,'Music streaming','Family plan',300,'Monthly',date('now','localtime','+1 month'),'3',104),
(2,3,'Video streaming','Shared plan',400,'Monthly',date('now','localtime','+1 month'),'4',105);
INSERT INTO subscription_members (id, subscription_id, member_name, member_user_id, share_amount, payment_status, claimed_at, confirmed_at, owner_transaction_id, member_transaction_id) VALUES
(1,1,'Demo Student 1',1,100,'PAID',NULL,NULL,NULL,NULL),
(2,1,'Demo Student 2',2,100,'AWAITING',CURRENT_TIMESTAMP,NULL,NULL,NULL),
(3,1,'Demo Student 3',3,100,'PENDING',NULL,NULL,NULL,NULL),
(4,2,'Demo Student 3',3,100,'PAID',NULL,NULL,NULL,NULL),
(5,2,'Demo Student 1',1,100,'PAID',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,106,107),
(6,2,'Demo Student 2',2,100,'PENDING',NULL,NULL,NULL,NULL),
(7,2,'Demo Guest',NULL,100,'PENDING',NULL,NULL,NULL,NULL);
INSERT INTO subscription_payment_history (subscription_member_id, action, amount, note) VALUES
(2,'CLAIMED',100,'Demo payment claim'), (5,'CLAIMED',100,'Demo payment claim'), (5,'CONFIRMED',100,'Demo confirmed payment');

-- Debts and a partial repayment, including the corresponding cash movements.
INSERT INTO transactions (id, user_id, type, title, amount, category, transaction_date, payment_method, description) VALUES
(108,1,'EXPENSE','Money lent to Demo Student 2',600,'Debt - LENT',date('now','localtime'),'Other','Demo loan'),
(109,1,'INCOME','Debt repayment from Demo Student 2',200,'Debt Repayment',date('now','localtime'),'Other','Demo installment'),
(110,2,'INCOME','Money borrowed from Demo Student 3',300,'Debt - BORROWED',date('now','localtime'),'Other','Demo loan');
INSERT INTO debts (id, user_id, person_name, person_user_id, debt_type, total_amount, remaining_amount, due_date, description, status) VALUES
(1,1,'Demo Student 2',2,'LENT',600,400,date('now','localtime','+14 days'),'Demo textbook loan','PARTIALLY_PAID'),
(2,2,'Demo Student 3',3,'BORROWED',300,300,date('now','localtime','+10 days'),'Demo travel loan','OPEN');
INSERT INTO debt_payments (debt_id, amount, payment_date, transaction_id, status)
VALUES (1,200,date('now','localtime'),109,'CONFIRMED');

INSERT INTO notifications (user_id, message) VALUES
(2,'Friend request: @demo3 sent you a friend request.'),
(1,'Demo Student 2 reported paying 100 for Music streaming. Please confirm receipt.'),
(3,'You owe 300 to Demo Student 1 for Study group lunch.'),
(1,'You owe 200 to Demo Student 2 for Group supplies.'),
(3,'You owe 200 to Demo Student 2 for Group supplies.'),
(2,'A demo debt repayment was recorded.');

COMMIT;
