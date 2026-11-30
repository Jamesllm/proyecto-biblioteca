import { Component, computed, effect, forwardRef, input, signal, untracked } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { normalizar } from '../../core/utils/texto';

export interface OpcionAutocompletar {
  valor: string | number;
  etiqueta: string;
  detalle?: string;
}

let siguienteId = 0;

/**
 * Campo de búsqueda con lista de sugerencias. Funciona como control de formulario
 * (ControlValueAccessor): el valor del formulario es el `valor` de la opción elegida.
 */
@Component({
  selector: 'app-autocompletar',
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => Autocompletar), multi: true }],
  template: `
    <input
      type="text"
      role="combobox"
      autocomplete="off"
      aria-autocomplete="list"
      [attr.aria-expanded]="abierto()"
      [attr.aria-controls]="idLista"
      [placeholder]="placeholder()"
      [value]="texto()"
      [disabled]="deshabilitado()"
      (input)="escribir($any($event.target).value)"
      (focus)="abierto.set(true)"
      (blur)="salir()"
      (keydown)="teclado($event)"
    />
    @if (abierto() && !deshabilitado()) {
      <ul class="lista" role="listbox" [id]="idLista">
        @for (opcion of filtradas(); track opcion.valor; let i = $index) {
          <li
            role="option"
            [attr.aria-selected]="i === activo()"
            [class.activo]="i === activo()"
            (mousedown)="$event.preventDefault(); elegir(opcion)"
          >
            <span>{{ opcion.etiqueta }}</span>
            @if (opcion.detalle) {
              <small>{{ opcion.detalle }}</small>
            }
          </li>
        } @empty {
          <li class="vacio">{{ mensajeVacio() }}</li>
        }
      </ul>
    }
  `,
  styles: `
    @use 'variables' as *;

    :host {
      position: relative;
      display: block;
    }

    :host(.ng-invalid.ng-touched) input {
      border-color: $color-peligro;
    }

    .lista {
      position: absolute;
      z-index: 20;
      top: calc(100% + 4px);
      right: 0;
      left: 0;
      max-height: 260px;
      margin: 0;
      padding: $espacio-xs 0;
      overflow-y: auto;
      border: 1px solid $color-borde;
      border-radius: $radio;
      background: $color-superficie;
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.06);
      list-style: none;
    }

    li {
      display: flex;
      flex-direction: column;
      padding: $espacio-s $espacio-sm;
      cursor: pointer;

      &.activo {
        background: $color-neutro-fondo;
      }

      small {
        color: $color-tinta-tenue;
        font-size: $texto-xs;
        line-height: 16px;
      }
    }

    .vacio {
      color: $color-tinta-suave;
      cursor: default;
    }
  `,
})
export class Autocompletar implements ControlValueAccessor {
  readonly opciones = input<OpcionAutocompletar[]>([]);
  readonly placeholder = input('Escribe para buscar');
  readonly mensajeVacio = input('Sin resultados');

  protected readonly idLista = `autocompletar-${siguienteId++}`;
  protected readonly texto = signal('');
  protected readonly abierto = signal(false);
  protected readonly activo = signal(0);
  protected readonly deshabilitado = signal(false);
  private readonly valor = signal<string | number | null>(null);

  private alCambiar: (valor: string | number | null) => void = () => {};
  private alTocar: () => void = () => {};

  /** Con una opción ya elegida se muestran todas; mientras se escribe, solo las coincidencias. */
  protected readonly filtradas = computed(() => {
    const elegida = this.opciones().find((o) => o.valor === this.valor());
    const termino = elegida && elegida.etiqueta === this.texto() ? '' : normalizar(this.texto());
    return this.opciones()
      .filter((o) => normalizar(`${o.etiqueta} ${o.detalle ?? ''}`).includes(termino))
      .slice(0, 8);
  });

  constructor() {
    // Si el valor llega antes que las opciones, muestra la etiqueta cuando estén disponibles.
    effect(() => {
      const elegida = this.opciones().find((o) => o.valor === this.valor());
      if (elegida) {
        untracked(() => this.texto.set(elegida.etiqueta));
      }
    });
  }

  writeValue(valor: string | number | null): void {
    this.valor.set(valor ?? null);
    if (valor === null || valor === undefined || valor === '') {
      this.texto.set('');
    }
  }

  registerOnChange(fn: (valor: string | number | null) => void): void {
    this.alCambiar = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.alTocar = fn;
  }

  setDisabledState(deshabilitado: boolean): void {
    this.deshabilitado.set(deshabilitado);
  }

  protected escribir(texto: string): void {
    this.texto.set(texto);
    this.abierto.set(true);
    this.activo.set(0);
    if (this.valor() !== null) {
      // Al editar el texto se descarta la opción elegida hasta elegir otra.
      this.valor.set(null);
      this.alCambiar(null);
    }
  }

  protected elegir(opcion: OpcionAutocompletar): void {
    this.valor.set(opcion.valor);
    this.texto.set(opcion.etiqueta);
    this.abierto.set(false);
    this.alCambiar(opcion.valor);
  }

  protected salir(): void {
    this.abierto.set(false);
    this.alTocar();
  }

  protected teclado(evento: KeyboardEvent): void {
    const total = this.filtradas().length;
    if (evento.key === 'ArrowDown' && total) {
      evento.preventDefault();
      this.abierto.set(true);
      this.activo.update((i) => (i + 1) % total);
    } else if (evento.key === 'ArrowUp' && total) {
      evento.preventDefault();
      this.activo.update((i) => (i - 1 + total) % total);
    } else if (evento.key === 'Enter' && this.abierto()) {
      evento.preventDefault();
      const opcion = this.filtradas()[this.activo()];
      if (opcion) {
        this.elegir(opcion);
      }
    } else if (evento.key === 'Escape') {
      this.abierto.set(false);
    }
  }
}
