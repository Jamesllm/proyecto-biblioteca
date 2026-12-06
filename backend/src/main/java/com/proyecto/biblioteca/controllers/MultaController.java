package com.proyecto.biblioteca.controllers;

import com.proyecto.biblioteca.dto.PagoMultaRequestDTO;
import com.proyecto.biblioteca.models.Multa;
import com.proyecto.biblioteca.models.PagoMulta;
import com.proyecto.biblioteca.security.ControlAcceso;
import com.proyecto.biblioteca.services.MultaService;
import com.proyecto.biblioteca.services.PagoMultaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/multas")
public class MultaController {

    private final MultaService multaService;
    private final PagoMultaService pagoMultaService;
    private final ControlAcceso controlAcceso;

    public MultaController(MultaService multaService, PagoMultaService pagoMultaService, ControlAcceso controlAcceso) {
        this.multaService = multaService;
        this.pagoMultaService = pagoMultaService;
        this.controlAcceso = controlAcceso;
    }

    @GetMapping
    public ResponseEntity<List<Multa>> listarTodas() {
        return ResponseEntity.ok(multaService.listarTodas());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> buscarPorId(@PathVariable Long id) {
        return multaService.buscarPorId(id)
                .map(multa -> {
                    controlAcceso.verificarPropietario(multa.getIdUsuario());
                    return ResponseEntity.ok(multa);
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @GetMapping("/usuario/{idUsuario}")
    public ResponseEntity<List<Multa>> listarPorUsuario(@PathVariable Long idUsuario) {
        controlAcceso.verificarPropietario(idUsuario);
        return ResponseEntity.ok(multaService.listarPorUsuario(idUsuario));
    }

    @GetMapping("/usuario/{idUsuario}/pendientes")
    public ResponseEntity<List<Multa>> listarPendientesPorUsuario(@PathVariable Long idUsuario) {
        controlAcceso.verificarPropietario(idUsuario);
        return ResponseEntity.ok(multaService.listarPendientesPorUsuario(idUsuario));
    }

    @PostMapping
    public ResponseEntity<?> registrarMulta(@Valid @RequestBody Multa multa) {
        try {
            Multa nueva = multaService.registrarMulta(multa);
            return ResponseEntity.status(HttpStatus.CREATED).body(nueva);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }

    /**
     * Endpoint para pagar una multa, registrar el comprobante y desbloquear al usuario
     */
    @PostMapping("/{id}/pagar")
    public ResponseEntity<?> pagarMulta(@PathVariable Long id, @Valid @RequestBody PagoMultaRequestDTO dto) {
        // Un lector solo puede pagar sus propias multas
        multaService.buscarPorId(id).ifPresent(multa -> controlAcceso.verificarPropietario(multa.getIdUsuario()));
        try {
            PagoMulta pago = pagoMultaService.procesarPago(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(pago);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> actualizar(@PathVariable Long id, @Valid @RequestBody Multa multa) {
        return multaService.actualizar(id, multa)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    /** Anula una multa PENDIENTE (emitida por error) y levanta la sanción si ya no quedan pendientes. */
    @PutMapping("/{id}/anular")
    public ResponseEntity<?> anular(@PathVariable Long id) {
        if (multaService.anularMulta(id)) {
            return ResponseEntity.ok(java.util.Map.of("mensaje", "Multa anulada"));
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    /** Baja lógica: solo multas ANULADAS; las pendientes se anulan y las pagadas se conservan. */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        if (multaService.eliminar(id)) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
}
