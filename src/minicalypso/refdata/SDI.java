package minicalypso.refdata;

/**
 * Settlement Delivery Instruction: COMO y POR DONDE liquida una contraparte.
 * En Calypso real: com.calypso.tk.refdata.SettleDeliveryInstruction
 *
 * Ejemplo: "Banco Galicia liquida USD por SWIFT a la cuenta X en el agente Y".
 * Si una contraparte no tiene SDI para esa moneda, el back office no puede pagar.
 */
public class SDI {
    private final String counterparty;
    private final String currency;
    private final String method;   // ej: SWIFT, DIRECT
    private final String account;

    public SDI(String counterparty, String currency, String method, String account) {
        this.counterparty = counterparty;
        this.currency = currency;
        this.method = method;
        this.account = account;
    }

    public String getCounterparty() { return counterparty; }
    public String getCurrency() { return currency; }
    public String getMethod() { return method; }
    public String getAccount() { return account; }
}
