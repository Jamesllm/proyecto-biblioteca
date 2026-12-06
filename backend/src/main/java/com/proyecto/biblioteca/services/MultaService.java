package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.models.Multa;
import com.proyecto.biblioteca.models.Prestamo;
import com.proyecto.biblioteca.repositories.MultaRepository;
import com.proyecto.biblioteca.repositories.PagoMultaRepository;
import com.proyecto.biblioteca.repositories.PrestamoRepository;
import com.proyecto.biblioteca.repositories.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class MultaService {

    private static final Set<String> TIPOS = Set.of("RETRASO", "DAÑO", "EXTRAVIO");

    private final MultaRepository multaRepository;
    private final PagoMultaRepository pagoMultaRepository;
    private final PrestamoRepository prestamoRepository;
    private final UsuarioRepository usuarioRepository;

    public MultaService(MultaRepository multaRepository,
                        PagoMultaRepository pagoMultaRepository,
                        PrestamoRepository prestamoRepository,
                        UsuarioRepository usuarioRepository) {
        this.multaRepository = multaRepository;
        this.pagoMultaRepository = pagoMultaRepository;
        this.prestamoRepository = prestamoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<Multa> listarTodas() {
        return multaRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Multa> buscarPorId(Long id) {
        if (id == null) return Optional.empty();
        return multaRepository.findByIdAndActivoTrue(id);
    }

    @Transactional(readOnly = true)
    public List<Multa> listarPorUsuario(Long idUsuario) {
        if (idUsuario == null) return List.of();
        return multaRepository.findByIdUsuarioAndActivoTrue(idUsuario);
    }

    @Transactional(readOnly = true)
    public List<Multa> listarPendientesPorUsuario(Long idUsuario) {
        if (idUsuario == null) return List.of();
        return multaRepository.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(idUsuario, "PENDIENTE");
    }

    @Transactional(readOnly = true)
    public List<Multa> listarPorPrestamo(Long idPrestamo) {
        if (idPrestamo == null) return List.of();
        return multaRepository.findByIdPrestamoAndActivoTrueOrderByIdAsc(idPrestamo);
    }

    public Multa generarMultaPorRetraso(Long idPrestamo, Long idUsuario, long horasRetraso, int diasRetraso, double monto) {
        Multa multa = new Multa();
        multa.setIdPrestamo(idPrestamo);
        multa.setIdUsuario(idUsuario);
        multa.setTipoMulta("RETRASO");
        multa.setHorasRetraso(horasRetraso);
        multa.setDiasRetraso(diasRetraso);
        multa.setMonto(monto);
        multa.setMotivo("Retraso en devolución de " + diasRetraso + " día(s) (" + horasRetraso + " hrs)");
        multa.setFechaHoraEmision(LocalDateTime.now());
        multa.setEstado("PENDIENTE");
        multa.setActivo(true);
        return multaRepository.save(multa);
    }

    public Multa generarMultaPorDano(Long idPrestamo, Long idUsuario, double monto, String motivo) {
        Multa multa = new Multa();
        multa.setIdPrestamo(idPrestamo);
        multa.setIdUsuario(idUsuario);
        multa.setTipoMulta("DAÑO");
        multa.setMonto(monto);
        multa.setMotivo(motivo != null && !motivo.isBlank() ? motivo : "Deterioro/Daño en ejemplar retornado");
        multa.setFechaHoraEmision(LocalDateTime.now());
        multa.setEstado("PENDIENTE");
        multa.setActivo(true);
        return multaRepository.save(multa);
    }

    /**
     * Registro manual de una multa por el personal. El préstamo y el usuario deben existir y
     * corresponderse; la multa nace PENDIENTE y el usuario queda SANCIONADO hasta pagarla.
     */
    public Multa registrarMulta(Multa multa) {
        if (multa.getIdUsuario() == null) {
            throw new IllegalArgumentException("El ID del usuario es obligatorio para registrar una multa");
        }
        if (multa.getMonto() == null || multa.getMonto() <= 0) {
            throw new IllegalArgumentException("El monto de la multa debe ser mayor a 0");
        }
        if (usuarioRepository.findByIdAndActivoTrue(multa.getIdUsuario()).isEmpty()) {
            throw new DatoInvalidoException("idUsuario", "El usuario no existe o fue dado de baja.");
        }
        Prestamo prestamo = prestamoRepository.findByIdAndActivoTrue(multa.getIdPrestamo())
                .orElseThrow(() -> new DatoInvalidoException("idPrestamo", "El préstamo no existe o fue dado de baja."));
        if (!prestamo.getIdUsuario().equals(multa.getIdUsuario())) {
            throw new DatoInvalidoException("idUsuario", "El préstamo indicado no pertenece a ese usuario.");
        }
        validarTipo(multa.getTipoMulta());
        multa.setId(null);
        if (multa.getTipoMulta() == null || multa.getTipoMulta().isBlank()) {
            multa.setTipoMulta("RETRASO");
        }
        if (multa.getFechaHoraEmision() == null) {
            multa.setFechaHoraEmision(LocalDateTime.now());
        }
        // Una multa siempre nace pendiente: el estado PAGADA solo lo asigna el registro de un pago
        multa.setEstado("PENDIENTE");
        multa.setActivo(true);
        Multa guardada = multaRepository.save(multa);
        usuarioRepository.findByIdAndActivoTrue(multa.getIdUsuario()).ifPresent(u -> {
            u.setEstado("SANCIONADO");
            usuarioRepository.save(u);
        });
        return guardada;
    }

    /** Solo una multa PENDIENTE puede corregirse; su estado cambia únicamente al pagarla o anularla. */
    public Optional<Multa> actualizar(Long id, Multa multaActualizada) {
        if (id == null) return Optional.empty();
        return multaRepository.findByIdAndActivoTrue(id).map(existente -> {
            if (!"PENDIENTE".equalsIgnoreCase(existente.getEstado())) {
                throw new ReglaNegocioException("Solo se pueden modificar multas PENDIENTES; esta multa está " + existente.getEstado() + ".");
            }
            if (multaActualizada.getEstado() != null && !multaActualizada.getEstado().equalsIgnoreCase(existente.getEstado())) {
                throw new ReglaNegocioException("El estado de la multa no se edita manualmente: usa las opciones de pagar o anular.");
            }
            if (multaActualizada.getMonto() == null || multaActualizada.getMonto() <= 0) {
                throw new DatoInvalidoException("monto", "El monto de la multa debe ser mayor a 0.");
            }
            validarTipo(multaActualizada.getTipoMulta());
            existente.setMonto(multaActualizada.getMonto());
            existente.setMotivo(multaActualizada.getMotivo());
            if (multaActualizada.getTipoMulta() != null) {
                existente.setTipoMulta(multaActualizada.getTipoMulta());
            }
            return multaRepository.save(existente);
        });
    }

    public boolean marcarComoPagada(Long id) {
        if (id == null) return false;
        return multaRepository.findByIdAndActivoTrue(id).map(m -> {
            m.setEstado("PAGADA");
            multaRepository.save(m);
            return true;
        }).orElse(false);
    }

    /**
     * Anula una multa PENDIENTE (por ejemplo, emitida por error). Si el usuario ya no tiene otras
     * multas pendientes, se le levanta la sanción.
     */
    public boolean anularMulta(Long id) {
        if (id == null) return false;
        return multaRepository.findByIdAndActivoTrue(id).map(m -> {
            if (!"PENDIENTE".equalsIgnoreCase(m.getEstado())) {
                throw new ReglaNegocioException("Solo se pueden anular multas PENDIENTES; esta multa está " + m.getEstado() + ".");
            }
            m.setEstado("ANULADA");
            multaRepository.save(m);
            levantarSancionSiCorresponde(m.getIdUsuario());
            return true;
        }).orElse(false);
    }

    /**
     * Baja lógica. Una multa PENDIENTE debe anularse o pagarse, y una multa con pagos registrados
     * respalda un comprobante emitido: en ambos casos se rechaza la eliminación.
     */
    public boolean eliminar(Long id) {
        if (id == null) return false;
        return multaRepository.findByIdAndActivoTrue(id).map(m -> {
            if ("PENDIENTE".equalsIgnoreCase(m.getEstado())) {
                throw new ReglaNegocioException("No se puede eliminar una multa PENDIENTE. Anúlala o registra su pago.");
            }
            if ("PAGADA".equalsIgnoreCase(m.getEstado()) || !pagoMultaRepository.findByIdMultaAndActivoTrue(id).isEmpty()) {
                throw new ReglaNegocioException("No se puede eliminar la multa porque tiene un pago registrado con comprobante.");
            }
            m.setActivo(false);
            multaRepository.save(m);
            return true;
        }).orElse(false);
    }

    public Multa guardar(Multa multa) {
        if (multa.getActivo() == null) {
            multa.setActivo(true);
        }
        return multaRepository.save(multa);
    }

    private void levantarSancionSiCorresponde(Long idUsuario) {
        if (!listarPendientesPorUsuario(idUsuario).isEmpty()) return;
        usuarioRepository.findByIdAndActivoTrue(idUsuario)
                .filter(u -> "SANCIONADO".equalsIgnoreCase(u.getEstado()))
                .ifPresent(u -> {
                    u.setEstado("ACTIVO");
                    usuarioRepository.save(u);
                });
    }

    private void validarTipo(String tipo) {
        if (tipo != null && !tipo.isBlank() && !TIPOS.contains(tipo.toUpperCase())) {
            throw new DatoInvalidoException("tipoMulta", "Tipo de multa no válido. Valores permitidos: " + TIPOS + ".");
        }
    }
}
