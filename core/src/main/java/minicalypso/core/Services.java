package minicalypso.core;

import minicalypso.core.event.EventBus;
import minicalypso.core.extension.DomainValues;
import minicalypso.core.extension.ExtensionLoader;
import minicalypso.core.persistence.Database;
import minicalypso.core.persistence.EventDao;
import minicalypso.core.persistence.PostingDao;
import minicalypso.core.persistence.ReferenceDao;
import minicalypso.core.persistence.TaskExecutionDao;
import minicalypso.core.persistence.TradeDao;
import minicalypso.core.persistence.TransferDao;

/**
 * Lo que la plataforma ofrece a reglas, engines y tareas (lo que en otros
 * sistemas se pide a una conexion con el servidor de datos).
 */
public record Services(DomainValues domainValues, Database database, ReferenceDao reference, TradeDao trades,
                       TransferDao transfers, PostingDao postings, EventDao events, TaskExecutionDao taskExecutions,
                       EventBus eventBus, ExtensionLoader extensions) {}
