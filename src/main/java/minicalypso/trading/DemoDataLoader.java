package minicalypso.trading;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Al arrancar arma el ambiente y, si esta configurado, carga las operaciones de ejemplo. */
@Component
@Order(10)
public class DemoDataLoader implements ApplicationRunner {
    private final TradingService trading;
    private final boolean demoData;

    public DemoDataLoader(TradingService trading, @Value("${minicalypso.demo-data:true}") boolean demoData) {
        this.trading = trading;
        this.demoData = demoData;
    }

    @Override
    public void run(ApplicationArguments args) {
        trading.initialize(demoData);
    }
}
