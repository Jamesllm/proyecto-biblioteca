package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.models.Usuario;
import com.proyecto.biblioteca.repositories.MultaRepository;
import com.proyecto.biblioteca.repositories.PrestamoRepository;
import com.proyecto.biblioteca.repositories.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PrestamoRepository prestamoRepository;
    private final MultaRepository multaRepository;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PrestamoRepository prestamoRepository,
                          MultaRepository multaRepository) {
        this.usuarioRepository = usuarioRepository;
        this.prestamoRepository = prestamoRepository;
        this.multaRepository = multaRepository;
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
        if (usuario.getEstado() == null || usuario.getEstado().isBlank()) {
            usuario.setEstado("ACTIVO");
        }
        if (usuario.getTipoUsuario() == null || usuario.getTipoUsuario().isBlank()) {
            usuario.setTipoUsuario("ESTUDIANTE");
        }
        if (usuario.getActivo() == null) {
            usuario.setActivo(true);
        }
        return usuarioRepository.save(usuario);
    }

    public Optional<Usuario> actualizar(Long id, Usuario usuarioActualizado) {
        if (id == null) return Optional.empty();
        validarDniYCorreo(id, usuarioActualizado);
        return usuarioRepository.findByIdAndActivoTrue(id).map(existente -> {
            existente.setDni(usuarioActualizado.getDni().trim());
            existente.setNombre(usuarioActualizado.getNombre());
            existente.setEmail(usuarioActualizado.getEmail());
            existente.setTelefono(usuarioActualizado.getTelefono());
            existente.setDireccion(usuarioActualizado.getDireccion());
            existente.setTipoUsuario(usuarioActualizado.getTipoUsuario());
            existente.setEstado(usuarioActualizado.getEstado());
            return usuarioRepository.save(existente);
        });
    }

    public boolean eliminar(Long id) {
        if (id == null) return false;
        return usuarioRepository.findByIdAndActivoTrue(id).map(u -> {
            if (!prestamoRepository.findByIdUsuarioAndEstadoInAndActivoTrue(id, List.of("ACTIVO", "VENCIDO")).isEmpty()) {
                throw new ReglaNegocioException("No se puede eliminar al usuario porque tiene préstamos sin devolver.");
            }
            if (!multaRepository.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(id, "PENDIENTE").isEmpty()) {
                throw new ReglaNegocioException("No se puede eliminar al usuario porque tiene multas pendientes.");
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
        usuarioRepository.findByEmail(datos.getEmail().trim()).filter(otro -> !otro.getId().equals(id)).ifPresent(otro -> {
            throw new DatoInvalidoException("email", "Ya existe otro usuario con ese correo.");
        });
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
