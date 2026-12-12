INSERT INTO test_cases
    (id, title, steps, expected_result, status, created_at, updated_at, automation_class_name, automation_test_name)
VALUES
    ('11111111-1111-4111-8111-111111111111',
     'Aplicar cupom válido',
     '["Abra um carrinho com produto.", "Informe o cupom DEMO10 e aplique."]',
     'O total é atualizado com 10% de desconto.',
     'ACTIVE', '2026-01-15T13:00:00Z', '2026-01-15T13:00:00Z', 'CheckoutTest', 'appliesValidCoupon'),
    ('22222222-2222-4222-8222-222222222222',
     'Recusar cupom expirado',
     '["Abra um carrinho com produto.", "Informe o cupom VENCIDO e aplique."]',
     'O sistema informa que o cupom expirou e mantém o total.',
     'ACTIVE', '2026-01-15T13:00:00Z', '2026-01-15T13:00:00Z', 'CheckoutTest', 'rejectsExpiredCoupon')
ON CONFLICT (id) DO NOTHING;
