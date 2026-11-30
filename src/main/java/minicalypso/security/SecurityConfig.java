package minicalypso.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

/**
 * Seguridad del monolito:
 *  - todo requiere login, salvo la pantalla de ingreso y los estilos;
 *  - login por formulario para la web y HTTP Basic para clientes de la API;
 *  - CSRF activo en todos los POST (Thymeleaf agrega el token solo);
 *  - permisos por rol en cada metodo de servicio (@PreAuthorize);
 *  - sesion nueva en cada login, cookie HttpOnly + SameSite=Strict (application.properties);
 *  - headers: CSP, X-Frame-Options DENY, nosniff, no-referrer, no-cache.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/login", "/css/**", "/error").permitAll()
                        .anyRequest().authenticated())
                .formLogin(f -> f
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error")
                        .permitAll())
                .httpBasic(Customizer.withDefaults())
                .logout(l -> l
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?salir")
                        .deleteCookies("JSESSIONID"))
                .sessionManagement(s -> s.sessionFixation(f -> f.newSession()))
                .exceptionHandling(e -> e.accessDeniedPage("/sin-permiso"))
                .headers(h -> h
                        .contentSecurityPolicy(c -> c.policyDirectives(
                                "default-src 'self'; img-src 'self' data:; frame-ancestors 'none'; "
                                        + "form-action 'self'; base-uri 'none'; object-src 'none'"))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .frameOptions(f -> f.deny()));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
