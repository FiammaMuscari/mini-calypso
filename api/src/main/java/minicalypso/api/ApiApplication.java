package minicalypso.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Capa web: expone la plataforma (core + extensiones del banco) por HTTP y
 * sirve la interfaz. Spring Boot vive solo aca: el core y el custom no
 * dependen de ningun framework.
 */
@SpringBootApplication
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }
}
