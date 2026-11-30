import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Prestamo } from '../../core/models/models';
import { PrestamoService } from '../../core/services/prestamo.service';
import { EstadoCarga } from '../../core/utils/estado-carga';
import { normalizar } from '../../core/utils/texto';
import { DataState } from '../../shared/components/data-state';
import { EstadoBadge } from '../../shared/components/estado-badge';
import { PageHeader } from '../../shared/components/page-header';
import { SearchBox } from '../../shared/components/search-box';

@Component({
  selector: 'app-prestamo-list',
  imports: [DatePipe, RouterLink, PageHeader, DataState, EstadoBadge, SearchBox],
  templateUrl: './prestamo-list.html',
})
export class PrestamoList implements OnInit {
  private readonly api = inject(PrestamoService);

  protected readonly prestamos = new EstadoCarga<Prestamo[]>([], () => this.api.listar());
  /** Por defecto se muestran los préstamos que faltan devolver (activos y vencidos). */
  protected readonly estado = signal('POR_DEVOLVER');
  protected readonly termino = signal('');

  protected readonly filtrados = computed(() => {
    const estado = this.estado();
    const termino = normalizar(this.termino());
    return this.prestamos.datos().filter((p) => {
      const coincideEstado =
        !estado || (estado === 'POR_DEVOLVER' ? p.estado !== 'DEVUELTO' : p.estado === estado);
      const texto = normalizar(`${p.id} ${p.usuario?.nombre} ${p.usuario?.dni} ${p.ejemplar?.libro?.titulo}`);
      return coincideEstado && texto.includes(termino);
    });
  });

  ngOnInit(): void {
    this.prestamos.cargar();
  }
}
