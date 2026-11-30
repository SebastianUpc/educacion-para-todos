import { Component, OnDestroy, OnInit, computed, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { Tipservice } from '../../services/tipservice';

// Recuadro del home que muestra un tip academico a la vez y lo cambia solo
// cada cierto tiempo. Los tips vienen del backend (Groq con cache y respaldo).
@Component({
  selector: 'app-tipcomponent',
  imports: [MatIconModule, MatButtonModule],
  templateUrl: './tipcomponent.html',
  styleUrl: './tipcomponent.css',
})
export class Tipcomponent implements OnInit, OnDestroy {
  private static readonly SEGUNDOS_POR_TIP = 10;

  // Por si el backend no responde (por ejemplo, sin conexion)
  private static readonly TIP_LOCAL = 'Organiza tu tiempo: estudia un poco cada día en lugar de todo la noche anterior.';

  tips = signal<string[]>([]);
  indice = signal(0);
  generadoConIa = signal(false);
  cargando = signal(true);

  tipActual = computed(() => this.tips()[this.indice()] ?? '');

  private temporizador: ReturnType<typeof setInterval> | null = null;

  constructor(private tS: Tipservice) {}

  ngOnInit(): void {
    this.tS.getTips().subscribe({
      next: (data) => {
        const tips = data.tips?.length ? this.mezclar(data.tips) : [Tipcomponent.TIP_LOCAL];
        this.tips.set(tips);
        this.generadoConIa.set(data.fuente === 'GROQ');
        this.cargando.set(false);
        this.iniciarRotacion();
      },
      error: () => {
        this.tips.set([Tipcomponent.TIP_LOCAL]);
        this.cargando.set(false);
      },
    });
  }

  ngOnDestroy(): void {
    this.detenerRotacion();
  }

  siguiente(): void {
    this.indice.update((i) => (i + 1) % Math.max(1, this.tips().length));
    this.iniciarRotacion();
  }

  anterior(): void {
    const total = Math.max(1, this.tips().length);
    this.indice.update((i) => (i - 1 + total) % total);
    this.iniciarRotacion();
  }

  // Reinicia el contador para que el tip elegido a mano se vea el tiempo completo
  private iniciarRotacion(): void {
    this.detenerRotacion();
    if (this.tips().length > 1) {
      this.temporizador = setInterval(
        () => this.indice.update((i) => (i + 1) % this.tips().length),
        Tipcomponent.SEGUNDOS_POR_TIP * 1000
      );
    }
  }

  private detenerRotacion(): void {
    if (this.temporizador) {
      clearInterval(this.temporizador);
      this.temporizador = null;
    }
  }

  // Orden distinto en cada visita para que no siempre salga el mismo tip primero
  private mezclar(lista: string[]): string[] {
    const copia = [...lista];
    for (let i = copia.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [copia[i], copia[j]] = [copia[j], copia[i]];
    }
    return copia;
  }
}
