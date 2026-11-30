import { Component, computed, input } from '@angular/core';
import { etiquetaEnum } from '../../core/utils/texto';

const EXITO = ['ACTIVO', 'DISPONIBLE', 'PAGADA', 'DEVUELTO', 'ATENDIDA'];
const PELIGRO = ['SANCIONADO', 'VENCIDO', 'DADO_DE_BAJA', 'INACTIVO'];
const AVISO = ['PENDIENTE', 'PRESTADO', 'EN_MANTENIMIENTO'];

/** Estado de un registro: un punto con el color de su significado y el nombre en lenguaje normal. */
@Component({
  selector: 'app-estado-badge',
  template: `<span class="estado" [class]="clase()"><span class="estado__punto" aria-hidden="true"></span>{{ texto() }}</span>`,
})
export class EstadoBadge {
  readonly estado = input.required<string>();

  protected readonly texto = computed(() => etiquetaEnum(this.estado()));
  protected readonly clase = computed(() => {
    const estado = this.estado().toUpperCase();
    if (EXITO.includes(estado)) return 'estado--exito';
    if (PELIGRO.includes(estado)) return 'estado--peligro';
    if (AVISO.includes(estado)) return 'estado--aviso';
    return '';
  });
}
