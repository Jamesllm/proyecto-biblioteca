import { Pipe, PipeTransform } from '@angular/core';
import { etiquetaEnum } from '../../core/utils/texto';

/** Muestra un valor de la API en lenguaje normal, por ejemplo EN_MANTENIMIENTO → En mantenimiento */
@Pipe({ name: 'etiqueta' })
export class EtiquetaPipe implements PipeTransform {
  transform(valor: string | null | undefined): string {
    return etiquetaEnum(valor);
  }
}
