package com.ingecar.config;

import com.ingecar.entity.Usuario;
import com.ingecar.repository.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import java.util.Locale;

/**
 * Seguridad del sistema INGECAR.
 *
 * Las contraseñas actuales de la base de datos están en texto plano, por eso se
 * conserva NoOpPasswordEncoder para no invalidar los usuarios existentes.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return NoOpPasswordEncoder.getInstance();
    }

    @Bean
    public UserDetailsService userDetailsService(UsuarioRepository usuarioRepository) {
        return username -> {
            Usuario usuario = usuarioRepository.findByNombreUsuario(username);
            if (usuario == null) {
                throw new UsernameNotFoundException("Usuario no encontrado: " + username);
            }
            String rol = switch (usuario.getRol()) {
                case administrador -> "ADMIN";
                default -> usuario.getRol().name().toUpperCase(Locale.ROOT);
            };
            String authority = "ROLE_" + rol;
            return User.withUsername(usuario.getNombreUsuario())
                    .password(usuario.getPassword())
                    .authorities(authority)
                    .disabled(!usuario.isActivo())
                    .build();
        };
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(UserDetailsService userDetailsService,
                                                             PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           RolAuthenticationSuccessHandler successHandler) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // Recursos estáticos y páginas de acceso
                .requestMatchers("/css/**", "/js/**", "/img/**", "/favicon.ico", "/error",
                        "/manifest.json", "/sw.js", "/offline.html").permitAll()
                .requestMatchers("/auth/login", "/auth/acceso-denegado").permitAll()

                // Consulta pública por placa (la factura sigue siendo privada)
                .requestMatchers("/consulta/**").permitAll()

                // Administración: usuarios, parámetros y reportes gerenciales
                .requestMatchers("/usuarios/**", "/reportes/**", "/config/**", "/catalogos/**", "/recalcular-costos")
                    .hasRole("ADMIN")

                // Recepción: clientes, vehículos, apertura de órdenes y entrega
                .requestMatchers("/clientes/**", "/vehiculos/**").hasAnyRole("ADMIN", "RECEPCIONISTA")
                .requestMatchers("/ordenes/nueva/**", "/ordenes/guardar", "/ordenes/entregar/**", "/ordenes/editar/**")
                    .hasAnyRole("ADMIN", "RECEPCIONISTA")

                // Trabajo técnico: diagnóstico y avance (el controlador valida la asignación)
                .requestMatchers("/ordenes/diagnostico/**", "/ordenes/avance/**").hasAnyRole("ADMIN", "TECNICO")

                // Cambios administrativos de estado y eliminación
                .requestMatchers("/ordenes/actualizar-estado/**", "/ordenes/eliminar/**").hasRole("ADMIN")

                // Factura: administración, recepción o el cliente autenticado
                .requestMatchers("/factura/**").hasAnyRole("ADMIN", "RECEPCIONISTA", "CLIENTE")

                // Paneles de cada rol
                .requestMatchers("/recepcion/**").hasAnyRole("ADMIN", "RECEPCIONISTA")
                .requestMatchers("/tecnico/**").hasAnyRole("ADMIN", "TECNICO")

                // Resto de órdenes: personal interno (el controlador filtra al técnico)
                .requestMatchers("/ordenes/**").hasAnyRole("ADMIN", "RECEPCIONISTA", "TECNICO")

                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/auth/login")
                .loginProcessingUrl("/auth/login")
                .usernameParameter("nombreUsuario")
                .passwordParameter("password")
                .successHandler(successHandler)
                .failureUrl("/auth/login?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutRequestMatcher(new AntPathRequestMatcher("/auth/logout", "GET"))
                .logoutSuccessUrl("/auth/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
            )
            .exceptionHandling(ex -> ex.accessDeniedPage("/auth/acceso-denegado"));

        return http.build();
    }
}
