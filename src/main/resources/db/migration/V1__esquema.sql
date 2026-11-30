-- Usuarios y auditoria
CREATE TABLE app_user (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    username        VARCHAR(20)  NOT NULL UNIQUE,
    password_hash   VARCHAR(100) NOT NULL,
    user_role       VARCHAR(20)  NOT NULL,
    failed_attempts INT          NOT NULL DEFAULT 0,
    locked_until    TIMESTAMP WITH TIME ZONE
);

CREATE TABLE audit_event (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_time  TIMESTAMP WITH TIME ZONE NOT NULL,
    username    VARCHAR(40)  NOT NULL,
    action_name VARCHAR(60)  NOT NULL,
    detail      VARCHAR(500),
    outcome     VARCHAR(20)  NOT NULL
);
CREATE INDEX ix_audit_time ON audit_event (event_time);

-- Datos de referencia
CREATE TABLE legal_entity (
    code             VARCHAR(40)   PRIMARY KEY,
    name             VARCHAR(120)  NOT NULL,
    segment          VARCHAR(20),
    credit_limit_usd DECIMAL(18,2) NOT NULL
);

CREATE TABLE sdi (
    counterparty VARCHAR(40) NOT NULL,
    currency     CHAR(3)     NOT NULL,
    method       VARCHAR(30) NOT NULL,
    account      VARCHAR(60) NOT NULL,
    PRIMARY KEY (counterparty, currency)
);

-- Operaciones y back office (nombres parecidos a los de Calypso)
CREATE TABLE trade (
    trade_id      BIGINT        PRIMARY KEY,
    product_type  VARCHAR(20)   NOT NULL,
    counterparty  VARCHAR(40)   NOT NULL REFERENCES legal_entity (code),
    book          VARCHAR(30)   NOT NULL,
    currency      CHAR(3)       NOT NULL,
    notional      DECIMAL(18,2) NOT NULL,
    trade_date    DATE          NOT NULL,
    maturity_date DATE,
    status        VARCHAR(20)   NOT NULL,
    entered_by    VARCHAR(20),
    approver      VARCHAR(20),
    description   VARCHAR(300)
);
CREATE INDEX ix_trade_status ON trade (status);

CREATE TABLE bo_transfer (
    transfer_id   BIGINT        PRIMARY KEY,
    trade_id      BIGINT        NOT NULL,
    counterparty  VARCHAR(40)   NOT NULL,
    direction     VARCHAR(10)   NOT NULL,
    transfer_type VARCHAR(20)   NOT NULL,
    currency      CHAR(3)       NOT NULL,
    amount        DECIMAL(18,2) NOT NULL,
    value_date    DATE          NOT NULL,
    method        VARCHAR(30),
    status        VARCHAR(20)   NOT NULL,
    netted_into   BIGINT
);
CREATE INDEX ix_transfer_trade ON bo_transfer (trade_id);
CREATE INDEX ix_transfer_status_date ON bo_transfer (status, value_date);

CREATE TABLE bo_message (
    message_id   BIGINT       PRIMARY KEY,
    trade_id     BIGINT,
    transfer_id  BIGINT,
    message_type VARCHAR(30)  NOT NULL,
    receiver     VARCHAR(80),
    status       VARCHAR(20)  NOT NULL,
    body         VARCHAR(2000)
);

CREATE TABLE bo_posting (
    posting_id     BIGINT        PRIMARY KEY,
    transfer_id    BIGINT,
    posting_date   DATE          NOT NULL,
    debit_account  VARCHAR(60)   NOT NULL,
    credit_account VARCHAR(60)   NOT NULL,
    currency       CHAR(3)       NOT NULL,
    amount         DECIMAL(18,2) NOT NULL,
    description    VARCHAR(200)
);
