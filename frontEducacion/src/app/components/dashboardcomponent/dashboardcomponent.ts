import { ChangeDetectorRef, Component, OnInit, ViewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DecimalPipe } from '@angular/common';
import { ChartData, ChartOptions } from 'chart.js';
import { BaseChartDirective } from 'ng2-charts';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTableDataSource, MatTableModule } from '@angular/material/table';
import { MatPaginator, MatPaginatorModule } from '@angular/material/paginator';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Menucomponent } from '../menucomponent/menucomponent';
import { DashboardDTO } from '../../models/DashboardDTO';
import { EstudianteRendimientoDTO } from '../../models/EstudianteRendimientoDTO';
import { RendimientoTemaDTO } from '../../models/RendimientoTemaDTO';
import { GraficoItemDTO } from '../../models/GraficoItemDTO';
import { Dashboardservice } from '../../services/dashboardservice';

// HU-106: dashboard de seguimiento academico del docente.
@Component({
  selector: 'app-dashboardcomponent',
  imports: [
    Menucomponent,
    RouterLink,
    DecimalPipe,
    BaseChartDirective,
    MatCardModule,
    MatIconModule,
    MatButtonModule,
    MatProgressSpinnerModule,
    MatTableModule,
    MatPaginatorModule,
    MatTooltipModule,
  ],
  templateUrl: './dashboardcomponent.html',
  styleUrl: './dashboardcomponent.css',
})
export class Dashboardcomponent implements OnInit {
  dashboard: DashboardDTO | null = null;
  cargando: boolean = false;
  error: string = '';

  columnas: string[] = ['nombre', 'aula', 'promedio', 'aciertos', 'progreso', 'tema', 'motivos', 'accion'];
  estudiantes = new MatTableDataSource<EstudianteRendimientoDTO>();

  @ViewChild(MatPaginator) set paginator(paginator: MatPaginator) {
    if (paginator) {
      this.estudiantes.paginator = paginator;
      // La tabla ya se dibujo con todas las filas antes de que llegara el
      // paginador, asi que hace falta otra deteccion de cambios para que las
      // recorte. Sin esto se ven todas aunque el paginador diga "1 - 5 de 12".
      queueMicrotask(() => this.cdr.detectChanges());
    }
  }

  // Una sola serie: un solo color (el azul institucional) y sin leyenda;
  // el titulo de la tarjeta ya dice que se grafica.
  chartData: ChartData<'bar'> = { labels: [], datasets: [] };
  temasGrafico: RendimientoTemaDTO[] = [];

  chartOptions: ChartOptions<'bar'> = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: {
      legend: { display: false },
      tooltip: {
        callbacks: {
          label: (ctx) => {
            const tema = this.temasGrafico[ctx.dataIndex];
            if (!tema) {
              return `${ctx.parsed.y}%`;
            }
            return [
              `Aciertos: ${tema.porcentajeAciertos}% (${tema.respuestasCorrectas} de ${tema.totalRespuestas})`,
              `Promedio: ${tema.promedio} / 20`,
            ];
          },
        },
      },
    },
    scales: {
      x: {
        grid: { display: false },
        ticks: { color: '#3d4a57' },
      },
      y: {
        min: 0,
        max: 100,
        ticks: { stepSize: 25, color: '#5a6b7d', callback: (v) => `${v}%` },
        grid: { color: '#e6ebf1' },
        border: { display: false },
        title: { display: true, text: '% de respuestas correctas', color: '#5a6b7d' },
      },
    },
  };

  constructor(
    private dS: Dashboardservice,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {
    this.cargar();
  }

  get promedioAprobado(): boolean {
    const d = this.dashboard;
    return !!d && d.promedioAcademico !== null && d.promedioAcademico >= d.notaMinimaAprobatoria;
  }

  aprobado(nota: number | null): boolean {
    return nota !== null && this.dashboard !== null && nota >= this.dashboard.notaMinimaAprobatoria;
  }

  cargar(): void {
    this.cargando = true;
    this.error = '';
    this.cdr.detectChanges();

    this.dS.getDashboard().subscribe({
      next: (data) => {
        this.dashboard = data;
        this.estudiantes.data = data.estudiantesConDificultades;
        this.armarGrafico(data.rendimientoPorTema);
        this.armarGraficosGenerales(data);
        this.cargando = false;
        this.cdr.detectChanges();
      },
      error: (err) => {
        console.log(err);
        // CA09: se informa el error y se conserva lo que ya se mostraba
        this.error =
          err?.error?.message ||
          'No se pudo obtener la información académica. Revise su conexión e intente nuevamente.';
        this.cargando = false;
        this.cdr.detectChanges();
      },
    });
  }

  // ---- Graficos generales del dashboard
  private readonly azul = '#2f6fb5';
  private readonly azulOscuro = '#1a4f8a';
  private readonly paletaEstados: Record<string, string> = {
    FINALIZADA: '#2e7d32',
    'EN CURSO': '#f2a900',
  };
  private readonly paletaExtra = ['#2f6fb5', '#8e5cc4', '#c0504d', '#4bacc6', '#7f8c8d'];

  estadoData: ChartData<'doughnut'> = { labels: [], datasets: [] };
  mesData: ChartData<'line'> = { labels: [], datasets: [] };
  aulaData: ChartData<'bar'> = { labels: [], datasets: [] };
  progresoData: ChartData<'bar'> = { labels: [], datasets: [] };
  estudianteData: ChartData<'bar'> = { labels: [], datasets: [] };

  estadoOptions: ChartOptions<'doughnut'> = {
    responsive: true,
    maintainAspectRatio: false,
    cutout: '62%',
    plugins: {
      legend: { position: 'bottom', labels: { color: '#3d4a57', usePointStyle: true, padding: 16 } },
      tooltip: {
        callbacks: {
          label: (ctx) => {
            const datos = ctx.dataset.data as number[];
            const total = datos.reduce((a, b) => a + b, 0);
            const pct = total ? Math.round((ctx.parsed * 100) / total) : 0;
            return `${ctx.label}: ${ctx.parsed} (${pct}%)`;
          },
        },
      },
    },
  };

  mesOptions: ChartOptions<'line'> = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: { legend: { display: false } },
    scales: {
      x: { grid: { display: false }, ticks: { color: '#3d4a57' } },
      y: {
        beginAtZero: true,
        ticks: { precision: 0, color: '#5a6b7d' },
        grid: { color: '#e6ebf1' },
        border: { display: false },
      },
    },
  };

  private opcionesBarra(horizontal: boolean, porcentaje: boolean): ChartOptions<'bar'> {
    const ejeValor = {
      beginAtZero: true,
      ...(porcentaje ? { max: 100 } : {}),
      ticks: {
        precision: 0,
        color: '#5a6b7d',
        callback: (v: string | number) => (porcentaje ? `${v}%` : `${v}`),
      },
      grid: { color: '#e6ebf1' },
      border: { display: false },
    };
    const ejeCategoria = { grid: { display: false }, ticks: { color: '#3d4a57' } };
    return {
      responsive: true,
      maintainAspectRatio: false,
      indexAxis: horizontal ? 'y' : 'x',
      plugins: {
        legend: { display: false },
        tooltip: {
          callbacks: {
            label: (ctx) => {
              const v = horizontal ? ctx.parsed.x : ctx.parsed.y;
              return porcentaje ? `${v}% de avance` : `${v}`;
            },
          },
        },
      },
      scales: horizontal ? { x: ejeValor, y: ejeCategoria } : { x: ejeCategoria, y: ejeValor },
    };
  }

  aulaOptions = this.opcionesBarra(false, false);
  progresoOptions = this.opcionesBarra(false, true);
  estudianteOptions = this.opcionesBarra(true, false);

  private barra(items: GraficoItemDTO[], label: string, color = this.azul): ChartData<'bar'> {
    return {
      labels: items.map((i) => i.etiqueta),
      datasets: [
        {
          label,
          data: items.map((i) => i.valor ?? 0),
          backgroundColor: color,
          hoverBackgroundColor: this.azulOscuro,
          borderRadius: 4,
          maxBarThickness: 40,
        },
      ],
    };
  }

  private armarGraficosGenerales(d: DashboardDTO): void {
    const estados = d.evaluacionesPorEstado ?? [];
    let extra = 0;
    this.estadoData = {
      labels: estados.map((e) => e.etiqueta),
      datasets: [
        {
          data: estados.map((e) => e.valor ?? 0),
          backgroundColor: estados.map(
            (e) => this.paletaEstados[e.etiqueta] ?? this.paletaExtra[extra++ % this.paletaExtra.length]
          ),
          borderColor: '#ffffff',
          borderWidth: 2,
        },
      ],
    };

    const meses = d.evaluacionesPorMes ?? [];
    this.mesData = {
      labels: meses.map((m) => m.etiqueta),
      datasets: [
        {
          label: 'Evaluaciones',
          data: meses.map((m) => m.valor ?? 0),
          borderColor: this.azul,
          backgroundColor: 'rgba(47, 111, 181, 0.15)',
          pointBackgroundColor: this.azulOscuro,
          pointRadius: 4,
          fill: true,
          tension: 0.35,
        },
      ],
    };

    this.aulaData = this.barra(d.estudiantesPorAula ?? [], 'Estudiantes');
    this.progresoData = this.barra(d.progresoPorTema ?? [], 'Avance promedio', '#2e7d32');
    this.estudianteData = this.barra(d.evaluacionesPorEstudiante ?? [], 'Evaluaciones', '#8e5cc4');
  }

  private armarGrafico(temas: RendimientoTemaDTO[]): void {
    this.temasGrafico = temas;
    this.chartData = {
      labels: temas.map((t) => t.tema),
      datasets: [
        {
          label: '% de aciertos',
          data: temas.map((t) => t.porcentajeAciertos ?? 0),
          backgroundColor: '#2f6fb5',
          hoverBackgroundColor: '#1a4f8a',
          borderRadius: { topLeft: 4, topRight: 4 },
          borderSkipped: 'bottom',
          maxBarThickness: 48,
          categoryPercentage: 0.7,
        },
      ],
    };
  }
}
