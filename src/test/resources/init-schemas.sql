CREATE SCHEMA IF NOT EXISTS ops;
CREATE SCHEMA IF NOT EXISTS accounting;
CREATE SCHEMA IF NOT EXISTS core;
CREATE SCHEMA IF NOT EXISTS audit;
CREATE SCHEMA IF NOT EXISTS sales;

-- Adicionando tabelas necessárias com os tipos CORRETOS
CREATE TABLE IF NOT EXISTS accounting.payout (
    id UUID PRIMARY KEY,
    amount NUMERIC(38, 2) NOT NULL,
    completed_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6),
    merchant_id UUID NOT NULL,
    pix_key VARCHAR(255) NOT NULL,
    status VARCHAR(255) NOT NULL,
    external_reference VARCHAR(255) -- Deve ser VARCHAR
);
