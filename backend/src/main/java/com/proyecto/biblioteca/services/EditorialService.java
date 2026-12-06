package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.models.Editorial;
import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.repositories.EditorialRepository;
import com.proyecto.biblioteca.repositories.LibroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class EditorialService {

    private final EditorialRepository editorialRepository;
    private final LibroRepository libroRepository;

    public EditorialService(EditorialRepository editorialRepository, LibroRepository libroRepository) {
        this.editorialRepository = editorialRepository;
        this.libroRepository = libroRepository;
    }

    @Transactional(readOnly = true)
    public List<Editorial> listarTodas() {
        return editorialRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Editorial> buscarPorId(Long id) {
        if (id == null) return Optional.empty();
        return editorialRepository.findByIdAndActivoTrue(id);
    }

    public Editorial guardar(Editorial editorial) {
        // Un POST nunca debe sobrescribir ni reactivar un registro existente enviando su id
        editorial.setId(null);
        editorial.setActivo(true);
        validarNombreUnico(null, editorial.getNombre());
        return editorialRepository.save(editorial);
    }

    public Optional<Editorial> actualizar(Long id, Editorial editorialActualizada) {
        return editorialRepository.findByIdAndActivoTrue(id).map(existente -> {
            validarNombreUnico(id, editorialActualizada.getNombre());
            existente.setNombre(editorialActualizada.getNombre());
            existente.setPais(editorialActualizada.getPais());
            existente.setContacto(editorialActualizada.getContacto());
            return editorialRepository.save(existente);
        });
    }

    public boolean eliminar(Long id) {
        if (id == null) return false;
        return editorialRepository.findByIdAndActivoTrue(id).map(editorial -> {
            int libros = libroRepository.findByIdEditorialAndActivoTrue(id).size();
            if (libros > 0) {
                throw new ReglaNegocioException("No se puede eliminar la editorial porque tiene " + libros + " libro(s) activo(s) en el catálogo.");
            }
            editorial.setActivo(false);
            editorialRepository.save(editorial);
            return true;
        }).orElse(false);
    }

    /**
     * El nombre es UNIQUE en la tabla: se valida contra todos los registros, incluidos los dados de baja
     * lógicamente, para devolver un mensaje claro en lugar de un error de base de datos.
     */
    private void validarNombreUnico(Long id, String nombre) {
        if (nombre == null) return;
        editorialRepository.findFirstByNombreIgnoreCase(nombre.trim())
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    String detalle = Boolean.TRUE.equals(otro.getActivo()) ? "" : " (está dada de baja)";
                    throw new DatoInvalidoException("nombre", "Ya existe la editorial '" + otro.getNombre() + "'" + detalle + ".");
                });
    }
}
