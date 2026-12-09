import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Ajoute le jeton JWT a chaque appel /api et renvoie vers la connexion si la session a expire. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const jeton = auth.jeton();
  const requete = jeton && req.url.startsWith('/api')
    ? req.clone({ setHeaders: { Authorization: `Bearer ${jeton}` } })
    : req;

  return next(requete).pipe(
    catchError((erreur: HttpErrorResponse) => {
      if (erreur.status === 401 && !req.url.includes('/api/auth/')) {
        auth.deconnecter();
      }
      return throwError(() => erreur);
    }),
  );
};
