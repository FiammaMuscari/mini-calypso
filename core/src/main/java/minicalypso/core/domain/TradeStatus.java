package minicalypso.core.domain;

/** Estados del workflow de un trade. NONE es el estado antes de guardarlo. */
public enum TradeStatus {
    NONE, PENDING, VERIFIED, CANCELED
}
