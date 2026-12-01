import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-crear-nueva-contrasena',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './crear-nueva-contrasena.component.html',
  styleUrl: './crear-nueva-contrasena.component.scss',
})
export class CrearNuevaContrasenaComponent {
  private readonly service = inject(UsuarioService);
  private readonly route = inject(ActivatedRoute);

  // beusu nos redirige aquí con ?token=... si el enlace es válido,
  // o con ?error=token si ha caducado o no existe.
  private readonly token = this.route.snapshot.queryParamMap.get('token') || '';
  enlaceNoValido = !this.token || this.route.snapshot.queryParamMap.has('error');

  readonly form = inject(FormBuilder).nonNullable.group(
    {
      password: ['', [
        Validators.required,
        Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d\s]).{8,}$/),
      ]],
      passwordConfirmation: ['', Validators.required],
    },
    { validators: this.passwordsIguales },
  );

  message = '';
  errorMessage = '';
  isSubmitting = false;

  passwordsIguales(control: AbstractControl): ValidationErrors | null {
    const password = control.get('password')?.value;
    const confirmation = control.get('passwordConfirmation')?.value;
    return password === confirmation ? null : { passwordMismatch: true };
  }

  submit(): void {
    this.message = '';
    this.errorMessage = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.isSubmitting = true;
    this.service.crearNuevaContrasena(this.token, value.password, value.passwordConfirmation).subscribe({
      next: () => {
        this.isSubmitting = false;
        this.message = 'Contraseña cambiada. Ya puedes iniciar sesión con la nueva.';
        this.form.reset();
      },
      error: (error: HttpErrorResponse) => {
        this.isSubmitting = false;
        if (error.status === 404) {
          // El token caducó mientras el usuario escribía.
          this.enlaceNoValido = true;
        } else {
          this.errorMessage = error.error?.detail || 'No se pudo cambiar la contraseña.';
        }
      },
    });
  }
}
