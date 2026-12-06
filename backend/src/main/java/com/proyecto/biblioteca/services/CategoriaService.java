package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.models.Categoria;
import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.repositories.CategoriaRepository;
import com.proyecto.biblioteca.repositories.LibroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final LibroRepository libroRepository;

    public CategoriaService(CategoriaRepository categoriaRepository, LibroRepository libroRepository) {
        this.categoriaRepository = categoriaRepository;
        this.libroRepository = libroRepository;
    }

    @Transactional(readOnly = true)
    public List<Categoria> listarTodas() {
        return categoriaRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Categoria> buscarPorId(Long id) {
        if (id == null) return Optional.empty();
        return categoriaRepository.findByIdAndActivoTrue(id);
    }

    public Categoria guardar(Categoria categoria) {
        // Un POST nunca debe sobrescribir ni reactivar un registro existente enviando su id
        categoria.setId(null);
        categoria.setActivo(true);
        validarNombreUnico(null, categoria.getNombre());
        return categoriaRepository.save(categoria);
    }

    public Optional<Categoria> actualizar(Long id, Categoria categoriaActualizada) {
        return categoriaRepository.findByIdAndActivoTrue(id).map(existente -> {
            validarNombreUnico(id, categoriaActualizada.getNombre());
            existente.setNombre(categoriaActualizada.getNombre());
            existente.setDescripcion(categoriaActualizada.getDescripcion());
            return categoriaRepository.save(existente);
        });
    }

    public boolean eliminar(Long id) {
        if (id == null) return false;
        return categoriaRepository.findByIdAndActivoTrue(id).map(categoria -> {
            int libros = libroRepository.findByIdCategoriaAndActivoTrue(id).size();
            if (libros > 0) {
                throw new ReglaNegocioException("No se puede eliminar la categoría porque tiene " + libros + " libro(s) activo(s) en el catálogo.");
            }
            categoria.setActivo(false);
            categoriaRepository.save(categoria);
            return true;
        }).orElse(false);
    }

    /**
     * El nombre es UNIQUE en la tabla: se valida contra todos los registros, incluidos los dados de baja
     * lógicamente, para devolver un mensaje claro en lugar de un error de base de datos.
     */
    private void validarNombreUnico(Long id, String nombre) {
        if (nombre == null) return;
        categoriaRepository.findFirstByNombreIgnoreCase(nombre.trim())
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    String detalle = Boolean.TRUE.equals(otro.getActivo()) ? "" : " (está dada de baja)";
                    throw new DatoInvalidoException("nombre", "Ya existe la categoría '" + otro.getNombre() + "'" + detalle + ".");
                });
    }
}
