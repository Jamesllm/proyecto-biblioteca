package com.proyecto.biblioteca;

import com.proyecto.biblioteca.exceptions.DatoInvalidoException;
import com.proyecto.biblioteca.exceptions.ReglaNegocioException;
import com.proyecto.biblioteca.models.*;
import com.proyecto.biblioteca.repositories.*;
import com.proyecto.biblioteca.services.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias (sin base de datos) de las reglas de integridad del Proyecto Final:
 * borrado lógico solo cuando no hay relaciones vigentes, y validaciones de datos y estados.
 */
class ValidacionesIntegridadTests {

    private AutorRepository autorRepo;
    private CategoriaRepository categoriaRepo;
    private EditorialRepository editorialRepo;
    private LibroRepository libroRepo;
    private EjemplarRepository ejemplarRepo;
    private UsuarioRepository usuarioRepo;
    private PrestamoRepository prestamoRepo;
    private MultaRepository multaRepo;
    private PagoMultaRepository pagoRepo;
    private ReservaRepository reservaRepo;

    @BeforeEach
    void setUp() {
        autorRepo = mock(AutorRepository.class);
        categoriaRepo = mock(CategoriaRepository.class);
        editorialRepo = mock(EditorialRepository.class);
        libroRepo = mock(LibroRepository.class);
        ejemplarRepo = mock(EjemplarRepository.class);
        usuarioRepo = mock(UsuarioRepository.class);
        prestamoRepo = mock(PrestamoRepository.class);
        multaRepo = mock(MultaRepository.class);
        pagoRepo = mock(PagoMultaRepository.class);
        reservaRepo = mock(ReservaRepository.class);
    }

    private MultaService multaService() {
        return new MultaService(multaRepo, pagoRepo, prestamoRepo, usuarioRepo);
    }

    private UsuarioService usuarioService() {
        return new UsuarioService(usuarioRepo, prestamoRepo, multaRepo, reservaRepo, new BCryptPasswordEncoder());
    }

    private EjemplarService ejemplarService() {
        return new EjemplarService(ejemplarRepo, prestamoRepo, libroRepo);
    }

    private LibroService libroService() {
        return new LibroService(libroRepo, ejemplarRepo, autorRepo, categoriaRepo, editorialRepo, reservaRepo);
    }

    private PrestamoService prestamoService() {
        return new PrestamoService(prestamoRepo, ejemplarService(), libroService(), usuarioService(), multaService(), reservaRepo);
    }

    private static Prestamo prestamo(String estado) {
        Prestamo p = new Prestamo(1L, 10L, 5L, LocalDateTime.now().minusDays(3), LocalDateTime.now().plusDays(11), null, estado);
        p.setActivo(true);
        return p;
    }

    private static Multa multa(String estado) {
        return new Multa(7L, 1L, 5L, "RETRASO", 0L, 1, 2.5, "Retraso", LocalDateTime.now(), estado);
    }

    @Nested
    class Prestamos {
        @Test
        void noSeEliminaUnPrestamoSinDevolver() {
            when(prestamoRepo.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(prestamo("ACTIVO")));
            assertThatThrownBy(() -> prestamoService().eliminar(1L))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("sin devolver");
            verify(prestamoRepo, never()).save(any());
        }

        @Test
        void noSeEliminaUnPrestamoConMultas() {
            when(prestamoRepo.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(prestamo("DEVUELTO")));
            when(multaRepo.findByIdPrestamoAndActivoTrueOrderByIdAsc(1L)).thenReturn(List.of(multa("PAGADA")));
            assertThatThrownBy(() -> prestamoService().eliminar(1L))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("multa");
        }

        @Test
        void unPrestamoDevueltoSinMultasSeDaDeBajaLogicamente() {
            Prestamo devuelto = prestamo("DEVUELTO");
            when(prestamoRepo.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(devuelto));
            when(multaRepo.findByIdPrestamoAndActivoTrueOrderByIdAsc(1L)).thenReturn(List.of());
            assertThat(prestamoService().eliminar(1L)).isTrue();
            assertThat(devuelto.getActivo()).isFalse();
            verify(prestamoRepo).save(devuelto);
            verify(prestamoRepo, never()).delete(any());
            verify(prestamoRepo, never()).deleteById(anyLong());
        }

        @Test
        void elEstadoNoSeEditaManualmente() {
            when(prestamoRepo.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(prestamo("ACTIVO")));
            Prestamo cambios = prestamo("DEVUELTO");
            assertThatThrownBy(() -> prestamoService().actualizar(1L, cambios))
                    .isInstanceOf(ReglaNegocioException.class);
        }
    }

    @Nested
    class Multas {
        @Test
        void noSeEliminaUnaMultaPendiente() {
            when(multaRepo.findByIdAndActivoTrue(7L)).thenReturn(Optional.of(multa("PENDIENTE")));
            assertThatThrownBy(() -> multaService().eliminar(7L))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("Anúlala");
        }

        @Test
        void noSeEliminaUnaMultaPagada() {
            when(multaRepo.findByIdAndActivoTrue(7L)).thenReturn(Optional.of(multa("PAGADA")));
            assertThatThrownBy(() -> multaService().eliminar(7L))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("pago");
        }

        @Test
        void unaMultaAnuladaSinPagosSeDaDeBajaLogicamente() {
            Multa anulada = multa("ANULADA");
            when(multaRepo.findByIdAndActivoTrue(7L)).thenReturn(Optional.of(anulada));
            when(pagoRepo.findByIdMultaAndActivoTrue(7L)).thenReturn(List.of());
            assertThat(multaService().eliminar(7L)).isTrue();
            assertThat(anulada.getActivo()).isFalse();
        }

        @Test
        void noSeAnulaUnaMultaPagada() {
            when(multaRepo.findByIdAndActivoTrue(7L)).thenReturn(Optional.of(multa("PAGADA")));
            assertThatThrownBy(() -> multaService().anularMulta(7L)).isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        void anularLaUltimaMultaPendienteLevantaLaSancion() {
            Usuario sancionado = new Usuario(5L, "12345678", "Ana", "ana@mail.com", "x", null, null, null, null, "SANCIONADO");
            when(multaRepo.findByIdAndActivoTrue(7L)).thenReturn(Optional.of(multa("PENDIENTE")));
            when(multaRepo.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(5L, "PENDIENTE")).thenReturn(List.of());
            when(usuarioRepo.findByIdAndActivoTrue(5L)).thenReturn(Optional.of(sancionado));
            assertThat(multaService().anularMulta(7L)).isTrue();
            assertThat(sancionado.getEstado()).isEqualTo("ACTIVO");
        }

        @Test
        void unPagoRegistradoNoSePuedeEliminar() {
            PagoMulta pago = new PagoMulta(3L, 7L, 2.5, LocalDateTime.now(), "EFECTIVO", "BOL-1");
            when(pagoRepo.findByIdAndActivoTrue(3L)).thenReturn(Optional.of(pago));
            PagoMultaService servicio = new PagoMultaService(pagoRepo, multaService(), usuarioService());
            assertThatThrownBy(() -> servicio.eliminar(3L)).isInstanceOf(ReglaNegocioException.class);
            assertThat(pago.getActivo()).isTrue();
        }
    }

    @Nested
    class Catalogo {
        @Test
        void noSeReutilizaElIsbnDeUnLibroDadoDeBaja() {
            Libro deBaja = new Libro("978-1", "Viejo", null, 1L, 1L, 1L, 2000);
            deBaja.setActivo(false);
            when(libroRepo.findById("978-1")).thenReturn(Optional.of(deBaja));
            Libro nuevo = new Libro("978-1", "Nuevo", null, 1L, 1L, 1L, 2020);
            assertThatThrownBy(() -> libroService().guardar(nuevo))
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessageContaining("dado de baja");
            verify(libroRepo, never()).save(any());
        }

        @Test
        void noSeEliminaUnLibroConReservasPendientes() {
            when(libroRepo.findByIsbnAndActivoTrue("978-1")).thenReturn(Optional.of(new Libro("978-1", "T", null, 1L, 1L, 1L, 2000)));
            when(ejemplarRepo.findByIsbnAndActivoTrue("978-1")).thenReturn(List.of());
            when(reservaRepo.findByIsbnAndEstadoIgnoreCaseAndActivoTrue("978-1", "PENDIENTE"))
                    .thenReturn(List.of(new Reserva(1L, "978-1", 5L, LocalDateTime.now(), null, "PENDIENTE")));
            assertThatThrownBy(() -> libroService().eliminar("978-1")).isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        void unLibroNoPuedeApuntarAUnAutorDadoDeBaja() {
            when(libroRepo.findById("978-2")).thenReturn(Optional.empty());
            when(autorRepo.findByIdAndActivoTrue(9L)).thenReturn(Optional.empty());
            Libro libro = new Libro("978-2", "T", null, 9L, 1L, 1L, 2000);
            assertThatThrownBy(() -> libroService().guardar(libro))
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessageContaining("autor");
        }

        @Test
        void noSeRepiteElNumeroDeCopiaDeUnLibro() {
            when(libroRepo.findByIsbnAndActivoTrue("978-1")).thenReturn(Optional.of(new Libro()));
            Ejemplar existente = new Ejemplar(4L, "978-1", 1, null, null, null);
            when(ejemplarRepo.findByIsbnAndNumeroCopia("978-1", 1)).thenReturn(List.of(existente));
            Ejemplar nuevo = new Ejemplar(null, "978-1", 1, null, null, null);
            assertThatThrownBy(() -> ejemplarService().guardar(nuevo)).isInstanceOf(DatoInvalidoException.class);
        }

        @Test
        void noSeMarcaPrestadoUnEjemplarAMano() {
            when(libroRepo.findByIsbnAndActivoTrue("978-1")).thenReturn(Optional.of(new Libro()));
            when(ejemplarRepo.findByIsbnAndNumeroCopia(anyString(), any())).thenReturn(List.of());
            Ejemplar nuevo = new Ejemplar(null, "978-1", 2, null, null, "PRESTADO");
            assertThatThrownBy(() -> ejemplarService().guardar(nuevo))
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessageContaining("PRESTADO");
        }

        @Test
        void noSeCambiaElEstadoDeUnEjemplarPrestado() {
            Ejemplar prestado = new Ejemplar(4L, "978-1", 1, null, null, "PRESTADO");
            when(ejemplarRepo.findByIdAndActivoTrue(4L)).thenReturn(Optional.of(prestado));
            when(ejemplarRepo.findByIsbnAndNumeroCopia(anyString(), any())).thenReturn(List.of(prestado));
            when(prestamoRepo.existsByIdEjemplarAndEstadoInAndActivoTrue(eq(4L), anyList())).thenReturn(true);
            Ejemplar cambios = new Ejemplar(null, "978-1", 1, null, null, "DISPONIBLE");
            assertThatThrownBy(() -> ejemplarService().actualizar(4L, cambios)).isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        void noSeDuplicaElNombreDeUnaCategoriaAunqueEsteDadaDeBaja() {
            Categoria deBaja = new Categoria(2L, "Poesía", null);
            deBaja.setActivo(false);
            when(categoriaRepo.findFirstByNombreIgnoreCase("poesía")).thenReturn(Optional.of(deBaja));
            CategoriaService servicio = new CategoriaService(categoriaRepo, libroRepo);
            assertThatThrownBy(() -> servicio.guardar(new Categoria(null, "poesía", null)))
                    .isInstanceOf(DatoInvalidoException.class)
                    .hasMessageContaining("dada de baja");
        }
    }

    @Nested
    class UsuariosYReservas {
        private Usuario admin() {
            return new Usuario(1L, "11111111", "Admin", "admin@biblioteca.com", "x", null, null, "EXTERNO", "ROLE_ADMIN", "ACTIVO");
        }

        @Test
        void unAdministradorNoPuedeEliminarseASiMismo() {
            when(usuarioRepo.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(admin()));
            assertThatThrownBy(() -> usuarioService().eliminar(1L, "admin@biblioteca.com"))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("propia cuenta");
        }

        @Test
        void noSeEliminaAlUnicoAdministrador() {
            when(usuarioRepo.findByIdAndActivoTrue(1L)).thenReturn(Optional.of(admin()));
            when(usuarioRepo.countByRolAndActivoTrue("ROLE_ADMIN")).thenReturn(1L);
            assertThatThrownBy(() -> usuarioService().eliminar(1L, "otro@biblioteca.com"))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("único administrador");
        }

        @Test
        void noSeEliminaUnUsuarioConReservasPendientes() {
            Usuario lector = new Usuario(5L, "12345678", "Ana", "ana@mail.com", "x", null, null, null, null, "ACTIVO");
            when(usuarioRepo.findByIdAndActivoTrue(5L)).thenReturn(Optional.of(lector));
            when(prestamoRepo.findByIdUsuarioAndEstadoInAndActivoTrue(eq(5L), anyList())).thenReturn(List.of());
            when(multaRepo.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(5L, "PENDIENTE")).thenReturn(List.of());
            when(reservaRepo.findByIdUsuarioAndEstadoIgnoreCaseAndActivoTrue(5L, "PENDIENTE"))
                    .thenReturn(List.of(new Reserva(1L, "978-1", 5L, LocalDateTime.now(), null, "PENDIENTE")));
            assertThatThrownBy(() -> usuarioService().eliminar(5L, "admin@biblioteca.com"))
                    .isInstanceOf(ReglaNegocioException.class)
                    .hasMessageContaining("reservas pendientes");
        }

        @Test
        void laContrasenaDeUnUsuarioNuevoSeGuardaCifrada() {
            when(usuarioRepo.findByDni(anyString())).thenReturn(Optional.empty());
            when(usuarioRepo.findByEmail(anyString())).thenReturn(Optional.empty());
            when(usuarioRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
            Usuario nuevo = new Usuario(null, "87654321", "Luis", "luis@mail.com", "secreta1", null, null, null, null, null);
            Usuario guardado = usuarioService().guardar(nuevo);
            assertThat(guardado.getPassword()).isNotEqualTo("secreta1").startsWith("$2");
        }

        @Test
        void noSeEliminaUnaReservaPendiente() {
            when(reservaRepo.findByIdAndActivoTrue(1L))
                    .thenReturn(Optional.of(new Reserva(1L, "978-1", 5L, LocalDateTime.now(), null, "PENDIENTE")));
            ReservaService servicio = new ReservaService(reservaRepo, libroRepo, usuarioRepo, prestamoService());
            assertThatThrownBy(() -> servicio.eliminar(1L)).isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        void noSeCancelaUnaReservaYaAtendida() {
            when(reservaRepo.findByIdAndActivoTrue(1L))
                    .thenReturn(Optional.of(new Reserva(1L, "978-1", 5L, LocalDateTime.now(), null, "ATENDIDA")));
            ReservaService servicio = new ReservaService(reservaRepo, libroRepo, usuarioRepo, prestamoService());
            assertThatThrownBy(() -> servicio.cancelarReserva(1L)).isInstanceOf(ReglaNegocioException.class);
        }
    }
}
