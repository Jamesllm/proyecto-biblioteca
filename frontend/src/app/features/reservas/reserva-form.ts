import { Component, inject, input, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Libro, PrestamoDetallado, Reserva } from '../../core/models/models';
import { AuthService } from '../../core/services/auth.service';
import { LibroService } from '../../core/services/libro.service';
import { NotificacionService } from '../../core/services/notificacion.service';
import { ReservaService } from '../../core/services/reserva.service';
import { UsuarioService } from '../../core/services/usuario.service';
import { aplicarErroresServidor, mensajeError } from '../../core/utils/api-error';
import { ahoraLocal } from '../../core/utils/fechas';
import { fechaFutura } from '../../core/validators/validadores';
import { FieldError } from '../../shared/components/field-error';

/** Una reserva bloquea el libro mientras esté PENDIENTE y no haya vencido (misma regla del backend). */
function reservaVigente(reserva: Reserva): boolean {
  return (
    reserva.estado === 'PENDIENTE' &&
    (!reserva.fechaHoraExpiracion || new Date(reserva.fechaHoraExpiracion) > new Date())
  );
}

@Component({
  selector: 'app-reserva-form',
  imports: [ReactiveFormsModule, RouterLink, FieldError],
  templateUrl: './reserva-form.html',
})
export class ReservaForm implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly reservas = inject(ReservaService);
  private readonly libros = inject(LibroService);
  private readonly usuarios = inject(UsuarioService);
  private readonly router = inject(Router);
  private readonly notificaciones = inject(NotificacionService);
  private readonly fb = inject(NonNullableFormBuilder);

  /** Parámetro de ruta :isbn. */
  readonly isbn = input.required<string>();

  protected readonly libro = signal<Libro | null>(null);
  /** Motivo por el que no se puede reservar; vacío si la reserva está permitida. */
  protected readonly bloqueo = signal('');
  protected readonly enviando = signal(false);
  protected readonly error = signal('');
  protected readonly fechaMinima = ahoraLocal();

  protected readonly form = this.fb.group({
    fechaHoraReserva: ['', [Validators.required, fechaFutura]],
  });

  ngOnInit(): void {
    this.libros.obtener(this.isbn()).subscribe({
      next: (libro) => this.libro.set(libro),
      error: (error: unknown) => this.error.set(mensajeError(error)),
    });

    const idUsuario = this.auth.sesion()!.id;
    forkJoin({
      reservasDelLibro: this.reservas.deLibro(this.isbn()),
      prestamos: this.usuarios.prestamosActivos(idUsuario),
    }).subscribe({
      next: ({ reservasDelLibro, prestamos }) =>
        this.bloqueo.set(this.motivoBloqueo(idUsuario, reservasDelLibro, prestamos)),
      error: (error: unknown) => this.error.set(mensajeError(error)),
    });
  }

  protected reservar(): void {
    const sesion = this.auth.sesion();
    // Se revalida al enviar porque la hora elegida pudo pasar con el formulario abierto.
    this.form.controls.fechaHoraReserva.updateValueAndValidity();
    if (this.form.invalid || !sesion || this.bloqueo()) {
      this.form.markAllAsTouched();
      return;
    }
    const { fechaHoraReserva } = this.form.getRawValue();

    this.enviando.set(true);
    this.error.set('');
    this.reservas.crear(this.isbn(), sesion.id, `${fechaHoraReserva}:00`).subscribe({
      next: (reserva) => {
        this.notificaciones.exito('Reserva registrada');
        void this.router.navigate(['/reservas', reserva.id]);
      },
      error: (error: unknown) => {
        aplicarErroresServidor(this.form, error);
        this.error.set(mensajeError(error));
        this.enviando.set(false);
      },
    });
  }

  private motivoBloqueo(idUsuario: number, reservas: Reserva[], prestamos: PrestamoDetallado[]): string {
    const vigentes = reservas.filter(reservaVigente);
    if (vigentes.some((r) => r.idUsuario === idUsuario)) {
      return 'Ya tienes una reserva pendiente de este libro';
    }
    if (vigentes.length > 0) {
      return 'Este libro ya tiene una reserva pendiente de otro lector';
    }
    if (prestamos.some((p) => p.libro?.isbn === this.isbn())) {
      return 'Ya tienes este libro prestado';
    }
    return '';
  }
}
