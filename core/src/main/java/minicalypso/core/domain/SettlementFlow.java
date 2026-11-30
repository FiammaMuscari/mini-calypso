package minicalypso.core.domain;

import java.math.BigDecimal;

/**
 * Un movimiento que genera un trade al liquidar: plata (CASH) o titulos (SECURITY).
 * El producto sabe que flujos genera; el TransferEngine los convierte en transferencias.
 *
 * @param asset moneda (USD, ARS) o codigo del titulo (ISIN)
 */
public record SettlementFlow(FlowType type, FlowDirection direction, String asset, BigDecimal amount) {

    public enum FlowType { CASH, SECURITY }

    public enum FlowDirection { PAY, RECEIVE }
}
