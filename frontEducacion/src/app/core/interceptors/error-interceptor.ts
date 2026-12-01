import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject, PLATFORM_ID } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { MatSnackBar } from '@angular/material/snack-bar';
import { catchError, throwError } from 'rxjs';

// Muestra un aviso visible cuando una peticion a la API falla.
//
// Antes, cada componente atrapaba el error con console.log(err): el fallo
// quedaba en la consola del navegador y el usuario no veia nada, de modo que la
// pantalla parecia congelada. Este interceptor centraliza ese aviso en un solo
// lugar, sin tocar los componentes.
//
// El error se vuelve a lanzar con throwError para que los manejadores que ya
// existen en los componentes sigan ejecutandose igual que antes.
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const platformId = inject(PLATFORM_ID);

  if (!isPlatformBrowser(platformId)) {
    return next(req);
  }

  // El formulario de login muestra su propio mensaje debajo del boton, asi que
  // aqui no se duplica con un aviso flotante.
  if (req.url.endsWith('/login')) {
    return next(req);
  }

  const snackBar = inject(MatSnackBar);

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      snackBar.open(mensajeDeError(error), 'Cerrar', {
        duration: 6000,
        horizontalPosition: 'center',
        verticalPosition: 'bottom',
        panelClass: ['aviso-error'],
      });

      return throwError(() => error);
    })
  );
};

// Arma un texto entendible a partir de la respuesta del servidor.
// El backend responde con ErrorResponse { status, message, path }, asi que
// cuando ese mensaje existe se prefiere, por ser el mas especifico.
function mensajeDeError(error: HttpErrorResponse): string {
  const delServidor = mensajeDelBackend(error);

  if (delServidor) {
    return delServidor;
  }

  switch (error.status) {
    case 0:
      return 'No se pudo conectar con el servidor. Verifique que el backend esté encendido.';
    case 400:
      return 'Los datos enviados no son válidos.';
    case 401:
      return 'Su sesión expiró o las credenciales no son correctas.';
    case 403:
      return 'No tiene permisos para realizar esta acción.';
    case 404:
      return 'No se encontró el recurso solicitado.';
    case 409:
      return 'La operación no se pudo completar por un conflicto con los datos existentes.';
    case 503:
      return 'El servicio no está disponible en este momento.';
    default:
      return 'Ocurrió un error inesperado. Intente nuevamente.';
  }
}

// Devuelve el mensaje de ErrorResponse, o null si no lo hay.
//
// Cuidado: cuando el servidor esta apagado, Angular pone en error.error un
// TypeError del navegador cuyo mensaje es "Failed to fetch", en ingles y sin
// sentido para el usuario. Por eso solo se acepta el mensaje si hubo una
// respuesta real del servidor (status > 0) y si el cuerpo es un objeto JSON y
// no un error de JavaScript.
function mensajeDelBackend(error: HttpErrorResponse): string | null {
  if (error.status <= 0) {
    return null;
  }

  const cuerpo = error.error;

  if (!cuerpo || typeof cuerpo !== 'object' || cuerpo instanceof Error) {
    return null;
  }

  const mensaje = (cuerpo as { message?: unknown }).message;

  return typeof mensaje === 'string' && mensaje.trim().length > 0
    ? mensaje
    : null;
}
