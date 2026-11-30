import { Component, Input, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Subscription } from 'rxjs';
import { ResumenTemaDTO } from '../../../models/ResumenTemaDTO';
import { Temaservice } from '../../../services/temaservice';

// Tercera API externa: muestra "¿Qué es...?" con el resumen de Wikipedia del tema.
// Se usa en Ejercicios con IA: al elegir un tema aparece su explicacion corta.
@Component({
  selector: 'app-resumentemacomponent',
  imports: [MatIconModule, MatProgressSpinnerModule],
  templateUrl: './resumentemacomponent.html',
  styleUrl: './resumentemacomponent.css',
})
export class Resumentemacomponent {
  resumen = signal<ResumenTemaDTO | null>(null);
  cargando = signal(false);
  error = signal(false);

  private idActual: number | null = null;
  private peticion: Subscription | null = null;

  constructor(private tS: Temaservice) {}

  // Cada vez que cambia el tema elegido se pide su resumen
  @Input() set idTema(valor: number | string | null | undefined) {
    const id = valor ? Number(valor) : null;
    if (id === this.idActual) {
      return;
    }
    this.idActual = id;
    this.peticion?.unsubscribe();
    this.resumen.set(null);
    this.error.set(false);

    if (!id) {
      this.cargando.set(false);
      return;
    }

    this.cargando.set(true);
    this.peticion = this.tS.getResumen(id).subscribe({
      next: (data) => {
        this.resumen.set(data);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(true);
        this.cargando.set(false);
      },
    });
  }
}
