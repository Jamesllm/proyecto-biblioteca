package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.models.Ejemplar;
import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.repositories.EjemplarRepository;
import com.proyecto.biblioteca.repositories.LibroRepository;
import com.proyecto.biblioteca.repositories.PrestamoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.Optional;

@Service
@Transactional
public class EjemplarService {

    private final EjemplarRepository ejemplarRepository;
    private final PrestamoRepository prestamoRepository;
    private final LibroRepository libroRepository;

    /** Estados que el personal puede asignar manualmente; PRESTADO solo lo asigna el flujo de préstamos. */
    private static final Set<String> ESTADOS_MANUALES = Set.of("DISPONIBLE", "EN_MANTENIMIENTO", "DADO_DE_BAJA");
    private static final List<String> PRESTAMOS_SIN_DEVOLVER = List.of("ACTIVO", "VENCIDO");

    public EjemplarService(EjemplarRepository ejemplarRepository,
                           PrestamoRepository prestamoRepository,
                           LibroRepository libroRepository) {
        this.ejemplarRepository = ejemplarRepository;
        this.prestamoRepository = prestamoRepository;
        this.libroRepository = libroRepository;
    }

    @Transactional(readOnly = true)
    public List<Ejemplar> listarTodos() {
        return ejemplarRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Ejemplar> buscarPorId(Long id) {
        if (id == null) return Optional.empty();
        return ejemplarRepository.findByIdAndActivoTrue(id);
    }

    @Transactional(readOnly = true)
    public List<Ejemplar> listarPorIsbn(String isbn) {
        if (isbn == null) return List.of();
        return ejemplarRepository.findByIsbnAndActivoTrue(isbn.trim());
    }

    @Transactional(readOnly = true)
    public List<Ejemplar> listarDisponiblesPorIsbn(String isbn) {
        if (isbn == null) return List.of();
        return ejemplarRepository.findByIsbnAndEstadoIgnoreCaseAndActivoTrue(isbn.trim(), "DISPONIBLE");
    }

    public Ejemplar guardar(Ejemplar ejemplar) {
        // Un POST nunca debe sobrescribir un ejemplar existente enviando su id
        ejemplar.setId(null);
        if (ejemplar.getIsbn() != null) {
            ejemplar.setIsbn(ejemplar.getIsbn().trim());
        }
        validarLibroActivo(ejemplar.getIsbn());
        validarNumeroCopiaUnico(null, ejemplar.getIsbn(), ejemplar.getNumeroCopia());
        if (ejemplar.getEstado() == null || ejemplar.getEstado().isBlank()) {
            ejemplar.setEstado("DISPONIBLE");
        }
        validarEstadoManual(ejemplar.getEstado());
        if (ejemplar.getEstadoConservacion() == null || ejemplar.getEstadoConservacion().isBlank()) {
            ejemplar.setEstadoConservacion("BUENO");
        }
        ejemplar.setActivo(true);
        return ejemplarRepository.save(ejemplar);
    }

    public Optional<Ejemplar> actualizar(Long id, Ejemplar ejemplarActualizado) {
        if (id == null) return Optional.empty();
        return ejemplarRepository.findByIdAndActivoTrue(id).map(existente -> {
            String nuevoIsbn = ejemplarActualizado.getIsbn() == null ? null : ejemplarActualizado.getIsbn().trim();
            boolean cambiaIsbn = nuevoIsbn != null && !nuevoIsbn.equalsIgnoreCase(existente.getIsbn());
            if (cambiaIsbn) {
                // Cambiar de libro rompería el historial: los préstamos pasados apuntarían a otro título
                if (prestamoRepository.existsByIdEjemplarAndActivoTrue(id)) {
                    throw new ReglaNegocioException("No se puede cambiar el libro del ejemplar porque ya tiene préstamos registrados.");
                }
                validarLibroActivo(nuevoIsbn);
            }
            String isbnFinal = cambiaIsbn ? nuevoIsbn : existente.getIsbn();
            validarNumeroCopiaUnico(id, isbnFinal, ejemplarActualizado.getNumeroCopia());

            String nuevoEstado = ejemplarActualizado.getEstado();
            if (nuevoEstado != null && !nuevoEstado.equalsIgnoreCase(existente.getEstado())) {
                if (tienePrestamoSinDevolver(id)) {
                    throw new ReglaNegocioException("No se puede cambiar el estado del ejemplar mientras tenga un préstamo sin devolver. Registra primero la devolución.");
                }
                validarEstadoManual(nuevoEstado);
                existente.setEstado(nuevoEstado.toUpperCase());
            }
            existente.setIsbn(isbnFinal);
            existente.setNumeroCopia(ejemplarActualizado.getNumeroCopia());
            existente.setUbicacion(ejemplarActualizado.getUbicacion());
            existente.setEstadoConservacion(ejemplarActualizado.getEstadoConservacion());
            return ejemplarRepository.save(existente);
        });
    }

    public boolean cambiarEstado(Long id, String nuevoEstado) {
        if (id == null) return false;
        return ejemplarRepository.findByIdAndActivoTrue(id).map(e -> {
            e.setEstado(nuevoEstado);
            ejemplarRepository.save(e);
            return true;
        }).orElse(false);
    }

    public boolean cambiarEstadoConservacion(Long id, String nuevoEstadoConservacion) {
        if (id == null) return false;
        return ejemplarRepository.findByIdAndActivoTrue(id).map(e -> {
            e.setEstadoConservacion(nuevoEstadoConservacion);
            ejemplarRepository.save(e);
            return true;
        }).orElse(false);
    }

    public boolean eliminar(Long id) {
        if (id == null) return false;
        return ejemplarRepository.findByIdAndActivoTrue(id).map(e -> {
            if (tienePrestamoSinDevolver(id)) {
                throw new ReglaNegocioException("No se puede eliminar el ejemplar porque tiene un préstamo sin devolver.");
            }
            e.setActivo(false);
            ejemplarRepository.save(e);
            return true;
        }).orElse(false);
    }

    private boolean tienePrestamoSinDevolver(Long idEjemplar) {
        return prestamoRepository.existsByIdEjemplarAndEstadoInAndActivoTrue(idEjemplar, PRESTAMOS_SIN_DEVOLVER);
    }

    private void validarLibroActivo(String isbn) {
        if (isbn == null || isbn.isBlank() || libroRepository.findByIsbnAndActivoTrue(isbn).isEmpty()) {
            throw new DatoInvalidoException("isbn", "No se puede registrar un ejemplar para un ISBN inexistente o dado de baja: " + isbn);
        }
    }

    /** El número de copia identifica físicamente al ejemplar dentro de su libro: no puede repetirse. */
    private void validarNumeroCopiaUnico(Long id, String isbn, Integer numeroCopia) {
        if (isbn == null || numeroCopia == null) return;
        if (numeroCopia < 1) {
            throw new DatoInvalidoException("numeroCopia", "El número de copia debe ser mayor o igual a 1.");
        }
        boolean repetido = ejemplarRepository.findByIsbnAndNumeroCopia(isbn, numeroCopia).stream()
                .anyMatch(otro -> !otro.getId().equals(id));
        if (repetido) {
            throw new DatoInvalidoException("numeroCopia", "Ya existe la copia N.° " + numeroCopia + " de este libro (aunque esté dada de baja, su número no se reutiliza).");
        }
    }

    private void validarEstadoManual(String estado) {
        if (estado == null || !ESTADOS_MANUALES.contains(estado.toUpperCase())) {
            throw new DatoInvalidoException("estado", "Estado no válido. Usa DISPONIBLE, EN_MANTENIMIENTO o DADO_DE_BAJA; PRESTADO se asigna al registrar un préstamo.");
        }
    }
}
