import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { filter, map, take } from 'rxjs';
import { UsuarioService } from './services/usuario.service';

// Igual que en feayto: solo se entra en el menú con una sesión válida.
export const authGuard: CanActivateFn = () => {
  const usuarioService = inject(UsuarioService);
  const router = inject(Router);

  if (usuarioService.getUsuarioActual()) {
    return true;
  }

  if (usuarioService.isCheckingSession) {
    return usuarioService.usuario$.pipe(
      filter(() => !usuarioService.isCheckingSession),
      take(1),
      map((user) => user ? true : router.createUrlTree(['/login'])),
    );
  }

  return router.createUrlTree(['/login']);
};
