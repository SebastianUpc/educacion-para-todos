import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { TipsAcademicosDTO } from '../models/TipsAcademicosDTO';

// Segunda API externa (Groq). El frontend nunca llama a Groq ni conoce su key:
// le pide los tips a nuestro backend, que es quien habla con Groq.
@Injectable({
  providedIn: 'root',
})
export class Tipservice {
  private apiURL = `${environment.base}/api/tips`;

  constructor(private http: HttpClient) {}

  getTips(): Observable<TipsAcademicosDTO> {
    return this.http.get<TipsAcademicosDTO>(this.apiURL);
  }
}
