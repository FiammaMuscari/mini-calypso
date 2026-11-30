# mini-calypso

Proyecto demo en **Java 17 + Maven** que imita el **modelo de arquitectura y de extensión** de una plataforma de Capital Markets como Calypso. Tiene tres módulos:

- **core**: la plataforma, lo que entregaría el proveedor. Java puro, sin frameworks.
- **custom**: las customizaciones del banco. **Depende del core y no lo modifica**. También Java puro.
- **api**: Spring Boot. Expone la plataforma por REST y sirve la web. Es la única capa que usa un framework.

Demo publicada: https://mini-calypso.onrender.com

> Proyecto original de estudio. **No es Calypso** ni está afiliado a Calypso o a Nasdaq, y no usa su código ni su documentación, que son propietarios. Banco, clientes, bonos y montos son ficticios.

---

## Índice

1. [Cómo correrlo](#cómo-correrlo)
2. [Arquitectura](#arquitectura)
3. [El mecanismo de extensión](#el-mecanismo-de-extensión)
4. [Domain values](#domain-values)
5. [Workflow](#workflow)
6. [Eventos y engines](#eventos-y-engines)
7. [Tareas programadas](#tareas-programadas)
8. [Persistencia](#persistencia)
9. [Las extensiones del banco](#las-extensiones-del-banco)
10. [Cómo agregar una extensión nueva, paso a paso](#cómo-agregar-una-extensión-nueva-paso-a-paso)
11. [API y web](#api-y-web)
12. [Tests](#tests)
13. [Simplificaciones](#simplificaciones)

---

## Cómo correrlo

Hace falta **Java 17** y **Maven**.

```bash
mvn install                                  # compila core, custom y api y corre todos los tests
java -jar api/target/mini-calypso-api.jar    # web y API en http://localhost:8080
mvn -q -pl custom exec:java                  # demo por consola
```

La **web** permite:
- cargar bonos y compras o ventas de moneda;
- verificar, corregir y cancelar operaciones;
- cerrar el día;
- ver transferencias, asientos, balance, eventos y la pantalla *Arquitectura*, que muestra qué clase resolvió cada extensión (core o banco).

No tiene lógica de negocio: todo lo calcula el backend en Java y la web lo pide a la API.

La demo:

1. carga un bono y dos compras de dólares;
2. muestra cómo la regla de límites del banco frena una operación, que después se corrige con AMEND;
3. cancela otra operación;
4. corre el batch del día: liquidación, reporte de posiciones y CSV.

Al final imprime los asientos, el balance y **qué clase resolvió cada extensión**:

```
WORKFLOW:CheckLimit            -> customx.workflow.CheckLimitRule                      (del banco)
WORKFLOW:CheckSettleDate       -> minicalypso.core.workflow.rules.CheckSettleDateRule  (del core)
ACCOUNTING:BondAccruedInterest -> customx.accounting.BondAccruedInterestAccountingRule (del banco)
SCHEDULING:TradeCsvReport      -> customx.scheduling.TradeCsvReportTask                (del banco)
```

Cada push corre en GitHub Actions:
- compila y corre los tests de los tres módulos;
- corre la demo por consola;
- levanta la app y la prueba en un navegador real, con capturas de pantalla;
- construye la imagen Docker.

Render publica automáticamente cada cambio en `main`.

---

## Arquitectura

```
                 ┌──────────────────────── custom (banco) ────────────────────────┐
                 │  customx.workflow.CheckLimitRule                               │
                 │  customx.accounting.BondAccruedInterestAccountingRule          │
                 │  customx.scheduling.TradeCsvReportTask                         │
                 │  domainvalues.properties    refdata.sql                        │
                 └───────────────────────────────┬────────────────────────────────┘
                                                 │ depende de (no modifica)
┌────────────────────────────────────────────────▼─────────────────────────────────────────┐
│ core (proveedor)                                                                         │
│                                                                                          │
│  Platform.enter / apply / amend                                                          │
│        │                                                                                 │
│        ▼                                                                                 │
│  WorkflowEngine ── reglas por transición ──▶ ExtensionLoader ──▶ customx.* o core        │
│        │ guarda el trade                          ▲                                      │
│        ▼                                          │ nombres desde DomainValues           │
│  EventBus ── TradeEvent ──▶ TransferEngine ── TransferEvent ──┐                          │
│        │                                                      ▼                          │
│        └────────── TradeEvent / TransferEvent ──▶ AccountingEngine ── reglas contables   │
│                                                                                          │
│  TaskScheduler ──▶ EndOfDayTask (liquida) / PositionReportTask / tareas del banco        │
│                                                                                          │
│  H2 + JDBC: trade · bo_transfer · bo_posting · ps_event · task_execution · datos de ref.  │
└──────────────────────────────────────────────────────────────────────────────────────────┘
```

```
core/src/main/java/minicalypso/core/
├── Platform.java, Services.java   arma todo y es el punto de entrada
├── domain/       Trade, Product (abstracta), Bond, FXSpot, SettlementFlow, LegalEntity, Book,
│                 TradeStatus, Action, Direction, Money
├── workflow/     WorkflowRule (check/update), RuleContext, WorkflowTransition, WorkflowEngine
│   └── rules/    CheckAmounts, CheckCounterparty, CheckSettleDate, CheckLimit (base, permisiva)
├── event/        PSEvent, TradeEvent, TransferEvent, EventBus
├── engine/       Engine, EngineManager, TransferEngine, AccountingEngine
├── bo/           Transfer (CASH o SECURITY), Posting (debe/haber)
├── accounting/   AccountingRule, AccountingContext
│   └── rules/    TradeAccountingRule
├── scheduling/   ScheduledTask (abstracta), TaskScheduler, TaskContext, TaskResult
│   └── tasks/    EndOfDayTask, PositionReportTask
├── persistence/  Database (JDBC), TradeDao, TransferDao, PostingDao, ReferenceDao, EventDao,
│                 TaskExecutionDao
└── extension/    ExtensionLoader, Area, DomainValues

custom/src/main/java/customx/
├── workflow/     CheckLimitRule
├── accounting/   BondAccruedInterestAccountingRule
├── scheduling/   TradeCsvReportTask
└── DemoMain.java
```

Decisiones de diseño:
- **El core no conoce al banco.** No hay ni un `import customx` en el código del core: el banco se engancha por nombres.
- **Todo cambio de estado pasa por el workflow.** Nadie hace `setStatus` a mano.
- **Los engines no se conocen entre sí.** El TransferEngine no sabe que existe la contabilidad: publica eventos y el AccountingEngine reacciona.
- **Los asientos no se borran.** Si un trade verificado se corrige o se cancela, se generan contraasientos.

---

## El mecanismo de extensión

[`ExtensionLoader`](core/src/main/java/minicalypso/core/extension/ExtensionLoader.java) resuelve un **nombre lógico** a una clase con reflexión, buscando primero la del banco:

| Área | Nombre | 1° busca (banco) | 2° usa (core) |
|---|---|---|---|
| WORKFLOW | `CheckLimit` | `customx.workflow.CheckLimitRule` | `minicalypso.core.workflow.rules.CheckLimitRule` |
| ACCOUNTING | `Trade` | `customx.accounting.TradeAccountingRule` | `minicalypso.core.accounting.rules.TradeAccountingRule` |
| SCHEDULING | `EndOfDay` | `customx.scheduling.EndOfDayTask` | `minicalypso.core.scheduling.tasks.EndOfDayTask` |
| ENGINE | `Transfer` | `customx.engine.TransferEngine` | `minicalypso.core.engine.TransferEngine` |

- Si no existe ninguna de las dos, falla **al arrancar** con un mensaje que dice qué clases buscó, no a mitad de un proceso.
- Si la clase existe pero no implementa la interfaz correcta, también falla.
- Los nombres vienen de la configuración y se validan: solo una palabra en CamelCase. Así la configuración **no puede cargar cualquier clase** del classpath (por ejemplo `java.lang.Runtime`).
- Las extensiones necesitan un constructor público sin parámetros. Reciben lo que necesitan por contexto (`RuleContext`, `AccountingContext`, `TaskContext`).

---

## Domain values

Qué está activo se decide en archivos de configuración, no en el código:

- [`domainvalues-core.properties`](core/src/main/resources/domainvalues-core.properties): valores del producto.
- [`domainvalues.properties`](custom/src/main/resources/domainvalues.properties): los del banco, que pisan los del core.

```properties
workflow.transitions    = NONE:NEW:PENDING, PENDING:VERIFY:VERIFIED, VERIFIED:AMEND:PENDING, ...
workflow.PENDING.VERIFY = CheckAmounts,CheckCounterparty,CheckSettleDate,CheckLimit
engines                 = Transfer,Accounting
accounting.rules        = Trade,BondAccruedInterest
scheduled.tasks         = EndOfDay,PositionReport,TradeCsvReport

rule.CheckLimit.MAX_EXPOSURE.ARS = 1000000000
accounting.Trade.Bond.BUY        = CARTERA_TITULOS/LIQUIDACIONES_PENDIENTES
task.TradeCsvReport.OUTPUT_FILE  = target/reportes/trades.csv
```

---

## Workflow

| Desde | Acción | Hasta | Reglas |
|---|---|---|---|
| NONE | NEW | PENDING | CheckAmounts, CheckCounterparty, CheckSettleDate |
| PENDING | AMEND | PENDING | CheckAmounts, CheckSettleDate |
| VERIFIED | AMEND | PENDING | CheckAmounts, CheckSettleDate |
| PENDING | VERIFY | VERIFIED | CheckAmounts, CheckCounterparty, CheckSettleDate, CheckLimit |
| PENDING / VERIFIED | CANCEL | CANCELED | — |

```java
public interface WorkflowRule {
    boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages);
    default void update(Trade trade, Trade oldTrade, RuleContext ctx) {}
}
```

- Corren **todos** los `check`, para informar todos los motivos juntos.
- Si alguno falla, **no se guarda nada**.
- Los `update` corren solo si pasaron todos los `check`.
- Después se guarda el trade con una versión nueva y se publica un `TradeEvent`.

---

## Eventos y engines

Cada cambio publica un evento en el [`EventBus`](core/src/main/java/minicalypso/core/event/EventBus.java). La entrega es en orden y sin anidamiento: si un engine publica mientras procesa, el evento nuevo se encola. Todos los eventos quedan en la tabla `ps_event`.

**TransferEngine**
- Al verificar un trade, convierte los flujos del producto en transferencias con la fecha de liquidación:
  - compra de bono: recibe títulos (`SECURITY`) y paga efectivo (`CASH`);
  - compra de USD: recibe USD y paga ARS.
- Si el trade sale de VERIFIED, cancela las transferencias pendientes.

**AccountingEngine**
- Aplica las reglas de `accounting.rules` a cada evento.
- Valida cada asiento: importe positivo y cuentas distintas.
- Revierte los asientos de un trade que se corrige o se cancela.

---

## Tareas programadas

[`ScheduledTask`](core/src/main/java/minicalypso/core/scheduling/ScheduledTask.java) es una clase abstracta:
- tiene atributos configurables (`task.NOMBRE.ATRIBUTO`) y declara cuáles son obligatorios;
- `execute()` valida los atributos y nunca deja escapar una excepción, así el batch sigue con las demás tareas.

[`TaskScheduler`](core/src/main/java/minicalypso/core/scheduling/TaskScheduler.java):
- corre las tareas de `scheduled.tasks` en orden para una fecha de proceso;
- registra cada ejecución en `task_execution`;
- solo corre tareas configuradas.

| Tarea | Qué hace |
|---|---|
| `EndOfDay` (core) | Liquida las transferencias con fecha valor hasta hoy. El AccountingEngine registra el movimiento de plata. |
| `PositionReport` (core) | Posición neta por libro y producto. Atributo opcional `BOOK`. |
| `TradeCsvReport` (banco) | Exporta los trades a CSV. Atributos: `OUTPUT_FILE` (obligatorio) y `STATUSES`. |

---

## Persistencia

**H2 en memoria con JDBC simple**, sin Spring Data ni ORM ([`Database`](core/src/main/java/minicalypso/core/persistence/Database.java)):
- todas las consultas son `PreparedStatement` con parámetros;
- el esquema está en [`schema.sql`](core/src/main/resources/schema.sql);
- los datos de referencia de cada banco están en su `refdata.sql`.

| Tabla | Contenido |
|---|---|
| `trade` | Trades con versión, producto, contraparte, libro y estado |
| `bo_transfer` | Transferencias de efectivo y títulos |
| `bo_posting` | Asientos, con la regla que los generó y la reversa |
| `ps_event` | Todos los eventos publicados |
| `task_execution` | Historial del batch |
| `legal_entity`, `book`, `bond` | Datos de referencia |

---

## Las extensiones del banco

| Clase | Qué hace |
|---|---|
| [`customx.workflow.CheckLimitRule`](custom/src/main/java/customx/workflow/CheckLimitRule.java) | Reemplaza a la regla del core (que deja pasar todo). Bloquea el VERIFY si la exposición con la contraparte en la moneda del trade supera `rule.CheckLimit.MAX_EXPOSURE.<MONEDA>`. Sin límite configurado, también rechaza. |
| [`customx.accounting.BondAccruedInterestAccountingRule`](custom/src/main/java/customx/accounting/BondAccruedInterestAccountingRule.java) | Regla contable nueva: registra el interés corrido de un bono al verificarlo (nominal × cupón × días desde el último cupón / 365). |
| [`customx.scheduling.TradeCsvReportTask`](custom/src/main/java/customx/scheduling/TradeCsvReportTask.java) | Tarea nueva: CSV de trades. Escapa los campos y evita la inyección de fórmulas en planillas. |

---

## Cómo agregar una extensión nueva, paso a paso

Ejemplo: una regla que rechace trades con fecha de trade en el futuro.

**1. Crear la clase en `custom`, en el paquete del área y con el sufijo del área:**

```java
package customx.workflow;

public class CheckTradeDateRule implements WorkflowRule {
    @Override
    public boolean check(Trade trade, Trade oldTrade, RuleContext ctx, List<String> messages) {
        if (trade.getTradeDate().isAfter(LocalDate.now())) {
            messages.add("CheckTradeDate: la fecha del trade esta en el futuro");
            return false;
        }
        return true;
    }
}
```

**2. Activarla en `custom/src/main/resources/domainvalues.properties`**, en las transiciones que correspondan:

```properties
workflow.NONE.NEW = CheckAmounts,CheckCounterparty,CheckSettleDate,CheckTradeDate
```

**3. Si tiene parámetros, definirlos como atributos** y leerlos con `ctx.attribute("CLAVE", "valor por defecto")`:

```properties
rule.CheckTradeDate.MAX_DAYS_BACK = 5
```

**4. Escribir un test en `custom/src/test`** que cargue un trade con `Platform.start()` y verifique que la regla actúa.

**5. Correr `mvn install`.** Si el nombre está mal escrito, la plataforma no arranca y dice qué clases buscó.

El core no se toca. Funciona igual para el resto de las áreas:

| Área | Paquete | Sufijo | Implementa | Se activa en |
|---|---|---|---|---|
| Regla de workflow | `customx.workflow` | `Rule` | `WorkflowRule` | `workflow.DESDE.ACCION` |
| Regla contable | `customx.accounting` | `AccountingRule` | `AccountingRule` | `accounting.rules` |
| Tarea | `customx.scheduling` | `Task` | `ScheduledTask` | `scheduled.tasks` |
| Engine | `customx.engine` | `Engine` | `Engine` | `engines` |

Para **cambiar** el comportamiento de algo del core, se crea en `customx` una clase con el mismo nombre lógico: el loader la encuentra primero.

---

## API y web

El módulo [`api`](api/src/main/java/minicalypso/api) usa Spring Boot solo como capa HTTP: [`BookService`](api/src/main/java/minicalypso/api/BookService.java) sostiene la `Platform` del core con las extensiones del banco.

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/api/status` | Fecha del sistema y contadores |
| GET | `/api/reference` | Contrapartes, libros y productos |
| GET | `/api/trades`, `/api/trades/{id}` | Trades; el detalle trae transferencias, asientos y eventos |
| POST | `/api/trades` | Alta (acción NEW) |
| POST | `/api/trades/{id}/actions/{VERIFY,CANCEL}` | Acción de workflow |
| POST | `/api/trades/{id}/amend` | Corrección (acción AMEND) |
| GET | `/api/transfers`, `/api/postings`, `/api/trial-balance`, `/api/positions`, `/api/events` | Back office y contabilidad |
| POST | `/api/end-of-day` | Corre las tareas configuradas y pasa al día hábil siguiente |
| GET | `/api/config` | Extensiones resueltas, workflow y configuración activa |
| POST | `/api/demo/reset` | Vuelve a las operaciones de ejemplo |

Es una **demo pública con datos ficticios y sin login**, protegida con:
- validación de cada dato (listas cerradas, patrones y rangos);
- errores en formato estándar sin detalles internos;
- headers de seguridad: CSP estricta sin scripts en línea, sin iframes, `nosniff` y HSTS (siempre HTTPS);
- POST solo en JSON y del mismo origen, con un tamaño máximo;
- límite de pedidos por IP, tomando la IP que agrega el proxy, que el cliente no puede falsificar;
- máximo de operaciones: al llegar, el ambiente se reinicia solo.

La web es HTML, CSS y JavaScript sin librerías, servida por la misma aplicación. Inserta los datos siempre como texto, nunca como HTML.

### Publicar en Render (gratis)

1. Crear una cuenta en [render.com](https://render.com) y conectar GitHub.
2. **New → Blueprint** y elegir este repositorio: Render lee [`render.yaml`](render.yaml) y construye el [`Dockerfile`](Dockerfile).
3. Al terminar, la app queda en `https://mini-calypso.onrender.com` (o el nombre que asigne Render).

En el plan gratuito el servicio se duerme sin uso: el primer pedido puede tardar hasta un minuto. La web lo avisa.

---

## Tests

JUnit 5. 52 tests en total, más una prueba en un navegador real en CI.

- **core** (29):
  - workflow: ciclo completo, acciones no permitidas, reglas que rechazan sin guardar, todos los motivos juntos;
  - extensiones: fallback al core, prioridad del banco, nombres inválidos, tipo incorrecto, domain values;
  - engines: transferencias de bono y de FX, asientos con las cuentas configuradas, reversas al cancelar y al corregir, registro de eventos;
  - scheduler: liquidación por fecha, posiciones, orden del batch, atributos obligatorios, errores que no cortan el batch;
  - persistencia.
- **custom** (10):
  - el banco reemplaza la regla del core y lo demás sigue saliendo del core;
  - los domain values del banco pisan los del core;
  - límites;
  - interés corrido (100.000 × 5% × 146 días / 365 = 2.000);
  - CSV y escape de campos;
  - la demo completa.
- **api** (13):
  - arranque con operaciones de ejemplo y su historia (liquidaciones, cancelación, corrección);
  - ciclo completo por HTTP y regla de límites del banco;
  - cierre del día y vista de arquitectura;
  - validaciones y errores;
  - headers de seguridad;
  - POST de otro sitio y pedidos gigantes;
  - límite de pedidos por IP, incluido el intento de saltearlo con IPs inventadas;
  - HSTS en respuestas por HTTPS.
- **Navegador (CI):** levanta la app, recorre todas las pantallas, carga una operación que frena el límite, cierra el día y falla si hay errores de JavaScript.

---

## Simplificaciones

Es un modelo para entender la arquitectura, no un sistema contable completo:

- El efectivo del bono no incluye el interés corrido, y la contabilidad de cambios está simplificada. Por eso algunas cuentas transitorias no quedan en cero.
- Hay un solo proceso: el EventBus entrega en memoria. En una plataforma real, los engines son procesos separados que leen los eventos pendientes de la base.
- No hay valuación de mercado (pricers) ni feriados en el calendario de liquidación.
