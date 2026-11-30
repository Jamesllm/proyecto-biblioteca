import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { DevolucionRequest, PrestamoDetallado } from '../../core/models/models';
import { NotificacionService } from '../../core/services/notificacion.service';
import { PrestamoService } from '../../core/services/prestamo.service';
import { aplicarErroresServidor, mensajeError } from '../../core/utils/api-error';
import { ahoraLocal } from '../../core/utils/fechas';
import { fechaDesde } from '../../core/validators/validadores';
import { FieldError } from '../../shared/components/field-error';
import { SolesPipe } from '../../shared/pipes/soles.pipe';
import { EtiquetaPipe } from '../../shared/pipes/etiqueta.pipe';

/** Tarifa de mora definida en el backend (PrestamoService.TARIFA_DIARIA_MORA). */
const TARIFA_DIARIA_MORA = 2.5;

@Component({
  selector: 'app-devolucion-form',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, FieldError, SolesPipe, EtiquetaPipe],
  templateUrl: './devolucion-form.html',
})
export class DevolucionForm implements OnInit {
  private readonly api = inject(PrestamoService);
  private readonly router = inject(Router);
  private readonly notificaciones = inject(NotificacionService);
  private readonly fb = inject(NonNullableFormBuilder);

  /** Parámetro de ruta :id. */
  readonly id = input.required<string>();

  protected readonly conservaciones = ['EXCELENTE', 'BUENO', 'REGULAR', 'DETERIORADO', 'DAÑADO', 'EXTRAVIADO'];
  protected readonly prestamo = signal<PrestamoDetallado | null>(null);
  protected readonly enviando = signal(false);
  protected readonly error = signal('');

  protected readonly form = this.fb.group({
    fechaHoraDevolucionReal: [
      ahoraLocal(),
      [Validators.required, fechaDesde(() => this.prestamo()?.fechaHoraPrestamo ?? null)],
    ],
    estadoConservacion: ['BUENO', Validators.required],
    montoDanoExtra: this.fb.control<number | null>(null, Validators.min(0)),
    observaciones: [''],
  });
  private readonly valores = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  /** Misma fórmula del backend: horas de retraso redondeadas hacia arriba en días, mínimo 1. */
  protected readonly moraEstimada = computed(() => {
    const prestamo = this.prestamo();
    const fecha = this.valores().fechaHoraDevolucionReal;
    if (!prestamo || !fecha) {
      return null;
    }
    const retrasoMs = new Date(fecha).getTime() - new Date(prestamo.fechaHoraDevolucionEsperada).getTime();
    if (retrasoMs <= 0) {
      return null;
    }
    const horas = Math.floor(retrasoMs / 3_600_000);
    const dias = Math.max(1, Math.ceil(horas / 24));
    return { dias, monto: dias * TARIFA_DIARIA_MORA };
  });

  ngOnInit(): void {
    this.api.detalle(this.id()).subscribe({
      next: (prestamo) => {
        this.prestamo.set(prestamo);
        this.form.controls.fechaHoraDevolucionReal.updateValueAndValidity();
        if (prestamo.estadoPrestamo === 'DEVUELTO') {
          this.error.set('Este préstamo ya fue devuelto');
        }
      },
      error: (error: unknown) => this.error.set(mensajeError(error)),
    });
  }

  protected registrar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { fechaHoraDevolucionReal, estadoConservacion, montoDanoExtra, observaciones } = this.form.getRawValue();
    const datos: DevolucionRequest = {
      fechaHoraDevolucionReal: `${fechaHoraDevolucionReal}:00`,
      estadoConservacion,
      observaciones: observaciones || undefined,
      montoDanoExtra: montoDanoExtra ?? undefined,
    };

    this.enviando.set(true);
    this.error.set('');
    this.api.devolver(this.id(), datos).subscribe({
      next: () => {
        this.notificaciones.exito('Devolución registrada');
        void this.router.navigate(['/prestamos', this.id()]);
      },
      error: (error: unknown) => {
        aplicarErroresServidor(this.form, error);
        this.error.set(mensajeError(error));
        this.enviando.set(false);
      },
    });
  }
}
