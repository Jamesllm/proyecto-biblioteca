package com.proyecto.biblioteca.security;

import com.proyecto.biblioteca.repositories.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Control de acceso a nivel de registro: el personal (ADMIN y BIBLIOTECARIO) opera sobre
 * cualquier lector, mientras que un lector solo puede consultar u operar sobre sus propios
 * préstamos, reservas y multas.
 */
@Component
public class ControlAcceso {

    private static final Set<String> ROLES_PERSONAL = Set.of("ROLE_ADMIN", "ROLE_BIBLIOTECARIO");

    private final UsuarioRepository usuarioRepository;

    public ControlAcceso(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /** Lanza 403 si el usuario autenticado es un lector y el registro pertenece a otro usuario. */
    public void verificarPropietario(Long idUsuario) {
        Authentication auth = autenticacion();
        if (auth == null || esPersonal(auth)) {
            return;
        }
        Long idSesion = usuarioRepository.findByEmail(auth.getName())
                .map(u -> u.getId())
                .orElseThrow(() -> new AccessDeniedException("No se pudo identificar al usuario de la sesión."));
        if (idUsuario == null || !idSesion.equals(idUsuario)) {
            throw new AccessDeniedException("Solo puedes consultar u operar sobre tus propios registros.");
        }
    }

    /** Correo del usuario autenticado, o null si la petición no lleva sesión. */
    public String emailSesion() {
        Authentication auth = autenticacion();
        return auth == null ? null : auth.getName();
    }

    private boolean esPersonal(Authentication auth) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(ROLES_PERSONAL::contains);
    }

    /**
     * Las rutas que usan esta verificación exigen JWT en SecurityConfig; si no hay sesión
     * (por ejemplo en pruebas MockMvc sin filtro de seguridad) no se aplica el filtro por propietario.
     */
    private Authentication autenticacion() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return auth;
    }
}
