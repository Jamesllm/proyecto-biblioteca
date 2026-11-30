import { Component, inject } from '@angular/core';
import { ConfirmacionService } from '../../core/services/confirmacion.service';

/** Diálogo modal para confirmar operaciones sensibles. */
@Component({
  selector: 'app-confirm-dialog',
  template: `
    @if (servicio.solicitud(); as solicitud) {
      <div class="fondo">
        <div class="dialogo" role="dialog" aria-modal="true">
          <h2>{{ solicitud.titulo }}</h2>
          <p>{{ solicitud.mensaje }}</p>
          <div class="acciones">
            <button type="button" class="btn" (click)="servicio.responder(false)">Volver</button>
            <button
              type="button"
              class="btn"
              [class.btn--destructivo]="solicitud.peligro"
              [class.btn--primario]="!solicitud.peligro"
              (click)="servicio.responder(true)"
            >
              {{ solicitud.textoConfirmar }}
            </button>
          </div>
        </div>
      </div>
    }
  `,
  styles: `
    @use 'variables' as *;

    .fondo {
      position: fixed;
      inset: 0;
      z-index: 40;
      display: grid;
      place-items: center;
      padding: $espacio-m;
      background: rgba(17, 24, 39, 0.4);
      animation: aparecer $duracion-media $curva;
    }

    .dialogo {
      width: min(420px, 100%);
      padding: $espacio-l;
      border-radius: $radio-panel;
      background: $color-superficie;
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
    }

    h2 {
      font-size: $texto-l;
    }

    p {
      margin: $espacio-s 0 $espacio-l;
      color: $color-tinta-suave;
    }

    .acciones {
      justify-content: flex-end;
    }

    @keyframes aparecer {
      from {
        opacity: 0;
      }
    }
  `,
})
export class ConfirmDialog {
  protected readonly servicio = inject(ConfirmacionService);
}
