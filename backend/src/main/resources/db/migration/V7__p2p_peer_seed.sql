INSERT INTO users (email, password_hash, role)
VALUES (
    'mltest@demo.com',
    '$2b$10$hL86WUGV.5jTT5uWolFeWuCvKNjCA.wa3g58TRkWn2O6uCtIQFBTG',
    'USER'
)
ON CONFLICT (email) DO NOTHING;

INSERT INTO accounts (user_id, balance, currency)
SELECT u.id, 10000.00, 'USD'
FROM users u
WHERE u.email = 'mltest@demo.com'
  AND NOT EXISTS (SELECT 1 FROM accounts a WHERE a.user_id = u.id);
