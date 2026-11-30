package minicalypso;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Monolito: interfaz (Thymeleaf), API REST, logica de negocio y base de datos
 * en una sola aplicacion que se despliega como un unico jar.
 */
@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "mini-calypso API", version = "v1",
        description = "Operaciones, workflow, cierre diario y reportes del book Pymes"))
public class MiniCalypsoApplication {

    public static void main(String[] args) {
        SpringApplication.run(MiniCalypsoApplication.class, args);
    }
}
