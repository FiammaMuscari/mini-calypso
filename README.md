# mini-calypso · Book Pymes

**Monolito Spring Boot** que modela cómo funciona por dentro una plataforma de Capital Markets al estilo **Calypso**: el ciclo de vida de una operación, desde que la carga la mesa hasta el asiento contable, aplicado a **soluciones típicas que un banco le ofrece a una pyme**.

Una sola aplicación trae la interfaz (Thymeleaf), la API REST, la lógica de negocio, la seguridad y la base de datos, y se despliega como un único `.jar` o una imagen Docker.

> Proyecto de estudio. **No es Calypso** ni está afiliado a Calypso o a Nasdaq: su código y su documentación son propietarios. Los nombres de las clases imitan a los reales para que resulten familiares al ver código de un proyecto de verdad. Banco, clientes, tasas y cotizaciones son **ficticios**.

---

## Índice

1. [Stack](#stack)
2. [Cómo correrlo](#cómo-correrlo)
3. [Qué hace, en una imagen](#qué-hace-en-una-imagen)
4. [Soluciones para pymes](#soluciones-para-pymes)
5. [Arquitectura y equivalencias con Calypso](#arquitectura-y-equivalencias-con-calypso)
6. [Workflow y reglas](#workflow-y-reglas)
7. [Productos y cuentas](#productos-y-cuentas)
8. [Cierre del día (EOD)](#cierre-del-día-eod)
9. [Seguridad](#seguridad)
10. [API REST](#api-rest)
11. [Base de datos y reportes SQL](#base-de-datos-y-reportes-sql)
12. [Tests y CI](#tests-y-ci)
13. [Ejercicios para practicar](#ejercicios-para-practicar)
14. [Glosario](#glosario)

---

## Stack

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 17 |
| Framework | Spring Boot 3.3 (monolito, un solo módulo Maven) |
| Interfaz | Thymeleaf renderizado en el servidor, sin JavaScript |
| Seguridad | Spring Security: login, roles, BCrypt, CSRF, headers |
| Persistencia | Spring Data JPA (usuarios, auditoría) y JdbcTemplate (book y reportes SQL) |
| Base de datos | H2 en memoria, esquema con migraciones Flyway |
| API | REST `/api/v1`, documentada con OpenAPI y Swagger UI |
| Tests | JUnit 5, MockMvc, Spring Security Test |
| Entrega | Docker multi-etapa, GitHub Actions |

---

## Cómo correrlo

Hace falta **Java 17** y **Maven**. En Windows:

```powershell
winget install EclipseAdoptium.Temurin.17.JDK
```

```powershell
winget install Apache.Maven
```

Después, en la carpeta del proyecto:

```powershell
mvn spring-boot:run
```

Abrí http://localhost:8080. Al arrancar, la consola muestra las claves generadas para los cuatro usuarios: `operador`, `backoffice`, `supervisora` y `admin`. Para fijarlas, ver [Seguridad](#seguridad).

| Comando | Qué hace |
|---|---|
| `mvn spring-boot:run` | Levanta la aplicación en http://localhost:8080 |
| `mvn verify` | Compila y corre todos los tests |
| `mvn package` | Genera `target/mini-calypso.jar` (`java -jar target/mini-calypso.jar`) |
| `docker build -t mini-calypso .` | Imagen Docker lista para desplegar |

La documentación de la API queda en http://localhost:8080/swagger-ui.html (requiere login).

### Recorrido sugerido

1. Entrá como **operador** y, en *Operaciones*, cargá "Cobertura de exportación": queda PENDING porque supera el umbral.
2. Entrá como **supervisora** y tocá **Aprobar**. Si quien aprueba es quien cargó, el sistema lo rechaza (cuatro ojos).
3. Entrá como **backoffice** y tocá **VERIFY**. Después cargá la SDI que le falta a "Primera compra de dólares".
4. En *Back office y cierre*, cerrá varios días: netting, liquidaciones, órdenes de pago (MT103) y asientos.
5. Mirá *Contabilidad* (balance de sumas y saldos en SQL), *Reportes SQL* y, como **admin**, la *Auditoría*.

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

Cada escenario es un botón de la pantalla *Operaciones* ([`SmeScenarios`](src/main/java/minicalypso/sme/SmeScenarios.java)). Algunos están pensados para **fallar** y mostrar cómo actúan los controles.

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
src/main/java/minicalypso/
├── MiniCalypsoApplication.java   arranque de Spring Boot
├── web/          PageController (pantallas), ActionController (botones)
├── api/          TradeApiController (REST /api/v1), ApiErrors
├── trading/      TradingService: fachada del dominio con permisos, validación y auditoría
├── security/     SecurityConfig, usuarios (JPA), roles, bloqueo por intentos
├── audit/        AuditEvent (JPA), AuditService
├── persistence/  DomainStore (JdbcTemplate), ReportService (reportes SQL)
│
│   Dominio al estilo Calypso (Java puro, sin Spring):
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
└── app/          Bootstrap (configuración), Operations, DemoScript

src/main/resources/
├── templates/    pantallas Thymeleaf
├── static/css/   estilos
└── db/migration/ esquema Flyway (V1__esquema.sql)
```

El dominio no depende de Spring: se prueba solo (ver `DomainTest`). Spring lo envuelve con seguridad, transacciones, persistencia y la interfaz.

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

Ejemplo real del repo, [`CheckCreditLimitTradeRule`](src/main/java/minicalypso/workflow/rule/CheckCreditLimitTradeRule.java):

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

**FX Forward** ([`FXForward`](src/main/java/minicalypso/product/FXForward.java), [`PricerFXForward`](src/main/java/minicalypso/pricer/PricerFXForward.java))
- Forward de mercado: `F = spot × (1 + r_ARS × t) / (1 + r_USD × t)`. Con 32% en pesos contra 4,5% en dólares, el dólar a 90 días sale bastante más caro que hoy.
- El banco cobra un margen del 0,3% sobre el mercado ([`TradeFactory`](src/main/java/minicalypso/sme/TradeFactory.java)).
- NPV desde el banco: si vendió dólares a `K`, `NPV = (K − F) × monto`. Si el peso se devalúa, `F` sube, el banco pierde y el **importador ganó la cobertura**.

**Plazo fijo** ([`TermDeposit`](src/main/java/minicalypso/product/TermDeposit.java))
- `interés = capital × TNA × días / 365` (convención ACT/365).
- Cashflows: el banco cobra el capital al inicio y paga capital + interés al vencimiento.

**Préstamo** ([`Loan`](src/main/java/minicalypso/product/Loan.java))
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

| Control | Cómo |
|---|---|
| Login | Spring Security con formulario (web) y HTTP Basic (API). Claves con **BCrypt** (costo 12) en la tabla `app_user`. |
| Fuerza bruta | 5 intentos fallidos bloquean el usuario 5 minutos ([`LoginAttemptListener`](src/main/java/minicalypso/security/LoginAttemptListener.java)). |
| Claves | No están en el código. Se leen de `MC_PASS_OPERADOR`, `MC_PASS_BACKOFFICE`, `MC_PASS_SUPERVISORA` y `MC_PASS_ADMIN` (mínimo 12 caracteres) o se generan al azar al arrancar y se muestran una sola vez. |
| Sesión | Cookie `HttpOnly` y `SameSite=Strict`, sesión nueva en cada login, vence a los 15 minutos sin uso. `Secure` con `COOKIE_SECURE=true` (activo en la imagen Docker). |
| CSRF | Activo en todos los POST, también en la API. Thymeleaf agrega el token solo. |
| Permisos | `@PreAuthorize` en cada método de [`TradingService`](src/main/java/minicalypso/trading/TradingService.java): la web y la API comparten las mismas reglas. |
| Cuatro ojos | Quien carga una operación no puede aprobarla ni verificarla. Aprobar es solo de supervisión, ni el admin puede. El usuario sale de la sesión, nunca de un parámetro. |
| Entradas | Validación de cada dato (rangos, listas cerradas). Los reportes SQL son fijos: el usuario elige un id, nunca manda SQL. |
| Salida | Thymeleaf escapa todo. Headers `Content-Security-Policy`, `X-Frame-Options: DENY`, `nosniff`, `no-referrer`. Los errores no muestran detalles internos. |
| Redirecciones | Solo a pantallas propias (sin open redirect). |
| Auditoría | Cada login, acción, rechazo y permiso denegado queda en la tabla `audit_event`, visible para supervisión y admin. |

Roles: `operador` (carga operaciones), `backoffice` (verifica, SDI, tareas y cierres), `supervisora` (aprueba), `admin` (mercado, demo, reinicio).

Para fijar las claves:

```powershell
$env:MC_PASS_OPERADOR="una-clave-larga-1"; $env:MC_PASS_BACKOFFICE="una-clave-larga-2"; $env:MC_PASS_SUPERVISORA="una-clave-larga-3"; $env:MC_PASS_ADMIN="una-clave-larga-4"; mvn spring-boot:run
```

---

## API REST

Misma lógica, permisos y auditoría que la web. Documentación interactiva en `/swagger-ui.html`.

| Método | Ruta | Rol |
|---|---|---|
| GET | `/api/v1/trades`, `/api/v1/trades/{id}`, `/api/v1/trades/{id}/transfers` | cualquiera con login |
| POST | `/api/v1/scenarios/{id}` | operador, admin |
| POST | `/api/v1/trades/{id}/actions/{VERIFY,CONFIRM,CANCEL}` | operador, backoffice, admin |
| POST | `/api/v1/trades/{id}/approval` | supervisora |
| POST | `/api/v1/end-of-day?days=1` | backoffice, admin |
| GET | `/api/v1/reports`, `/api/v1/reports/{id}` | cualquiera con login |
| GET | `/api/v1/csrf` | token para los POST |

Ejemplo con `curl` (HTTP Basic, guardando la cookie para el token CSRF):

```bash
curl -u backoffice:CLAVE -c c.txt http://localhost:8080/api/v1/csrf
curl -u backoffice:CLAVE -b c.txt -H "X-CSRF-TOKEN: TOKEN" -X POST "http://localhost:8080/api/v1/end-of-day?days=1"
```

---

## Base de datos y reportes SQL

El esquema se crea con Flyway ([`V1__esquema.sql`](src/main/resources/db/migration/V1__esquema.sql)): `trade`, `bo_transfer`, `bo_message`, `bo_posting`, `legal_entity`, `sdi`, `app_user` y `audit_event`.

Los engines trabajan en memoria, como el Data Server de Calypso, y después de cada acción [`DomainStore`](src/main/java/minicalypso/persistence/DomainStore.java) guarda el estado en una transacción. Sobre esas tablas corren los reportes de [`ReportService`](src/main/java/minicalypso/persistence/ReportService.java), visibles en la pantalla *Reportes SQL* junto con su consulta:

| Reporte | Para qué |
|---|---|
| Exposición por cliente | Nominal vivo por cliente y moneda, contra el límite |
| Trades verificados sin transferencias | Detecta una falla del engine de transferencias |
| Pagos vencidos sin liquidar | Transferencias PENDING con fecha valor pasada |
| Neto por cliente, moneda y fecha | Lo que va a calcular el netting |
| Balance de sumas y saldos | Debe = haber por cuenta y moneda |

H2 en memoria se reinicia con cada arranque. Para un banco se cambia la URL del datasource por Oracle o SQL Server: el esquema usa SQL estándar.

---

## Tests y CI

- [`DomainTest`](src/test/java/minicalypso/DomainTest.java) corre las 40 verificaciones del dominio ([`SelfTest`](src/test/java/minicalypso/SelfTest.java)): paridad de tasas, cuotas del préstamo, rechazos por SDI, aprobación y límite, netting (neto USD 18.000), liquidación con MT103 y asientos, devaluación y NPV, cancelación, vencimiento del plazo fijo e importación de CSV con errores.
- [`MonolithIntegrationTest`](src/test/java/minicalypso/MonolithIntegrationTest.java) levanta la aplicación completa con MockMvc: login y bloqueo, claves en BCrypt, headers de seguridad, CSRF, permisos por rol, redirecciones seguras, cuatro ojos por la API, validaciones, reportes SQL, auditoría y que cada pantalla renderice.

Cada push corre en **GitHub Actions**: `mvn verify`, construye la imagen Docker, levanta el jar y guarda las pantallas como artefacto.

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
