INSERT INTO users (email, password_hash, role)
VALUES (
    'user@example.com',
    '$2b$10$hL86WUGV.5jTT5uWolFeWuCvKNjCA.wa3g58TRkWn2O6uCtIQFBTG',
    'USER'
),
(
    'admin@example.com',
    '$2b$10$tvF7vXKvZOH6khzC7tBWT.6jBsMSn.RO.uFvnWOrBkaa5ekH1e/4a',
    'ADMIN'
)
ON CONFLICT (email) DO NOTHING;

INSERT INTO accounts (user_id, balance, currency)
SELECT u.id, 10000.00, 'USD'
FROM users u
WHERE u.email = 'user@example.com'
  AND NOT EXISTS (SELECT 1 FROM accounts a WHERE a.user_id = u.id);

INSERT INTO accounts (user_id, balance, currency)
SELECT u.id, 100000.00, 'USD'
FROM users u
WHERE u.email = 'admin@example.com'
  AND NOT EXISTS (SELECT 1 FROM accounts a WHERE a.user_id = u.id);
