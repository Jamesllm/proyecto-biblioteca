package com.proyecto.biblioteca.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String BIBLIOTECARIO = "BIBLIOTECARIO";

    /** Orígenes CORS permitidos (CORS_ORIGINS): "*" en desarrollo, la URL de Vercel en producción. */
    @Value("${app.cors.origenes:*}")
    private String origenesCors;

    private final JwtAuthenticationEntryPoint unauthorizedHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationEntryPoint unauthorizedHandler,
                          JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.unauthorizedHandler = unauthorizedHandler;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(Arrays.stream(origenesCors.split(","))
                .map(String::trim).filter(o -> !o.isEmpty()).toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .exceptionHandling(exception -> exception.authenticationEntryPoint(unauthorizedHandler))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Rutas públicas de catálogo, login, register y bienvenida
                .requestMatchers("/", "/api/auth/**", "/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/libros/**", "/api/ejemplares/**", "/api/autores/**", "/api/categorias/**", "/api/editoriales/**").permitAll()

                // Reportes de gestión: solo el personal de la biblioteca
                .requestMatchers("/api/reportes/**").hasAnyRole(ADMIN, BIBLIOTECARIO)

                // Mantenimiento del catálogo (crear, editar, dar de baja): solo el personal
                .requestMatchers("/api/libros/**", "/api/ejemplares/**", "/api/autores/**", "/api/categorias/**", "/api/editoriales/**")
                    .hasAnyRole(ADMIN, BIBLIOTECARIO)

                // Usuarios: el lector solo consulta sus préstamos y multas (ControlAcceso verifica que sean suyos)
                .requestMatchers(HttpMethod.GET, "/api/usuarios/*/prestamos", "/api/usuarios/*/prestamos/activos", "/api/usuarios/*/multas").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/usuarios", "/api/usuarios/*").hasAnyRole(ADMIN, BIBLIOTECARIO)
                .requestMatchers("/api/usuarios/**").hasRole(ADMIN)

                // Préstamos: el lector puede solicitar uno para sí mismo y ver su detalle
                .requestMatchers(HttpMethod.POST, "/api/prestamos").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/prestamos/*/detalle", "/api/prestamos/usuario/*").authenticated()
                .requestMatchers("/api/prestamos/**").hasAnyRole(ADMIN, BIBLIOTECARIO)

                // Reservas: el lector crea, consulta y cancela las suyas; atender y eliminar es del personal
                .requestMatchers(HttpMethod.POST, "/api/reservas").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/reservas/*/cancelar").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/reservas/*", "/api/reservas/usuario/*", "/api/reservas/libro/*").authenticated()
                .requestMatchers("/api/reservas/**").hasAnyRole(ADMIN, BIBLIOTECARIO)

                // Multas: el lector consulta y paga las suyas; registrar, editar o anular es del personal
                .requestMatchers(HttpMethod.GET, "/api/multas/*", "/api/multas/usuario/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/multas/*/pagar").authenticated()
                .requestMatchers("/api/multas/**", "/api/pagos-multas/**").hasAnyRole(ADMIN, BIBLIOTECARIO)

                // Cualquier otra ruta requiere JWT
                .anyRequest().authenticated()
            );

        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
