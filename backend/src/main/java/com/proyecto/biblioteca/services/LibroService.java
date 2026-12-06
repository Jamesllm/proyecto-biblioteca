package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.models.Libro;
import com.proyecto.biblioteca.repositories.AutorRepository;
import com.proyecto.biblioteca.repositories.CategoriaRepository;
import com.proyecto.biblioteca.repositories.EditorialRepository;
import com.proyecto.biblioteca.repositories.EjemplarRepository;
import com.proyecto.biblioteca.repositories.LibroRepository;
import com.proyecto.biblioteca.repositories.ReservaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class LibroService {

    private final LibroRepository libroRepository;
    private final EjemplarRepository ejemplarRepository;
    private final AutorRepository autorRepository;
    private final CategoriaRepository categoriaRepository;
    private final EditorialRepository editorialRepository;
    private final ReservaRepository reservaRepository;

    public LibroService(LibroRepository libroRepository,
                        EjemplarRepository ejemplarRepository,
                        AutorRepository autorRepository,
                        CategoriaRepository categoriaRepository,
                        EditorialRepository editorialRepository,
                        ReservaRepository reservaRepository) {
        this.libroRepository = libroRepository;
        this.ejemplarRepository = ejemplarRepository;
        this.autorRepository = autorRepository;
        this.categoriaRepository = categoriaRepository;
        this.editorialRepository = editorialRepository;
        this.reservaRepository = reservaRepository;
    }

    @Transactional(readOnly = true)
    public List<Libro> listarTodos() {
        return libroRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Libro> buscarPorIsbn(String isbn) {
        if (isbn == null) return Optional.empty();
        return libroRepository.findByIsbnAndActivoTrue(isbn.trim());
    }

    public Libro guardar(Libro libro) {
        if (libro.getIsbn() != null) {
            libro.setIsbn(libro.getIsbn().trim());
        }
        // El ISBN es la llave primaria: save() con un ISBN existente sobrescribiría (o reactivaría) otro libro
        if (libro.getIsbn() == null || libro.getIsbn().isBlank()) {
            throw new DatoInvalidoException("isbn", "El código ISBN es obligatorio.");
        }
        libroRepository.findById(libro.getIsbn()).ifPresent(existente -> {
            String detalle = Boolean.TRUE.equals(existente.getActivo())
                    ? "Ya existe un libro registrado con el ISBN " + existente.getIsbn() + "."
                    : "El ISBN " + existente.getIsbn() + " pertenece a un libro dado de baja; no se puede reutilizar.";
            throw new DatoInvalidoException("isbn", detalle);
        });
        validarRelaciones(libro);
        libro.setActivo(true);
        return libroRepository.save(libro);
    }

    public Optional<Libro> actualizar(String isbn, Libro libroActualizado) {
        if (isbn == null) return Optional.empty();
        return libroRepository.findByIsbnAndActivoTrue(isbn.trim()).map(existente -> {
            validarRelaciones(libroActualizado);
            existente.setTitulo(libroActualizado.getTitulo());
            existente.setSinopsis(libroActualizado.getSinopsis());
            existente.setIdAutor(libroActualizado.getIdAutor());
            existente.setIdCategoria(libroActualizado.getIdCategoria());
            existente.setIdEditorial(libroActualizado.getIdEditorial());
            existente.setAnioPublicacion(libroActualizado.getAnioPublicacion());
            return libroRepository.save(existente);
        });
    }

    public boolean eliminar(String isbn) {
        if (isbn == null) return false;
        return libroRepository.findByIsbnAndActivoTrue(isbn.trim()).map(existente -> {
            int ejemplares = ejemplarRepository.findByIsbnAndActivoTrue(existente.getIsbn()).size();
            if (ejemplares > 0) {
                throw new ReglaNegocioException("No se puede eliminar el libro porque tiene " + ejemplares + " ejemplar(es) registrado(s). Elimina primero sus ejemplares.");
            }
            int reservas = reservaRepository.findByIsbnAndEstadoIgnoreCaseAndActivoTrue(existente.getIsbn(), "PENDIENTE").size();
            if (reservas > 0) {
                throw new ReglaNegocioException("No se puede eliminar el libro porque tiene " + reservas + " reserva(s) pendiente(s). Atiéndelas o cancélalas primero.");
            }
            existente.setActivo(false);
            libroRepository.save(existente);
            return true;
        }).orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean existe(String isbn) {
        return isbn != null && libroRepository.findByIsbnAndActivoTrue(isbn.trim()).isPresent();
    }

    /** Autor, categoría y editorial deben existir y estar activos; el año no puede ser futuro. */
    private void validarRelaciones(Libro libro) {
        if (libro.getIdAutor() != null && autorRepository.findByIdAndActivoTrue(libro.getIdAutor()).isEmpty()) {
            throw new DatoInvalidoException("idAutor", "El autor seleccionado no existe o fue dado de baja.");
        }
        if (libro.getIdCategoria() != null && categoriaRepository.findByIdAndActivoTrue(libro.getIdCategoria()).isEmpty()) {
            throw new DatoInvalidoException("idCategoria", "La categoría seleccionada no existe o fue dada de baja.");
        }
        if (libro.getIdEditorial() != null && editorialRepository.findByIdAndActivoTrue(libro.getIdEditorial()).isEmpty()) {
            throw new DatoInvalidoException("idEditorial", "La editorial seleccionada no existe o fue dada de baja.");
        }
        if (libro.getAnioPublicacion() != null && libro.getAnioPublicacion() > Year.now().getValue()) {
            throw new DatoInvalidoException("anioPublicacion", "El año de publicación no puede ser posterior al año actual.");
        }
    }
}
