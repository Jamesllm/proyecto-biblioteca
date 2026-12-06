package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.models.Reserva;
import com.proyecto.biblioteca.repositories.LibroRepository;
import com.proyecto.biblioteca.repositories.ReservaRepository;
import com.proyecto.biblioteca.repositories.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ReservaService {

    private final ReservaRepository reservaRepository;
    private final LibroRepository libroRepository;
    private final UsuarioRepository usuarioRepository;
    private final PrestamoService prestamoService;

    public ReservaService(ReservaRepository reservaRepository,
                          LibroRepository libroRepository,
                          UsuarioRepository usuarioRepository,
                          PrestamoService prestamoService) {
        this.reservaRepository = reservaRepository;
        this.libroRepository = libroRepository;
        this.usuarioRepository = usuarioRepository;
        this.prestamoService = prestamoService;
    }

    @Transactional(readOnly = true)
    public List<Reserva> listarTodas() {
        return reservaRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Reserva> buscarPorId(Long id) {
        if (id == null) return Optional.empty();
        return reservaRepository.findByIdAndActivoTrue(id);
    }

    @Transactional(readOnly = true)
    public List<Reserva> listarPorUsuario(Long idUsuario) {
        if (idUsuario == null) return List.of();
        return reservaRepository.findByIdUsuarioAndActivoTrue(idUsuario);
    }

    @Transactional(readOnly = true)
    public List<Reserva> listarPorIsbn(String isbn) {
        if (isbn == null) return List.of();
        return reservaRepository.findByIsbnAndActivoTrue(isbn.trim());
    }

    public Reserva crearReserva(Reserva reserva) {
        if (reserva.getIsbn() == null || reserva.getIdUsuario() == null) {
            throw new IllegalArgumentException("El ISBN del libro y el ID del usuario son obligatorios.");
        }

        var usuario = usuarioRepository.findByIdAndActivoTrue(reserva.getIdUsuario())
                .orElseThrow(() -> new IllegalArgumentException("El usuario con ID " + reserva.getIdUsuario() + " no existe o está inactivo."));
        if (!usuario.isActivo()) {
            throw new ReglaNegocioException("El usuario se encuentra " + usuario.getEstado() + " y no puede registrar reservas hasta regularizar su situación.");
        }

        if (libroRepository.findByIsbnAndActivoTrue(reserva.getIsbn().trim()).isEmpty()) {
            throw new IllegalArgumentException("El libro con ISBN " + reserva.getIsbn() + " no existe o está inactivo.");
        }

        String isbn = reserva.getIsbn().trim();
        reserva.setIsbn(isbn);
        LocalDateTime ahora = LocalDateTime.now();
        if (reserva.getFechaHoraReserva() != null && reserva.getFechaHoraReserva().isBefore(ahora)) {
            throw new DatoInvalidoException("fechaHoraReserva", "La fecha y hora de la reserva deben ser futuras.");
        }

        // Reglas de duplicados: solo cuentan las reservas pendientes que aún no vencen
        List<Reserva> vigentes = reservaRepository.findByIsbnAndActivoTrue(isbn).stream()
                .filter(r -> estaVigente(r, ahora))
                .toList();
        if (vigentes.stream().anyMatch(r -> r.getIdUsuario().equals(reserva.getIdUsuario()))) {
            throw new ReglaNegocioException("El lector ya tiene una reserva pendiente de este libro.");
        }
        if (!vigentes.isEmpty()) {
            throw new ReglaNegocioException("Este libro ya tiene una reserva pendiente de otro lector.");
        }
        if (prestamoService.tienePrestamoVigenteDelLibro(reserva.getIdUsuario(), isbn)) {
            throw new ReglaNegocioException("El lector ya tiene este libro prestado.");
        }

        if (reserva.getFechaHoraReserva() == null) {
            reserva.setFechaHoraReserva(ahora);
        }
        if (reserva.getFechaHoraExpiracion() == null) {
            reserva.setFechaHoraExpiracion(reserva.getFechaHoraReserva().plusDays(3));
        }
        reserva.setId(null);
        reserva.setEstado("PENDIENTE");
        reserva.setActivo(true);

        return reservaRepository.save(reserva);
    }

    /** Una reserva bloquea el libro mientras esté PENDIENTE y no haya pasado su fecha de expiración. */
    private boolean estaVigente(Reserva reserva, LocalDateTime ahora) {
        return "PENDIENTE".equalsIgnoreCase(reserva.getEstado())
                && (reserva.getFechaHoraExpiracion() == null || reserva.getFechaHoraExpiracion().isAfter(ahora));
    }

    public boolean cancelarReserva(Long id) {
        if (id == null) return false;
        return reservaRepository.findByIdAndActivoTrue(id).map(r -> {
            exigirPendiente(r, "cancelar");
            r.setEstado("CANCELADA");
            reservaRepository.save(r);
            return true;
        }).orElse(false);
    }

    public boolean atenderReserva(Long id) {
        if (id == null) return false;
        return reservaRepository.findByIdAndActivoTrue(id).map(r -> {
            exigirPendiente(r, "atender");
            r.setEstado("ATENDIDA");
            reservaRepository.save(r);
            return true;
        }).orElse(false);
    }

    /** Baja lógica: una reserva PENDIENTE sigue comprometiendo el libro y debe cancelarse primero. */
    public boolean eliminar(Long id) {
        if (id == null) return false;
        return reservaRepository.findByIdAndActivoTrue(id).map(r -> {
            if ("PENDIENTE".equalsIgnoreCase(r.getEstado())) {
                throw new ReglaNegocioException("No se puede eliminar una reserva PENDIENTE. Cancélala o atiéndela primero.");
            }
            r.setActivo(false);
            reservaRepository.save(r);
            return true;
        }).orElse(false);
    }

    private void exigirPendiente(Reserva reserva, String accion) {
        if (!"PENDIENTE".equalsIgnoreCase(reserva.getEstado())) {
            throw new ReglaNegocioException("No se puede " + accion + " la reserva porque está " + reserva.getEstado() + ".");
        }
    }
}
