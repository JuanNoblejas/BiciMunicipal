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
import { RouterLink } from '@angular/router';
import { RegistroRequest, UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './registro.component.html',
  styleUrl: './registro.component.scss',
})
export class RegistroComponent {
  private readonly service = inject(UsuarioService);

  // Formulario reactivo con las mismas reglas que comprueba beusu.
  readonly form = inject(FormBuilder).nonNullable.group(
    {
      nombre: ['', Validators.required],
      apellidos: ['', Validators.required],
      email: ['', [Validators.required, Validators.email]],
      municipio: ['', Validators.required],
      // Empiezan vacías (no en 0) para que el empleado tenga que escribir las
      // coordenadas reales del centro de su municipio.
      latitud: [null as number | null, [Validators.required, Validators.min(-90), Validators.max(90)]],
      longitud: [null as number | null, [Validators.required, Validators.min(-180), Validators.max(180)]],
      pwd1: ['', [
        Validators.required,
        // Mínimo 8 caracteres, con mayúscula, minúscula, número y símbolo.
        Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d\s]).{8,}$/),
      ]],
      pwd2: ['', Validators.required],
    },
    { validators: this.passwordsIguales },
  );

  successMessage = '';
  errorMessage = '';
  isSubmitting = false;

  // Comprueba que la contraseña y su confirmación coinciden.
  passwordsIguales(control: AbstractControl): ValidationErrors | null {
    const pwd1 = control.get('pwd1')?.value;
    const pwd2 = control.get('pwd2')?.value;
    return pwd1 === pwd2 ? null : { passwordMismatch: true };
  }

  submit(): void {
    this.successMessage = '';
    this.errorMessage = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.isSubmitting = true;
    // El formulario ya es válido, así que latitud y longitud no son null.
    this.service.registerMunicipio(this.form.getRawValue() as RegistroRequest).subscribe({
      next: () => {
        this.isSubmitting = false;
        this.successMessage =
          'Cuenta creada. Revisa tu correo y pulsa el enlace para confirmarla.';
        this.form.reset();
      },
      error: (error: HttpErrorResponse) => {
        this.isSubmitting = false;
        // beusu devuelve siempre el motivo en el campo "detail".
        this.errorMessage = error.error?.detail || 'No se pudo completar el registro.';
      },
    });
  }
}
