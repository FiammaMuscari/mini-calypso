package minicalypso;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Las verificaciones del modelo (paridad, cuotas, reglas, netting, contabilidad...). */
class DomainTest {

    @Test
    void domainChecksPass() {
        assertEquals(0, SelfTest.runAll(), "fallo alguna verificacion del dominio (ver la salida)");
    }
}
