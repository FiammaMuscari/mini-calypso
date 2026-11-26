package minicalypso.refdata;

/**
 * Contraparte (cliente, banco, fondo...). En Calypso real: com.calypso.tk.core.LegalEntity
 *
 * Tiene roles (CounterParty, Agent, ProcessingOrg), atributos y, en el modulo
 * de riesgo, limites de credito. Aca simplificamos: un segmento y un limite en USD.
 */
public class LegalEntity {
    private final String code;
    private final String name;
    private final String segment;          // SME (pyme), CORPORATE, BANK...
    private final double creditLimitUsd;

    public LegalEntity(String code, String name, String segment, double creditLimitUsd) {
        this.code = code;
        this.name = name;
        this.segment = segment;
        this.creditLimitUsd = creditLimitUsd;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getSegment() { return segment; }
    public double getCreditLimitUsd() { return creditLimitUsd; }
}
