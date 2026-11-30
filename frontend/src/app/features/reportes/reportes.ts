import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit } from '@angular/core';
import { forkJoin } from 'rxjs';
import { ReporteConteo, ReporteDashboard, ReporteFinanciero } from '../../core/models/models';
import { ReporteService } from '../../core/services/reporte.service';
import { EstadoCarga } from '../../core/utils/estado-carga';
import { etiquetaEnum } from '../../core/utils/texto';
import { DataState } from '../../shared/components/data-state';
import { PageHeader } from '../../shared/components/page-header';
import { SolesPipe } from '../../shared/pipes/soles.pipe';

interface DatosReportes {
  dashboard: ReporteDashboard;
  categorias: ReporteConteo;
  prestamos: ReporteConteo;
  financiero: ReporteFinanciero;
}

type EstadoLomo = 'disponible' | 'prestado' | 'mantenimiento';

interface Lomo {
  estado: EstadoLomo;
  alto: number;
  ancho: number;
  tono: number;
}

interface FilaBarra {
  etiqueta: string;
  valor: number;
  porcentaje: number;
  destacada: boolean;
}

/** Hasta este total se dibuja un lomo por ejemplar; con más se usa una barra proporcional. */
const MAXIMO_LOMOS = 120;
/** Ancho útil aproximado del estante en el panel principal, en píxeles. */
const ANCHO_ESTANTE = 560;

/**
 * Reparte los ejemplares en el estante de forma pareja: cada grupo ocupa posiciones
 * proporcionales a su tamaño, así los huecos de los prestados quedan distribuidos.
 */
function ordenarEnEstante(grupos: [EstadoLomo, number][]): EstadoLomo[] {
  return grupos
    .flatMap(([estado, cantidad]) =>
      Array.from({ length: cantidad }, (_, i) => ({ estado, posicion: (i + 0.5) / cantidad })),
    )
    .sort((a, b) => a.posicion - b.posicion)
    .map((lomo) => lomo.estado);
}

function filasConBarra(datos: Record<string, number>, destacar?: string): FilaBarra[] {
  const filas = Object.entries(datos);
  const maximo = Math.max(1, ...filas.map(([, valor]) => valor));
  return filas.map(([clave, valor]) => ({
    // Los estados llegan como ACTIVO o VENCIDO; los nombres de categoría se muestran tal cual.
    etiqueta: clave === clave.toUpperCase() ? etiquetaEnum(clave) : clave,
    valor,
    porcentaje: (valor / maximo) * 100,
    destacada: clave === destacar,
  }));
}

@Component({
  selector: 'app-reportes',
  imports: [DatePipe, PageHeader, DataState, SolesPipe],
  templateUrl: './reportes.html',
  styleUrl: './reportes.scss',
})
export class Reportes implements OnInit {
  private readonly api = inject(ReporteService);

  protected readonly reportes = new EstadoCarga<DatosReportes | null>(null, () =>
    forkJoin({
      dashboard: this.api.dashboard(),
      categorias: this.api.librosPorCategoria(),
      prestamos: this.api.prestamos(),
      financiero: this.api.financieroMultas(),
    }),
  );

  /** Estado de la colección física: cada ejemplar es un lomo; los prestados dejan un hueco. */
  protected readonly estante = computed(() => {
    const catalogo = this.reportes.datos()?.dashboard.catalogo;
    if (!catalogo) {
      return null;
    }
    const total = catalogo.totalEjemplaresFisicos;
    const grupos: [EstadoLomo, number][] = [
      ['disponible', catalogo.ejemplaresDisponibles],
      ['prestado', catalogo.ejemplaresPrestados],
      ['mantenimiento', catalogo.ejemplaresEnMantenimiento],
    ];
    const base: Lomo[] =
      total <= MAXIMO_LOMOS
        ? ordenarEnEstante(grupos).map((estado, i) => ({
            estado,
            alto: 64 + ((i * 37) % 30),
            ancho: 16 + ((i * 13) % 10),
            tono: i % 4,
          }))
        : [];
    // Con pocos ejemplares los lomos se ensanchan (hasta 2.5 veces) para llenar el estante.
    const anchoTotal = base.reduce((suma, lomo) => suma + lomo.ancho + 4, 0);
    const escala = anchoTotal ? Math.min(2.5, Math.max(1, ANCHO_ESTANTE / anchoTotal)) : 1;
    const lomos = base.map((lomo) => ({ ...lomo, ancho: Math.round(lomo.ancho * escala) }));
    return {
      total,
      lomos,
      grupos: grupos.map(([estado, cantidad]) => ({
        estado,
        cantidad,
        porcentaje: total ? (cantidad / total) * 100 : 0,
      })),
    };
  });

  protected readonly prestamosPorEstado = computed(() =>
    filasConBarra(this.reportes.datos()?.prestamos.datos ?? {}, 'VENCIDO'),
  );

  protected readonly librosPorCategoria = computed(() =>
    filasConBarra(this.reportes.datos()?.categorias.datos ?? {}),
  );

  protected readonly etiquetasEstante: Record<EstadoLomo, string> = {
    disponible: 'En el estante',
    prestado: 'En préstamo',
    mantenimiento: 'En mantenimiento',
  };

  ngOnInit(): void {
    this.reportes.cargar();
  }
}
