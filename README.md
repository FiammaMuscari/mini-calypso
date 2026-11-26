# mini-calypso

Simulación educativa, en Java puro, de **cómo funciona Calypso por dentro**: trades, workflow con reglas, eventos, engines de back office y scheduled tasks.

> No es Calypso. Calypso es software propietario de Nasdaq y su código y su documentación no son públicos. Acá los nombres de clases imitan los reales para que te resulten familiares cuando veas código de un proyecto de verdad.

## Cómo correrlo

Necesitás un JDK 11 o superior (por ejemplo Temurin: `winget install EclipseAdoptium.Temurin.21.JDK`).

```powershell
./run.ps1
```

O en bash:

```bash
./run.sh
```

El repo también tiene un GitHub Action que lo compila y lo corre en cada push. En la pestaña **Actions** podés ver la salida sin instalar nada.

## El flujo que muestra `Main`

```
Front Office                 Data Server                  Engines (back office)
─────────────                ───────────                  ─────────────────────
carga Trade ──NEW──────────▶ workflow: NONE → PENDING
                             guarda + publica PSEventTrade ─▶ (no hacen nada en PENDING)

verifica ────VERIFY────────▶ workflow: PENDING → VERIFIED
                             corre reglas:
                               CheckSDI   (¿tiene SDI?)
                               CheckLimit (¿supera límite?)
                             si alguna falla → RECHAZADO
                             si pasan → guarda + publica ─▶ TransferEngine → BOTransfer
                                                           ─▶ MessageEngine  → BOMessage (confirmación)

cancela ─────CANCEL────────▶ VERIFIED → CANCELED ─────────▶ TransferEngine cancela transfers

batch EOD (ScheduledTask) ─▶ lee trades VERIFIED → reporte por contraparte y moneda
```

## Mapa: esta app y el Calypso real

| En este repo | En Calypso real | Para qué sirve |
|---|---|---|
| `core.Trade` | `com.calypso.tk.core.Trade` | La operación: producto, contraparte, book, status, keywords |
| `core.Status` | `Status` / `Action` | Estados y acciones del workflow |
| `refdata.SDI` | `SettleDeliveryInstruction` | Cómo y dónde liquida cada contraparte |
| `bo.BOTransfer` | `com.calypso.tk.bo.BOTransfer` | Movimiento de plata o títulos a liquidar |
| `bo.BOMessage` | `com.calypso.tk.bo.BOMessage` | Confirmaciones, mensajes SWIFT |
| `event.PSEventTrade` | `com.calypso.tk.event.PSEventTrade` | Evento publicado al guardar un trade |
| `event.EventServer` | Event Server (proceso aparte) | Reparte eventos a los engines |
| `service.DSConnection` | `com.calypso.tk.service.DSConnection` | Acceso al Data Server (`getRemoteTrade()`, `getRemoteBO()`…) |
| `workflow.WorkflowRule` | `WfTradeRule` | **Reglas custom: lo que más se programa** |
| `workflow.WorkflowEngine` | Workflow Configuration (pantalla) | Tabla status + acción → status nuevo |
| `engine.*Engine` | TransferEngine, MessageEngine… | Procesos que reaccionan a eventos |
| `scheduling.ScheduledTask` | `com.calypso.tk.util.ScheduledTask` | Batch: EOD, reportes, cargas de archivos |

## Ejercicios para practicar (típicos de entrevista)

1. **Regla nueva:** `CheckSettleDateTradeRule`, que rechace VERIFY si la fecha de liquidación es anterior a hoy.
2. **Regla con update:** al verificar, poner la keyword `Desk` según el book (`TRADING_BA` → `BA`).
3. **Workflow:** agregar el status `CONFIRMED` y la acción `CONFIRM` (de VERIFIED a CONFIRMED), y hacer que el MessageEngine reaccione recién ahí.
4. **Engine nuevo:** `AccountingEngine`, que genere un asiento contable (`BOPosting`) con débito y crédito por cada transfer.
5. **Scheduled task:** `ImportTradesTask`, que lea un CSV con trades y los guarde con acción NEW, informando cuáles fallaron.
6. **Debugging:** ¿por qué el trade de `BANCO_ESTE` quedó en PENDING? ¿Qué harías en producción para destrabarlo?
7. **SQL:** escribí las queries de abajo.

## SQL equivalente (para practicar)

Imaginá estas tablas, que son una versión simplificada de las reales (`trade`, `bo_transfer`):

```sql
CREATE TABLE trade (
  trade_id      INT PRIMARY KEY,
  product       VARCHAR(20),
  counterparty  VARCHAR(50),
  book          VARCHAR(30),
  currency      CHAR(3),
  quantity      DECIMAL(18,2),
  price         DECIMAL(18,6),
  settle_date   DATE,
  status        VARCHAR(20)
);

CREATE TABLE bo_transfer (
  transfer_id  INT PRIMARY KEY,
  trade_id     INT REFERENCES trade(trade_id),
  currency     CHAR(3),
  amount       DECIMAL(18,2),
  value_date   DATE,
  status       VARCHAR(20)
);
```

```sql
-- 1) Lo que hace EODPositionReportTask
SELECT counterparty, currency, SUM(quantity * price) AS total
FROM trade
WHERE status = 'VERIFIED' AND book = 'TRADING_BA'
GROUP BY counterparty, currency
ORDER BY counterparty, currency;

-- 2) Trades verificados SIN transfer (algo falló en el TransferEngine)
SELECT t.trade_id, t.counterparty
FROM trade t
LEFT JOIN bo_transfer x ON x.trade_id = t.trade_id
WHERE t.status = 'VERIFIED' AND x.transfer_id IS NULL;

-- 3) Contrapartes con más de 1.000.000 pendiente de liquidar
SELECT t.counterparty, SUM(x.amount) AS pendiente
FROM trade t
JOIN bo_transfer x ON x.trade_id = t.trade_id
WHERE x.status = 'PENDING'
GROUP BY t.counterparty
HAVING SUM(x.amount) > 1000000;
```
