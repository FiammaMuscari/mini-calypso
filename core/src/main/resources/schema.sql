-- Esquema de la plataforma (core). Los datos de referencia los carga cada banco en refdata.sql.

CREATE TABLE legal_entity (
    code VARCHAR(40)  PRIMARY KEY,
    name VARCHAR(120) NOT NULL
);

CREATE TABLE book (
    name        VARCHAR(40) PRIMARY KEY,
    description VARCHAR(120)
);

CREATE TABLE bond (
    isin          VARCHAR(12)  PRIMARY KEY,
    issuer        VARCHAR(80)  NOT NULL,
    currency      CHAR(3)      NOT NULL,
    coupon_rate   DECIMAL(9,6) NOT NULL,
    maturity_date DATE         NOT NULL
);

CREATE SEQUENCE seq_trade START WITH 1001;
CREATE SEQUENCE seq_transfer START WITH 5001;
CREATE SEQUENCE seq_posting START WITH 1;

CREATE TABLE trade (
    trade_id      BIGINT        PRIMARY KEY,
    trade_version INT           NOT NULL,
    product_type  VARCHAR(20)   NOT NULL,
    product_key   VARCHAR(20)   NOT NULL,
    counterparty  VARCHAR(40)   NOT NULL REFERENCES legal_entity (code),
    book          VARCHAR(40)   NOT NULL REFERENCES book (name),
    direction     VARCHAR(4)    NOT NULL,
    quantity      DECIMAL(20,2) NOT NULL,
    price         DECIMAL(20,8) NOT NULL,
    currency      CHAR(3)       NOT NULL,
    trade_date    DATE          NOT NULL,
    settle_date   DATE          NOT NULL,
    status        VARCHAR(12)   NOT NULL
);
CREATE INDEX ix_trade_cpty_status ON trade (counterparty, status);

CREATE TABLE bo_transfer (
    transfer_id   BIGINT        PRIMARY KEY,
    trade_id      BIGINT        NOT NULL REFERENCES trade (trade_id),
    transfer_type VARCHAR(10)   NOT NULL,
    direction     VARCHAR(10)   NOT NULL,
    asset         VARCHAR(20)   NOT NULL,
    amount        DECIMAL(20,2) NOT NULL,
    value_date    DATE          NOT NULL,
    status        VARCHAR(12)   NOT NULL
);
CREATE INDEX ix_transfer_status_date ON bo_transfer (status, value_date);

CREATE TABLE bo_posting (
    posting_id     BIGINT        PRIMARY KEY,
    trade_id       BIGINT        NOT NULL,
    transfer_id    BIGINT,
    event_id       BIGINT        NOT NULL,
    event_type     VARCHAR(30)   NOT NULL,
    posting_date   DATE          NOT NULL,
    debit_account  VARCHAR(60)   NOT NULL,
    credit_account VARCHAR(60)   NOT NULL,
    currency       VARCHAR(12)   NOT NULL,
    amount         DECIMAL(20,2) NOT NULL,
    rule_name      VARCHAR(60)   NOT NULL,
    reversal_of    BIGINT
);
CREATE INDEX ix_posting_trade ON bo_posting (trade_id);

CREATE TABLE ps_event (
    event_id   BIGINT       PRIMARY KEY,
    event_type VARCHAR(30)  NOT NULL,
    trade_id   BIGINT       NOT NULL,
    detail     VARCHAR(200) NOT NULL
);

CREATE TABLE task_execution (
    execution_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_name    VARCHAR(60)  NOT NULL,
    val_date     DATE         NOT NULL,
    success      BOOLEAN      NOT NULL,
    summary      VARCHAR(500) NOT NULL
);
