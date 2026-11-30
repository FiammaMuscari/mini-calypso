# mini-calypso · Book Pymes

Simulación en **Java puro** (sin dependencias) de cómo funciona por dentro una plataforma de Capital Markets al estilo **Calypso**. Cubre el ciclo de vida de una operación, desde que la carga la mesa hasta el asiento contable, aplicado a **soluciones típicas que un banco le ofrece a una pyme**.

> Proyecto de estudio. **No es Calypso** ni está afiliado a Calypso o a Nasdaq: su código y su documentación son propietarios. Los nombres de las clases imitan a los reales para que resulten familiares al ver código de un proyecto de verdad. Banco, clientes, tasas y cotizaciones son **ficticios**.

---

## Índice

1. [Cómo correrlo](#cómo-correrlo)
2. [Qué hace, en una imagen](#qué-hace-en-una-imagen)
3. [Soluciones para pymes](#soluciones-para-pymes)
4. [Arquitectura y equivalencias con Calypso](#arquitectura-y-equivalencias-con-calypso)
5. [Workflow y reglas](#workflow-y-reglas)
6. [Productos y cuentas](#productos-y-cuentas)
7. [Cierre del día (EOD)](#cierre-del-día-eod)
8. [Tests](#tests)
9. [Ejercicios para practicar](#ejercicios-para-practicar)
10. [SQL equivalente](#sql-equivalente)
11. [Glosario](#glosario)

---

## Cómo correrlo

**Sin instalar nada:** abrí [`simulador/index.html`](simulador/index.html) en el navegador. Es una versión interactiva en JavaScript con la misma lógica, con recorrido guiado y explicaciones en cada pantalla. Además trae:

- **Contabilidad:** 13 actos económicos (plazo fijo, devengado, préstamo, previsión, spot, forward, MTM, netting, revaluación, contraasiento) con su asiento de debe y haber, el objeto que lo genera en Calypso y el balance de sumas y saldos de la demo.

Para la versión Java hace falta un **JDK 11 o superior**. En Windows:

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
```

| Comando | Qué hace |
|---|---|
| `./run.ps1 --web` | **Dashboard interactivo** en http://localhost:8080, con login (ver [Seguridad](#seguridad)) |
| `./run.ps1` | Demo completa por consola (un mes de operaciones) |
| `./run.ps1 --test` | Tests automáticos (negocio y seguridad) |
| `./run.ps1 --snapshot snapshot/index.html` | Corre la demo y guarda el dashboard como HTML estático |

En Linux o macOS se usa `./run.sh` con los mismos argumentos.

Sin instalar nada: cada push corre los tests y la demo en **GitHub Actions**. En la pestaña *Actions*, el artefacto `dashboard-snapshot` trae el dashboard renderizado.

### Recorrido sugerido por el dashboard

1. **Ejecutar** "Cobertura de importación": el forward queda VERIFIED y aparecen 2 transfers y una confirmación.
2. **Ejecutar** "Cobertura de exportación": queda PENDING porque supera el umbral. Tocá **Aprobar (supervisor)** y después **VERIFY**.
3. **Ejecutar** "Primera compra de dólares": falla porque no hay SDI en USD. Tocá **Cargar SDI USD** y después **VERIFY**.
4. **Ejecutar** "Préstamo" y luego "Segundo préstamo": el segundo choca contra el límite de crédito (mirá la barra).
5. **Devaluación 10%**: mirá cómo cambia el NPV de los forwards.
6. **EOD +1 día** varias veces: netting, liquidaciones, órdenes de pago (MT103) y asientos contables.

---

## Qué hace, en una imagen

```
 MESA (front office)            DATA SERVER                        ENGINES (back office)
 ───────────────────            ───────────                        ─────────────────────
 carga Trade ──NEW─────────────▶ Workflow NONE → PENDING
                                 guarda + publica PSEventTrade

 verifica ────VERIFY───────────▶ Workflow PENDING → VERIFIED
                                 reglas: CheckSDI
                                         CheckApproval     (four-eyes)
                                         CheckCreditLimit  (límite pyme)
                                         SetSegment        (keyword)
                                 ¿alguna falla? → queda PENDING
                                 todas OK → publica ───────────────▶ TransferEngine: cashflows → BOTransfers
                                                                    MessageEngine:  CONFIRMATION al cliente

 cliente firma ─CONFIRM────────▶ VERIFIED → CONFIRMED ─────────────▶ MessageEngine: confirmación → ACK

 BATCH NOCTURNO (Scheduled Tasks)
   MarkToMarket ─▶ Pricers + PricingEnv → NPV / devengado
   Netting      ─▶ mismos cliente+moneda+fecha → 1 transfer neto
   Settlement   ─▶ transfers con fecha valor ≤ hoy → SETTLED ─────▶ AccountingEngine: asiento Debe/Haber
                                                                    MessageEngine:    MT103 / transferencia local
   Maturity     ─▶ trades vencidos → MATURED (liberan límite)
```

---

## Soluciones para pymes

Cada escenario es un botón del dashboard ([`SmeScenarios`](src/minicalypso/sme/SmeScenarios.java)). Algunos están pensados para **fallar** y mostrar cómo actúan los controles.

| Cliente | Necesidad | Solución | Qué enseña |
|---|---|---|---|
| Importadora del Sur | Pagar USD 50.000 en 90 días sin riesgo de suba del dólar | **FX Forward** de compra a 90 días | Paridad de tasas: el forward es más caro que el spot |
| Importadora del Sur | Pagar hoy una factura de USD 10.000 | **FX Spot** (T+2) | Al liquidar sale una orden de pago **MT103** por SWIFT |
| Exportadora Patagonia | Asegurar el cambio de USD 80.000 que cobra en 60 días | **FX Forward** de venta | Supera USD 75.000 → requiere **aprobación de supervisor** |
| Panadería La Espiga | Hacer rendir ARS 20M que le sobran | **Plazo fijo** 30 días, 32% TNA | No consume límite: el deudor es el banco |
| Taller Metalúrgico | ARS 60M para una máquina, en 6 cuotas | **Préstamo** sistema alemán | 13 transfers; el netting une capital + interés de cada cuota |
| Taller Metalúrgico | Otro préstamo de ARS 80M | Préstamo 12 cuotas | **Rechazado** por límite de crédito |
| Café El Puerto | Primera compra de USD 5.000 | FX Spot | **Rechazado** por falta de SDI en USD hasta que back office la carga |
| Exportadora Patagonia | Cobra USD 30.000 y paga USD 12.000 el mismo día | Dos FX Spot | **Netting**: un solo transfer de USD 18.000 |

Además, [`data/trades.csv`](data/trades.csv) se importa con el `ImportTradesTask` (carga masiva). Tiene dos líneas con errores a propósito para mostrar que el proceso no se corta.

---

## Arquitectura y equivalencias con Calypso

```
src/minicalypso/
├── core/         Trade, Status, AppLog
├── product/      Product (abstracto), FXForward, TermDeposit, Loan, Cashflow
├── refdata/      LegalEntity, SDI
├── marketdata/   PricingEnv (spot + tasas → forward)
├── pricer/       Pricer, PricerFXForward, PricerTermDeposit, PricerLoan, Pricers
├── service/      DSConnection (el "Data Server")
├── event/        PSEvent, PSEventTrade, PSEventTransfer, EventServer
├── workflow/     WorkflowEngine, WorkflowRule, rule/*
├── engine/       TransferEngine, MessageEngine, AccountingEngine
├── bo/           BOTransfer, BOMessage, BOPosting
├── scheduling/   ScheduledTask + MTM, Netting, Settlement, Maturity, Exposure, Import
├── sme/          TradeFactory, SmeScenarios
├── app/          Bootstrap (configuración), Operations, DemoScript
├── web/          DashboardServer (HttpServer del JDK), DashboardPage, LoginPage
│   └── security/ usuarios y roles, claves PBKDF2, sesiones, permisos, validación
├── Main.java     modos: consola / --web / --snapshot / --test
└── SelfTest.java
```

| En este repo | En Calypso real | Para qué sirve |
|---|---|---|
| `core.Trade` | `com.calypso.tk.core.Trade` | El "sobre" de la operación: contraparte, book, status, keywords |
| `product.*` | `com.calypso.tk.product.*` | Lo específico de cada operación y sus cashflows |
| `refdata.LegalEntity` | `LegalEntity` | Clientes, con segmento y límite |
| `refdata.SDI` | `SettleDeliveryInstruction` | Cómo y dónde liquida cada cliente en cada moneda |
| `marketdata.PricingEnv` | `PricingEnv` + `QuoteSet` + curvas | Datos de mercado para valuar |
| `pricer.*` | `Pricer*` | Calculan los Pricer Measures (NPV, accrual…) |
| `service.DSConnection` | `DSConnection` → `getRemoteTrade()`, `getRemoteBO()`… | Acceso a todo lo persistido |
| `event.*` | `PSEvent*` + Event Server | Publish/subscribe entre procesos |
| `workflow.WorkflowRule` | `WfTradeRule` | **Lo que más se programa en un proyecto Calypso** |
| `engine.*` | TransferEngine, MessageEngine, AccountingEngine | Procesos que reaccionan a eventos |
| `bo.*` | `BOTransfer`, `BOMessage`, `BOPosting` | Objetos de back office |
| `scheduling.*` | `ScheduledTask` | Batch: EOD, reportes, cargas |

Decisiones de diseño:
- **El producto no sabe valuarse.** Eso es del `Pricer`, igual que en Calypso. Así se puede cambiar el modelo de valuación sin tocar el producto.
- **Todo pasa por el workflow.** Ningún código cambia un status a mano: se aplica una acción y las reglas deciden.
- **Comunicación por eventos.** Los engines no se conocen entre sí. El `TransferEngine` no sabe que existe la contabilidad: publica y el `AccountingEngine` reacciona.

---

## Workflow y reglas

| Desde | Acción | Hasta | Reglas |
|---|---|---|---|
| NONE | NEW | PENDING | — |
| PENDING | VERIFY | VERIFIED | CheckSDI, CheckApproval, CheckCreditLimit, SetSegment |
| VERIFIED | CONFIRM | CONFIRMED | — |
| PENDING / VERIFIED / CONFIRMED | CANCEL | CANCELED | — |
| VERIFIED / CONFIRMED | MATURE | MATURED | — (lo aplica el `MaturityTask`) |

Una regla tiene dos métodos:

```java
public interface WorkflowRule {
    boolean check(Trade trade, List<String> errors); // valida; si devuelve false, la acción se rechaza
    void update(Trade trade);                       // modifica; solo corre si TODOS los check pasaron
}
```

Ejemplo real del repo, [`CheckCreditLimitTradeRule`](src/minicalypso/workflow/rule/CheckCreditLimitTradeRule.java):

```java
double current = ds.exposureUsd(trade.getCounterparty());
double added = ds.getPricingEnv().toUsd(trade.getNotional(), trade.getCurrency());
if (current + added > le.getCreditLimitUsd()) {
    errors.add("CheckCreditLimit: exposicion ... supera el limite ...");
    return false;
}
```

---

## Productos y cuentas

**FX Forward** ([`FXForward`](src/minicalypso/product/FXForward.java), [`PricerFXForward`](src/minicalypso/pricer/PricerFXForward.java))
- Forward de mercado: `F = spot × (1 + r_ARS × t) / (1 + r_USD × t)`. Con 32% en pesos contra 4,5% en dólares, el dólar a 90 días sale bastante más caro que hoy.
- El banco cobra un margen del 0,3% sobre el mercado ([`TradeFactory`](src/minicalypso/sme/TradeFactory.java)).
- NPV desde el banco: si vendió dólares a `K`, `NPV = (K − F) × monto`. Si el peso se devalúa, `F` sube, el banco pierde y el **importador ganó la cobertura**.

**Plazo fijo** ([`TermDeposit`](src/minicalypso/product/TermDeposit.java))
- `interés = capital × TNA × días / 365` (convención ACT/365).
- Cashflows: el banco cobra el capital al inicio y paga capital + interés al vencimiento.

**Préstamo** ([`Loan`](src/minicalypso/product/Loan.java))
- **Sistema alemán:** capital en partes iguales; el interés se calcula sobre el saldo, así que las cuotas bajan.
- Genera desembolso + (capital + interés) × N cuotas = `1 + 2N` cashflows.

---

## Cierre del día (EOD)

`Operations.endOfDay(n)` corre, por cada día:

1. **MarkToMarketTask**: valúa los trades vivos y guarda NPV y devengado.
2. **NettingTask**: agrupa transfers pendientes por cliente, moneda y fecha.
3. **SettlementTask**: liquida lo que vence hoy. Eso dispara asientos y órdenes de pago.
4. **MaturityTask**: vence los trades terminados, que liberan límite.
5. Avanza la fecha valor.

El orden importa. Si la liquidación corriera antes que el netting, se pagarían los brutos.

---

## Seguridad

El dashboard (`--web`) maneja operaciones como lo haría un sistema bancario, así que la API está protegida:

| Control | Cómo |
|---|---|
| Acceso | Solo escucha en `127.0.0.1` y valida el header `Host` (evita DNS rebinding). |
| Login | Usuario y clave. Las claves se guardan con PBKDF2-HMAC-SHA256 (210.000 iteraciones, sal al azar) y se comparan en tiempo constante. |
| Fuerza bruta | 5 intentos fallidos bloquean el usuario 5 minutos. El mismo mensaje para usuario inexistente o clave mala. |
| Claves | No están en el código. Se leen de `MC_PASS_OPERADOR`, `MC_PASS_BACKOFFICE`, `MC_PASS_SUPERVISORA` y `MC_PASS_ADMIN` (mínimo 12 caracteres) o se generan al azar al arrancar y se muestran una sola vez en la consola. |
| Sesión | Id de 256 bits en cookie `HttpOnly` y `SameSite=Strict`. Vence a los 15 minutos sin uso o a las 8 horas. Se renueva en cada login. |
| CSRF | Token por sesión en cada POST y control del header `Origin`. |
| Permisos | Cada ruta tiene sus roles ([`AccessPolicy`](src/minicalypso/web/security/AccessPolicy.java)). Lo que no está en la tabla se rechaza. |
| Cuatro ojos | Quien carga una operación no puede aprobarla ni verificarla. Aprobar es solo de la supervisora, ni el admin puede. |
| Entradas | Cada dato se valida (números con rango, listas cerradas de acciones, tareas, clientes y escenarios). Body de 16 KB como máximo. |
| Salida | Todo se escapa al mostrarlo. Headers `Content-Security-Policy`, `X-Frame-Options`, `nosniff`, `no-store`. |
| Auditoría | Cada login, acción y rechazo queda en el log con el usuario. Los errores internos no se muestran al usuario. |

Roles: `operador` (carga operaciones), `backoffice` (verifica, SDI, tareas y cierres), `supervisora` (aprueba), `admin` (mercado, demo, reinicio).

Para fijar las claves en vez de generarlas:

```powershell
$env:MC_PASS_OPERADOR="una-clave-larga-1"; $env:MC_PASS_BACKOFFICE="una-clave-larga-2"; $env:MC_PASS_SUPERVISORA="una-clave-larga-3"; $env:MC_PASS_ADMIN="una-clave-larga-4"; ./run.ps1 --web
```

Límite conocido: el servidor usa HTTP sin TLS porque solo atiende en la propia computadora. Para exponerlo en una red habría que ponerlo detrás de HTTPS y agregar `Secure` a la cookie.

---

## Tests

[`SelfTest`](src/minicalypso/SelfTest.java) corre sin librerías externas. Negocio: paridad de tasas, cuotas del préstamo, rechazos por SDI, aprobación y límite, netting (neto USD 18.000), liquidación con MT103 y asientos, efecto de una devaluación en el NPV, cancelación, vencimiento del plazo fijo e importación de CSV con errores. Seguridad: login y bloqueo, vencimiento de sesión, token CSRF, permisos por rol, validación de entradas, escape de HTML y control de cuatro ojos.

```powershell
./run.ps1 --test
```

---

## Ejercicios para practicar

Son típicos de los primeros días en un proyecto Calypso:

1. **Regla nueva:** `CheckSettleDateTradeRule`, que rechace VERIFY si la fecha de liquidación cae sábado o domingo.
2. **Regla con update:** al verificar, poner la keyword `RiskBucket` = `ALTO` si el uso del límite supera el 80%.
3. **Workflow:** agregar la acción `AMEND` (PENDING → PENDING) que permita cambiar el monto, y que solo la puedan aplicar trades sin transfers.
4. **Engine:** `LimitAlertEngine`, que escuche trades y loguee una alerta cuando un cliente pase el 90% de su límite.
5. **Pricer:** descontar el NPV del forward con la tasa en pesos (`NPV / (1 + r × t)`).
6. **Producto nuevo:** `Cheque descontado` (el banco adelanta el valor de un cheque a 60 días cobrando una tasa).
7. **Scheduled task:** `ClientStatementTask`, que genere un extracto por cliente con sus transfers liquidados del mes.
8. **Debugging:** un transfer quedó PENDING con fecha valor de ayer. ¿Qué mirarías? (log del EOD, status del trade, netting, SDI…)

---

## SQL equivalente

Tablas simplificadas, parecidas a las reales (`trade`, `bo_transfer`):

```sql
CREATE TABLE trade (
  trade_id INT PRIMARY KEY, product_type VARCHAR(20), counterparty VARCHAR(50),
  book VARCHAR(30), currency CHAR(3), notional DECIMAL(18,2),
  trade_date DATE, maturity_date DATE, status VARCHAR(20)
);
CREATE TABLE bo_transfer (
  transfer_id INT PRIMARY KEY, trade_id INT, counterparty VARCHAR(50),
  direction VARCHAR(10), transfer_type VARCHAR(20), currency CHAR(3),
  amount DECIMAL(18,2), value_date DATE, status VARCHAR(20), netted_into INT
);
```

```sql
-- 1) Exposición por cliente (lo que hace ExposureReportTask, en moneda original)
SELECT counterparty, currency, SUM(notional) AS exposicion
FROM trade
WHERE status IN ('VERIFIED','CONFIRMED') AND product_type <> 'TermDeposit'
GROUP BY counterparty, currency;

-- 2) Trades verificados SIN transfers (algo falló en el TransferEngine)
SELECT t.trade_id, t.counterparty
FROM trade t
LEFT JOIN bo_transfer x ON x.trade_id = t.trade_id
WHERE t.status IN ('VERIFIED','CONFIRMED') AND x.transfer_id IS NULL;

-- 3) Transfers vencidos que no se liquidaron (para el debugging del ejercicio 8)
SELECT * FROM bo_transfer
WHERE status = 'PENDING' AND value_date < CURRENT_DATE;

-- 4) Neto por cliente, moneda y fecha (lo que calcula NettingTask)
SELECT counterparty, currency, value_date,
       SUM(CASE WHEN direction = 'RECEIVE' THEN amount ELSE -amount END) AS neto,
       COUNT(*) AS cantidad
FROM bo_transfer
WHERE status = 'PENDING'
GROUP BY counterparty, currency, value_date
HAVING COUNT(*) > 1;
```

---

## Glosario

| Término | Significado |
|---|---|
| **Book** | Cartera donde se registran las operaciones (por mesa o segmento) |
| **Cashflow** | Flujo de fondos futuro de un producto |
| **EOD** | End of Day: el batch de cierre diario |
| **Four-eyes** | Control por el que una operación grande necesita una segunda persona que la apruebe |
| **Forward** | Compraventa a un precio fijado hoy para una fecha futura |
| **MT103** | Mensaje SWIFT de transferencia de un cliente |
| **Netting** | Compensar pagos y cobros para mover solo la diferencia |
| **NPV / MTM** | Valor presente de la operación a precios de mercado de hoy |
| **NOSTRO** | Cuenta del banco en un corresponsal, donde realmente entra y sale la plata |
| **SDI** | Settlement Delivery Instruction: cuenta y método de liquidación de un cliente |
| **Spot / T+2** | Operación de contado que liquida en 2 días hábiles |
| **TNA** | Tasa nominal anual |
