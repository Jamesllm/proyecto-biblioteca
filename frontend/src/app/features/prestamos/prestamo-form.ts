import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Ejemplar, Libro, ROLES_LECTOR, Usuario } from '../../core/models/models';
import { LibroService } from '../../core/services/libro.service';
import { NotificacionService } from '../../core/services/notificacion.service';
import { PrestamoService } from '../../core/services/prestamo.service';
import { UsuarioService } from '../../core/services/usuario.service';
import { mensajeError } from '../../core/utils/api-error';
import { etiquetaEnum } from '../../core/utils/texto';
import { Autocompletar, OpcionAutocompletar } from '../../shared/components/autocompletar';
import { FieldError } from '../../shared/components/field-error';

@Component({
  selector: 'app-prestamo-form',
  imports: [ReactiveFormsModule, RouterLink, FieldError, Autocompletar],
  templateUrl: './prestamo-form.html',
})
export class PrestamoForm implements OnInit {
  private readonly prestamos = inject(PrestamoService);
  private readonly libros = inject(LibroService);
  private readonly usuarios = inject(UsuarioService);
  private readonly router = inject(Router);
  private readonly notificaciones = inject(NotificacionService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly fb = inject(NonNullableFormBuilder);

  private readonly lectores = signal<Usuario[]>([]);
  private readonly catalogo = signal<Libro[]>([]);
  protected readonly disponibles = signal<Ejemplar[]>([]);
  /** ISBN de los libros que el lector elegido todavía no devuelve. */
  private readonly isbnPrestados = signal<string[]>([]);
  protected readonly enviando = signal(false);
  protected readonly error = signal('');

  protected readonly form = this.fb.group({
    idUsuario: this.fb.control<number | null>(null, Validators.required),
    isbn: ['', Validators.required],
    idEjemplar: this.fb.control<number | null>(null, Validators.required),
  });
  private readonly valores = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  protected readonly opcionesLectores = computed<OpcionAutocompletar[]>(() =>
    this.lectores().map((u) => ({ valor: u.id, etiqueta: u.nombre, detalle: `DNI ${u.dni ?? '—'} · ${etiquetaEnum(u.estado)}` })),
  );
  protected readonly opcionesLibros = computed<OpcionAutocompletar[]>(() =>
    this.catalogo().map((l) => ({ valor: l.isbn, etiqueta: l.titulo, detalle: `${l.autor?.nombre ?? ''} · ISBN ${l.isbn}` })),
  );
  protected readonly opcionesEjemplares = computed<OpcionAutocompletar[]>(() =>
    this.disponibles().map((e) => ({
      valor: e.id,
      etiqueta: `Copia N.° ${e.numeroCopia}`,
      detalle: `${e.ubicacion || 'Sin ubicación'} · ${etiquetaEnum(e.estadoConservacion)}`,
    })),
  );

  /** Reglas que el backend también valida; aquí se avisan antes de enviar. */
  protected readonly bloqueo = computed(() => {
    const { idUsuario, isbn } = this.valores();
    const lector = this.lectores().find((u) => u.id === idUsuario);
    if (lector && lector.estado !== 'ACTIVO') {
      return `${lector.nombre} está ${etiquetaEnum(lector.estado).toLowerCase()} y no puede recibir préstamos`;
    }
    if (lector && isbn && this.isbnPrestados().includes(isbn)) {
      return 'El lector ya tiene un préstamo sin devolver de este libro';
    }
    return '';
  });

  ngOnInit(): void {
    forkJoin({ usuarios: this.usuarios.listar(), libros: this.libros.listar() }).subscribe({
      next: ({ usuarios, libros }) => {
        this.lectores.set(usuarios.filter((u) => ROLES_LECTOR.includes(u.rol)));
        this.catalogo.set(libros);
      },
      error: (error: unknown) => this.error.set(mensajeError(error)),
    });

    this.form.controls.isbn.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((isbn) => this.cargarDisponibles(isbn));
    this.form.controls.idUsuario.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((id) => this.cargarPrestamosDelLector(id));
  }

  protected registrar(): void {
    if (this.form.invalid || this.bloqueo()) {
      this.form.markAllAsTouched();
      return;
    }
    const { idEjemplar, idUsuario } = this.form.getRawValue();
    this.enviando.set(true);
    this.error.set('');
    this.prestamos.registrar(idEjemplar!, idUsuario!).subscribe({
      next: (prestamo) => {
        this.notificaciones.exito('Préstamo registrado');
        void this.router.navigate(['/prestamos', prestamo.id]);
      },
      error: (error: unknown) => {
        this.error.set(mensajeError(error));
        this.enviando.set(false);
      },
    });
  }

  private cargarDisponibles(isbn: string): void {
    this.form.controls.idEjemplar.reset(null);
    this.disponibles.set([]);
    if (!isbn) {
      return;
    }
    this.libros.ejemplaresDisponibles(isbn).subscribe({
      next: (ejemplares) => this.disponibles.set(ejemplares),
      error: (error: unknown) => this.error.set(mensajeError(error)),
    });
  }

  private cargarPrestamosDelLector(id: number | null): void {
    this.isbnPrestados.set([]);
    if (id === null) {
      return;
    }
    this.usuarios.prestamosActivos(id).subscribe({
      next: (prestamos) => this.isbnPrestados.set(prestamos.map((p) => p.libro?.isbn ?? '').filter(Boolean)),
      error: (error: unknown) => this.error.set(mensajeError(error)),
    });
  }
}
