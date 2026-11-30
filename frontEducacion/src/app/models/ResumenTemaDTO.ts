// Resumen de un tema tomado de Wikipedia (tercera API externa)
export class ResumenTemaDTO {
  idTema: number = 0
  tema: string = ''
  encontrado: boolean = false
  titulo: string | null = null
  resumen: string | null = null
  imagen: string | null = null
  url: string | null = null
}
