package com.proyecto.biblioteca.services;

import com.proyecto.biblioteca.models.Autor;
import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.repositories.AutorRepository;
import com.proyecto.biblioteca.repositories.LibroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class AutorService {

    private final AutorRepository autorRepository;
    private final LibroRepository libroRepository;

    public AutorService(AutorRepository autorRepository, LibroRepository libroRepository) {
        this.autorRepository = autorRepository;
        this.libroRepository = libroRepository;
    }

    @Transactional(readOnly = true)
    public List<Autor> listarTodos() {
        return autorRepository.findByActivoTrue();
    }

    @Transactional(readOnly = true)
    public Optional<Autor> buscarPorId(Long id) {
        if (id == null) return Optional.empty();
        return autorRepository.findByIdAndActivoTrue(id);
    }

    public Autor guardar(Autor autor) {
        // Un POST nunca debe sobrescribir ni reactivar un registro existente enviando su id
        autor.setId(null);
        autor.setActivo(true);
        validarNombreUnico(null, autor.getNombre());
        return autorRepository.save(autor);
    }

    public Optional<Autor> actualizar(Long id, Autor autorActualizado) {
        return autorRepository.findByIdAndActivoTrue(id).map(existente -> {
            validarNombreUnico(id, autorActualizado.getNombre());
            existente.setNombre(autorActualizado.getNombre());
            existente.setNacionalidad(autorActualizado.getNacionalidad());
            existente.setBiografia(autorActualizado.getBiografia());
            return autorRepository.save(existente);
        });
    }

    public boolean eliminar(Long id) {
        if (id == null) return false;
        return autorRepository.findByIdAndActivoTrue(id).map(autor -> {
            int libros = libroRepository.findByIdAutorAndActivoTrue(id).size();
            if (libros > 0) {
                throw new ReglaNegocioException("No se puede eliminar el autor porque tiene " + libros + " libro(s) activo(s) en el catálogo.");
            }
            autor.setActivo(false);
            autorRepository.save(autor);
            return true;
        }).orElse(false);
    }

    /** No se admiten dos autores activos con el mismo nombre (sin distinguir mayúsculas). */
    private void validarNombreUnico(Long id, String nombre) {
        if (nombre == null) return;
        autorRepository.findFirstByNombreIgnoreCaseAndActivoTrue(nombre.trim())
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    throw new DatoInvalidoException("nombre", "Ya existe un autor registrado con el nombre '" + otro.getNombre() + "'.");
                });
    }
}
