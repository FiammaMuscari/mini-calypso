-- Datos de referencia del banco (ficticios).
INSERT INTO legal_entity (code, name) VALUES ('BANCO_CORRESPONSAL', 'Banco Corresponsal SA');
INSERT INTO legal_entity (code, name) VALUES ('IMPORTADORA_DEL_SUR', 'Importadora del Sur SRL');
INSERT INTO legal_entity (code, name) VALUES ('EXPORTADORA_PATAGONIA', 'Exportadora Patagonia SA');
INSERT INTO legal_entity (code, name) VALUES ('AGRO_PAMPA', 'Agro Pampa SA');
INSERT INTO legal_entity (code, name) VALUES ('TALLER_METALURGICO', 'Taller Metalurgico Norte SRL');
INSERT INTO legal_entity (code, name) VALUES ('PANADERIA_LA_ESPIGA', 'Panaderia La Espiga');

INSERT INTO book (name, description) VALUES ('TESORERIA', 'Mesa de tesoreria');
INSERT INTO book (name, description) VALUES ('PYMES', 'Banca pyme');

INSERT INTO bond (isin, issuer, currency, coupon_rate, maturity_date)
    VALUES ('AR0000000001', 'Tesoro Nacional (ficticio)', 'USD', 0.050000, DATE '2030-07-09');
INSERT INTO bond (isin, issuer, currency, coupon_rate, maturity_date)
    VALUES ('AR0000000002', 'Provincia del Sur (ficticio)', 'ARS', 0.320000, DATE '2028-03-15');
INSERT INTO bond (isin, issuer, currency, coupon_rate, maturity_date)
    VALUES ('AR0000000003', 'ON Energia Andina (ficticio)', 'USD', 0.075000, DATE '2029-05-20');
