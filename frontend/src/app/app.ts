import { Component, effect, inject } from '@angular/core';
import { Router, RouterOutlet } from '@angular/router';
import { AuthService } from './core/services/auth.service';
import { NotificacionService } from './core/services/notificacion.service';
import { ConfirmDialog } from './shared/components/confirm-dialog';
import { Navbar } from './shared/components/navbar';
import { Toasts } from './shared/components/toasts';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Navbar, Toasts, ConfirmDialog],
  host: { '[class.con-lateral]': 'auth.autenticado()' },
  template: `
    <app-navbar />
    <main class="contenedor">
      <router-outlet />
    </main>
    <app-toasts />
    <app-confirm-dialog />
  `,
  styles: `
    @use 'variables' as *;
    @use 'mixins' as *;

    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      grid-template-rows: auto 1fr;
      min-height: 100vh;
    }

    // La columna lateral solo existe cuando hay una sesión iniciada.
    :host(.con-lateral) {
      grid-template-columns: $ancho-lateral minmax(0, 1fr);
      grid-template-rows: none;

      @include movil {
        grid-template-columns: minmax(0, 1fr);
        grid-template-rows: auto 1fr;
      }
    }
  `,
})
export class App {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notificaciones = inject(NotificacionService);

  constructor() {
    // Cierra la sesión en el momento exacto en que vence el token JWT (15 minutos).
    effect((alLimpiar) => {
      if (!this.auth.sesion()) {
        return;
      }
      const temporizador = setTimeout(() => {
        this.auth.cerrarSesion();
        this.notificaciones.error('Tu sesión expiró. Inicia sesión nuevamente.');
        void this.router.navigate(['/login'], { queryParams: { returnUrl: this.router.url } });
      }, this.auth.msHastaExpirar());
      alLimpiar(() => clearTimeout(temporizador));
    });
  }
}
