package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.models.Editorial;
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
        if (editorial.getActivo() == null) {
            editorial.setActivo(true);
        }
        return editorialRepository.save(editorial);
    }

    public Optional<Editorial> actualizar(Long id, Editorial editorialActualizada) {
        return editorialRepository.findByIdAndActivoTrue(id).map(existente -> {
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
}
