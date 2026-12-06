package com.proyecto.biblioteca.controllers;

import com.proyecto.biblioteca.models.Reserva;
import com.proyecto.biblioteca.security.ControlAcceso;
import com.proyecto.biblioteca.services.ReservaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reservas")
public class ReservaController {

    private final ReservaService reservaService;
    private final ControlAcceso controlAcceso;

    public ReservaController(ReservaService reservaService, ControlAcceso controlAcceso) {
        this.reservaService = reservaService;
        this.controlAcceso = controlAcceso;
    }

    @GetMapping
    public ResponseEntity<List<Reserva>> listarTodas() {
        return ResponseEntity.ok(reservaService.listarTodas());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> buscarPorId(@PathVariable Long id) {
        return reservaService.buscarPorId(id)
                .map(reserva -> {
                    controlAcceso.verificarPropietario(reserva.getIdUsuario());
                    return ResponseEntity.ok(reserva);
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @GetMapping("/usuario/{idUsuario}")
    public ResponseEntity<List<Reserva>> listarPorUsuario(@PathVariable Long idUsuario) {
        controlAcceso.verificarPropietario(idUsuario);
        return ResponseEntity.ok(reservaService.listarPorUsuario(idUsuario));
    }

    @GetMapping("/libro/{isbn}")
    public ResponseEntity<List<Reserva>> listarPorIsbn(@PathVariable String isbn) {
        return ResponseEntity.ok(reservaService.listarPorIsbn(isbn));
    }

    @PostMapping
    public ResponseEntity<?> crear(@Valid @RequestBody Reserva reserva) {
        // Un lector solo puede reservar a su nombre
        controlAcceso.verificarPropietario(reserva.getIdUsuario());
        try {
            Reserva nueva = reservaService.crearReserva(reserva);
            return ResponseEntity.status(HttpStatus.CREATED).body(nueva);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    @PutMapping("/{id}/cancelar")
    public ResponseEntity<?> cancelar(@PathVariable Long id) {
        reservaService.buscarPorId(id).ifPresent(reserva -> controlAcceso.verificarPropietario(reserva.getIdUsuario()));
        if (reservaService.cancelarReserva(id)) {
            return ResponseEntity.ok("Reserva cancelada con éxito");
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PutMapping("/{id}/atender")
    public ResponseEntity<?> atender(@PathVariable Long id) {
        if (reservaService.atenderReserva(id)) {
            return ResponseEntity.ok("Reserva atendida");
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        if (reservaService.eliminar(id)) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
}
