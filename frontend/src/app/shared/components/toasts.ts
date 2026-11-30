import { Component, inject } from '@angular/core';
import { NotificacionService } from '../../core/services/notificacion.service';

/** Notificaciones discretas: superficie marino, punto de estado y botón para cerrar. */
@Component({
  selector: 'app-toasts',
  template: `
    @for (item of servicio.notificaciones(); track item.id) {
      <div class="toast" [class.toast--error]="item.tipo === 'error'" role="status">
        <span class="toast__punto" aria-hidden="true"></span>
        <span class="toast__texto">{{ item.mensaje }}</span>
        <button type="button" aria-label="Cerrar" (click)="servicio.cerrar(item.id)">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
            <path d="M18 6 6 18M6 6l12 12" />
          </svg>
        </button>
      </div>
    }
  `,
  styles: `
    @use 'variables' as *;

    :host {
      position: fixed;
      right: $espacio-m;
      bottom: $espacio-m;
      z-index: 30;
      display: flex;
      flex-direction: column;
      gap: $espacio-s;
      width: min(380px, calc(100vw - 32px));
    }

    .toast {
      display: flex;
      align-items: flex-start;
      gap: $espacio-sm;
      padding: $espacio-sm $espacio-sm $espacio-sm $espacio-m;
      border-radius: $radio-tarjeta;
      background: $color-marino;
      color: #fff;
      font-size: $texto-m;
      line-height: 20px;
      box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
      animation: entrar $duracion-media $curva;
    }

    .toast__punto {
      width: 8px;
      height: 8px;
      flex: none;
      margin-top: 6px;
      border-radius: 50%;
      background: $color-exito-punto;
    }

    .toast--error .toast__punto {
      background: #f87171;
    }

    .toast__texto {
      flex: 1;
    }

    button {
      display: grid;
      place-items: center;
      width: 20px;
      height: 20px;
      padding: 0;
      border: 0;
      border-radius: $radio-chico;
      background: none;
      color: $texto-lateral;
      cursor: pointer;

      &:hover {
        color: #fff;
      }
    }

    @keyframes entrar {
      from {
        opacity: 0;
        transform: translateY(8px);
      }
    }
  `,
})
export class Toasts {
  protected readonly servicio = inject(NotificacionService);
}
