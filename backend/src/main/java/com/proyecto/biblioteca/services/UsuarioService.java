package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.models.Usuario;
import com.proyecto.biblioteca.repositories.MultaRepository;
import com.proyecto.biblioteca.repositories.PrestamoRepository;
import com.proyecto.biblioteca.repositories.ReservaRepository;
import com.proyecto.biblioteca.repositories.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PrestamoRepository prestamoRepository;
    private final MultaRepository multaRepository;
    private final ReservaRepository reservaRepository;
    private final PasswordEncoder passwordEncoder;

    private static final Set<String> ESTADOS = Set.of("ACTIVO", "SANCIONADO", "INACTIVO");
    private static final Set<String> TIPOS = Set.of("ESTUDIANTE", "DOCENTE", "INVESTIGADOR", "EXTERNO");
    private static final Set<String> ROLES = Set.of("ROLE_ADMIN", "ROLE_BIBLIOTECARIO", "ROLE_ESTUDIANTE", "ROLE_DOCENTE");

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PrestamoRepository prestamoRepository,
                          MultaRepository multaRepository,
                          ReservaRepository reservaRepository,
                          PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.prestamoRepository = prestamoRepository;
        this.multaRepository = multaRepository;
        this.reservaRepository = reservaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarTodos() {
        return usuarioRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> buscarPorId(Long id) {
        if (id == null) return Optional.empty();
        return usuarioRepository.findByIdAndActivoTrue(id);
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> buscarPorDni(String dni) {
        if (dni == null) return Optional.empty();
        return usuarioRepository.findByDniAndActivoTrue(dni.trim());
    }

    public Usuario guardar(Usuario usuario) {
        // Un POST nunca debe sobrescribir ni reactivar un usuario existente enviando su id
        usuario.setId(null);
        validarDniYCorreo(null, usuario);
        if (usuario.getPassword() == null || usuario.getPassword().length() < 6) {
            throw new DatoInvalidoException("password", "La contraseña es obligatoria y debe tener al menos 6 caracteres.");
        }
        // Nunca se guarda una contraseña en texto plano
        usuario.setPassword(passwordEncoder.encode(usuario.getPassword()));
        usuario.setDni(usuario.getDni().trim());
        usuario.setEmail(usuario.getEmail().trim().toLowerCase());
        if (usuario.getEstado() == null || usuario.getEstado().isBlank()) {
            usuario.setEstado("ACTIVO");
        }
        if (usuario.getTipoUsuario() == null || usuario.getTipoUsuario().isBlank()) {
            usuario.setTipoUsuario("ESTUDIANTE");
        }
        if (usuario.getRol() == null || usuario.getRol().isBlank()) {
            usuario.setRol("ROLE_ESTUDIANTE");
        }
        validarCatalogos(usuario);
        usuario.setActivo(true);
        return usuarioRepository.save(usuario);
    }

    public Optional<Usuario> actualizar(Long id, Usuario usuarioActualizado) {
        if (id == null) return Optional.empty();
        validarDniYCorreo(id, usuarioActualizado);
        validarCatalogos(usuarioActualizado);
        return usuarioRepository.findByIdAndActivoTrue(id).map(existente -> {
            // Pasar a ACTIVO a mano no puede saltarse la sanción por multas impagas
            if ("ACTIVO".equalsIgnoreCase(usuarioActualizado.getEstado())
                    && !"ACTIVO".equalsIgnoreCase(existente.getEstado())
                    && !multaRepository.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(id, "PENDIENTE").isEmpty()) {
                throw new DatoInvalidoException("estado", "No se puede activar al usuario mientras tenga multas pendientes. Regístralas como pagadas o anúlalas.");
            }
            existente.setDni(usuarioActualizado.getDni().trim());
            existente.setNombre(usuarioActualizado.getNombre());
            existente.setEmail(usuarioActualizado.getEmail().trim());
            existente.setTelefono(usuarioActualizado.getTelefono());
            existente.setDireccion(usuarioActualizado.getDireccion());
            existente.setTipoUsuario(usuarioActualizado.getTipoUsuario());
            existente.setEstado(usuarioActualizado.getEstado());
            return usuarioRepository.save(existente);
        });
    }

    /**
     * Baja lógica del usuario. Se rechaza si dejaría datos huérfanos o inconsistentes:
     * préstamos sin devolver, multas pendientes o reservas pendientes; tampoco se permite
     * que un administrador se elimine a sí mismo ni eliminar al último administrador.
     */
    public boolean eliminar(Long id, String emailSesion) {
        if (id == null) return false;
        return usuarioRepository.findByIdAndActivoTrue(id).map(u -> {
            if (emailSesion != null && emailSesion.equalsIgnoreCase(u.getEmail())) {
                throw new ReglaNegocioException("No puedes eliminar tu propia cuenta mientras tienes la sesión iniciada.");
            }
            if ("ROLE_ADMIN".equalsIgnoreCase(u.getRol()) && usuarioRepository.countByRolAndActivoTrue("ROLE_ADMIN") <= 1) {
                throw new ReglaNegocioException("No se puede eliminar al único administrador del sistema.");
            }
            if (!prestamoRepository.findByIdUsuarioAndEstadoInAndActivoTrue(id, List.of("ACTIVO", "VENCIDO")).isEmpty()) {
                throw new ReglaNegocioException("No se puede eliminar al usuario porque tiene préstamos sin devolver.");
            }
            if (!multaRepository.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(id, "PENDIENTE").isEmpty()) {
                throw new ReglaNegocioException("No se puede eliminar al usuario porque tiene multas pendientes.");
            }
            if (!reservaRepository.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(id, "PENDIENTE").isEmpty()) {
                throw new ReglaNegocioException("No se puede eliminar al usuario porque tiene reservas pendientes. Cancélalas primero.");
            }
            u.setActivo(false);
            usuarioRepository.save(u);
            return true;
        }).orElse(false);
    }

    /** Reglas de edición: DNI de 8 dígitos y DNI y correo que no pertenezcan a otro usuario. */
    private void validarDniYCorreo(Long id, Usuario datos) {
        String dni = datos.getDni() == null ? "" : datos.getDni().trim();
        if (!dni.matches("\\d{8}")) {
            throw new DatoInvalidoException("dni", "El DNI es obligatorio y debe tener 8 dígitos.");
        }
        usuarioRepository.findByDni(dni).filter(otro -> !otro.getId().equals(id)).ifPresent(otro -> {
            throw new DatoInvalidoException("dni", "Ya existe otro usuario con el DNI " + dni + ".");
        });
        String email = datos.getEmail() == null ? "" : datos.getEmail().trim();
        if (email.isEmpty()) {
            throw new DatoInvalidoException("email", "El correo es obligatorio.");
        }
        usuarioRepository.findByEmail(email).filter(otro -> !otro.getId().equals(id)).ifPresent(otro -> {
            throw new DatoInvalidoException("email", "Ya existe otro usuario con ese correo.");
        });
    }

    /** Estado, tipo de usuario y rol deben ser valores conocidos por el sistema. */
    private void validarCatalogos(Usuario datos) {
        if (datos.getEstado() != null && !ESTADOS.contains(datos.getEstado().toUpperCase())) {
            throw new DatoInvalidoException("estado", "Estado no válido. Valores permitidos: " + ESTADOS + ".");
        }
        if (datos.getTipoUsuario() != null && !TIPOS.contains(datos.getTipoUsuario().toUpperCase())) {
            throw new DatoInvalidoException("tipoUsuario", "Tipo de usuario no válido. Valores permitidos: " + TIPOS + ".");
        }
        if (datos.getRol() != null && !ROLES.contains(datos.getRol().toUpperCase())) {
            throw new DatoInvalidoException("rol", "Rol no válido. Valores permitidos: " + ROLES + ".");
        }
    }

    public boolean sancionarUsuario(Long id) {
        if (id == null) return false;
        return usuarioRepository.findByIdAndActivoTrue(id).map(u -> {
            u.setEstado("SANCIONADO");
            usuarioRepository.save(u);
            return true;
        }).orElse(false);
    }

    public boolean activarUsuario(Long id) {
        if (id == null) return false;
        return usuarioRepository.findByIdAndActivoTrue(id).map(u -> {
            u.setEstado("ACTIVO");
            usuarioRepository.save(u);
            return true;
        }).orElse(false);
    }
}
