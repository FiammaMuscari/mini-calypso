package minicalypso;

import minicalypso.app.DemoScript;
import minicalypso.bo.BOTransfer;
import minicalypso.core.AppLog;
import minicalypso.core.Trade;
import minicalypso.refdata.LegalEntity;
import minicalypso.service.DSConnection;
import minicalypso.web.DashboardPage;
import minicalypso.web.DashboardServer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Modos de ejecucion:
 *   (sin argumentos)          demo completa por consola
 *   --web [puerto]            dashboard interactivo en http://localhost:8080
 *   --snapshot [archivo.html] corre la demo y guarda el dashboard como HTML estatico
 *   --test                    tests automaticos
 */
public class Main {

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "";
        switch (mode) {
            case "--web":
                DashboardServer.start(args.length > 1 ? Integer.parseInt(args[1]) : 8080);
                break;
            case "--snapshot":
                AppLog.setEcho(false);
                DemoScript.runFull();
                Path out = Paths.get(args.length > 1 ? args[1] : "snapshot/index.html");
                if (out.toAbsolutePath().getParent() != null) {
                    Files.createDirectories(out.toAbsolutePath().getParent());
                }
                Files.write(out, DashboardPage.render(true, "").getBytes(StandardCharsets.UTF_8));
                System.out.println("Snapshot escrito en " + out.toAbsolutePath());
                break;
            case "--test":
                SelfTest.main(new String[0]);
                break;
            default:
                DemoScript.runFull();
                printSummary();
        }
    }

    private static void printSummary() {
        DSConnection ds = DSConnection.getDefault();
        System.out.println();
        System.out.println("=== Resumen al " + ds.getValDate() + " ===");
        System.out.println("Trades:");
        for (Trade t : ds.getTrades()) {
            System.out.println("  " + t);
        }
        long settled = ds.getAllTransfers().stream().filter(t -> BOTransfer.SETTLED.equals(t.getStatus())).count();
        long pending = ds.getAllTransfers().stream().filter(t -> BOTransfer.PENDING.equals(t.getStatus())).count();
        System.out.printf("Transfers: %d liquidados, %d pendientes, %d en total%n",
                settled, pending, ds.getAllTransfers().size());
        System.out.printf("Mensajes: %d   Asientos: %d   Eventos publicados: %d%n",
                ds.getAllMessages().size(), ds.getPostings().size(), ds.getEventServer().getPublishedCount());
        System.out.println("Limites (USD):");
        for (LegalEntity le : ds.getLegalEntities()) {
            System.out.printf("  %-22s %,10.0f de %,10.0f%n", le.getCode(), ds.exposureUsd(le.getCode()), le.getCreditLimitUsd());
        }
        System.out.println();
        System.out.println("Para el dashboard interactivo: ./run.ps1 --web  (o ./run.sh --web) y abri http://localhost:8080");
    }
}
