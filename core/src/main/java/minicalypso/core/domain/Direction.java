package minicalypso.core.domain;

/** Desde el punto de vista del banco: BUY = el banco compra. */
public enum Direction {
    BUY, SELL;

    public Direction opposite() {
        return this == BUY ? SELL : BUY;
    }
}
