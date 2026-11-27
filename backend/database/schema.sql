-- Fido Savings PostgreSQL Normalized Database Schema
-- Currency: Malawian Kwacha (MWK) - Strictly NUMERIC(18,2), never floating point!

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(120) NOT NULL,
    phone_number VARCHAR(20) NOT NULL UNIQUE,
    member_code VARCHAR(30) NOT NULL UNIQUE,
    email VARCHAR(160),
    password_hash TEXT NOT NULL,
    password_salt TEXT NOT NULL,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    fcm_device_token TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE savings_groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(140) NOT NULL,
    group_code VARCHAR(32) NOT NULL UNIQUE,
    description TEXT,
    location VARCHAR(120) NOT NULL,
    contribution_frequency VARCHAR(20) NOT NULL CHECK (contribution_frequency IN ('WEEKLY', 'BIWEEKLY', 'MONTHLY')),
    default_contribution_amount NUMERIC(18,2) NOT NULL CHECK (default_contribution_amount > 0),
    default_interest_rate NUMERIC(5,2) NOT NULL CHECK (default_interest_rate >= 0 AND default_interest_rate <= 100),
    loan_max_multiplier INT NOT NULL DEFAULT 3 CHECK (loan_max_multiplier BETWEEN 1 AND 10),
    currency CHAR(3) NOT NULL DEFAULT 'MWK',
    created_by_user_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE group_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES savings_groups(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    member_number VARCHAR(30) NOT NULL,
    roles TEXT[] NOT NULL DEFAULT ARRAY['MEMBER'],
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REMOVED')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (group_id, user_id)
);

CREATE INDEX idx_group_members_group_id ON group_members(group_id);
CREATE INDEX idx_group_members_user_id ON group_members(user_id);

CREATE TABLE contribution_types (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES savings_groups(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    description TEXT,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (group_id, name)
);

CREATE TABLE contributions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES savings_groups(id),
    member_id UUID NOT NULL REFERENCES group_members(id),
    contribution_type_id UUID NOT NULL REFERENCES contribution_types(id),
    amount NUMERIC(18,2) NOT NULL CHECK (amount <> 0),
    transaction_date TIMESTAMPTZ NOT NULL,
    description VARCHAR(250),
    recorded_by_user_id UUID NOT NULL REFERENCES users(id),
    client_transaction_id UUID NOT NULL UNIQUE,
    is_reversal BOOLEAN NOT NULL DEFAULT FALSE,
    reversed_contribution_id UUID REFERENCES contributions(id),
    version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_contributions_group_date ON contributions(group_id, transaction_date DESC);
CREATE INDEX idx_contributions_member ON contributions(member_id);

CREATE TABLE loan_applications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES savings_groups(id),
    member_id UUID NOT NULL REFERENCES group_members(id),
    requested_amount NUMERIC(18,2) NOT NULL CHECK (requested_amount > 0),
    purpose VARCHAR(250) NOT NULL,
    duration_months INT NOT NULL CHECK (duration_months BETWEEN 1 AND 24),
    proposed_interest_rate NUMERIC(5,2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    reviewed_by_user_id UUID REFERENCES users(id),
    review_note VARCHAR(250),
    reviewed_at TIMESTAMPTZ,
    client_transaction_id UUID NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_loan_apps_group_status ON loan_applications(group_id, status);

CREATE TABLE loans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID NOT NULL UNIQUE REFERENCES loan_applications(id),
    group_id UUID NOT NULL REFERENCES savings_groups(id),
    member_id UUID NOT NULL REFERENCES group_members(id),
    principal_amount NUMERIC(18,2) NOT NULL CHECK (principal_amount > 0),
    interest_rate NUMERIC(5,2) NOT NULL CHECK (interest_rate >= 0),
    total_payable NUMERIC(18,2) NOT NULL CHECK (total_payable >= principal_amount),
    amount_repaid NUMERIC(18,2) NOT NULL DEFAULT 0.00 CHECK (amount_repaid >= 0),
    outstanding_balance NUMERIC(18,2) NOT NULL CHECK (outstanding_balance >= 0),
    duration_months INT NOT NULL,
    disbursed_date TIMESTAMPTZ NOT NULL,
    due_date TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PAID', 'OVERDUE')),
    approved_by_user_id UUID NOT NULL REFERENCES users(id),
    version INT NOT NULL DEFAULT 1
);

CREATE INDEX idx_loans_group_status ON loans(group_id, status);

CREATE TABLE loan_repayments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    loan_id UUID NOT NULL REFERENCES loans(id),
    group_id UUID NOT NULL REFERENCES savings_groups(id),
    member_id UUID NOT NULL REFERENCES group_members(id),
    amount NUMERIC(18,2) NOT NULL CHECK (amount <> 0),
    payment_date TIMESTAMPTZ NOT NULL,
    notes VARCHAR(250),
    recorded_by_user_id UUID NOT NULL REFERENCES users(id),
    client_transaction_id UUID NOT NULL UNIQUE,
    is_reversal BOOLEAN NOT NULL DEFAULT FALSE,
    reversed_repayment_id UUID REFERENCES loan_repayments(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_repayments_loan ON loan_repayments(loan_id);

CREATE TABLE meetings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES savings_groups(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    meeting_date TIMESTAMPTZ NOT NULL,
    venue VARCHAR(160) NOT NULL,
    agenda TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED')),
    created_by_user_id UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE meeting_attendance (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    meeting_id UUID NOT NULL REFERENCES meetings(id) ON DELETE CASCADE,
    member_id UUID NOT NULL REFERENCES group_members(id) ON DELETE CASCADE,
    is_present BOOLEAN NOT NULL,
    notes VARCHAR(200),
    UNIQUE (meeting_id, member_id)
);

CREATE TABLE meeting_minutes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    meeting_id UUID NOT NULL REFERENCES meetings(id) ON DELETE CASCADE,
    summary TEXT NOT NULL,
    decisions TEXT NOT NULL,
    approved_financial_activities TEXT,
    recorded_by_user_id UUID NOT NULL REFERENCES users(id),
    recorded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    group_id UUID REFERENCES savings_groups(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    message TEXT NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_user ON notifications(user_id, is_read, created_at DESC);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES savings_groups(id),
    actor_user_id UUID NOT NULL REFERENCES users(id),
    action VARCHAR(60) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id UUID NOT NULL,
    details TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_group_time ON audit_logs(group_id, created_at DESC);
