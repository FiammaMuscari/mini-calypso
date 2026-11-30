package minicalypso.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Locale;

/**
 * Crea un usuario por rol al arrancar. Las claves no estan en el codigo:
 * se leen de MC_PASS_OPERADOR, MC_PASS_BACKOFFICE, MC_PASS_SUPERVISORA y
 * MC_PASS_ADMIN (minimo 12 caracteres) o se generan al azar y se muestran
 * una sola vez en la consola.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UserSeeder implements ApplicationRunner {
    public static final int MIN_PASSWORD = 12;
    private static final Logger LOG = LoggerFactory.getLogger(UserSeeder.class);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Object[][] USERS = {
            {"operador", Role.OPERADOR}, {"backoffice", Role.BACKOFFICE},
            {"supervisora", Role.SUPERVISOR}, {"admin", Role.ADMIN}};

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final Environment env;

    public UserSeeder(AppUserRepository users, PasswordEncoder encoder, Environment env) {
        this.users = users;
        this.encoder = encoder;
        this.env = env;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        StringBuilder generated = new StringBuilder();
        for (Object[] def : USERS) {
            String name = (String) def[0];
            if (users.findByUsername(name).isPresent()) {
                continue;
            }
            String var = "MC_PASS_" + name.toUpperCase(Locale.ROOT);
            String password = env.getProperty(var);
            if (password == null || password.length() < MIN_PASSWORD) {
                password = randomPassword(16);
                generated.append("\n    ").append(name).append(" / ").append(password).append("  (").append(def[1]).append(')');
            }
            users.save(new AppUser(name, encoder.encode(password), (Role) def[1]));
        }
        if (generated.length() > 0) {
            LOG.warn("Claves generadas para esta ejecucion (no se vuelven a mostrar; para fijarlas usa MC_PASS_*):{}", generated);
        }
    }

    static String randomPassword(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
