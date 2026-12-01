import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-registro',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './registro.html',
  styleUrl: './registro.css',
})
export class RegistroComponent {
  private fb = inject(FormBuilder);
  private usuarioService = inject(UsuarioService);

  registroForm: FormGroup;
  isSubmitting = false;
  successMessage = '';
  errorMessage = '';

  constructor() {
    this.registroForm = this.fb.group(
      {
        nombre: ['', Validators.required],
        apellidos: ['', Validators.required],
        email: ['', [Validators.required, Validators.email]],
        municipio: ['', Validators.required],
        latitud: [
          0,
          [
            Validators.required,
            Validators.min(-90),
            Validators.max(90),
          ],
        ],
        longitud: [
          0,
          [
            Validators.required,
            Validators.min(-180),
            Validators.max(180),
          ],
        ],
        pwd1: [
          '',
          [
            Validators.required,
            Validators.pattern(
              /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d\s]).{8,}$/
            ),
          ],
        ],
        pwd2: ['', Validators.required],
      },
      { validators: this.passwordMatchValidator }
    );
  }

  passwordMatchValidator(
    control: AbstractControl
  ): ValidationErrors | null {
    const pwd1 = control.get('pwd1')?.value;
    const pwd2 = control.get('pwd2')?.value;

    return pwd1 === pwd2 ? null : { passwordMismatch: true };
  }

  onSubmit() {
    this.successMessage = '';
    this.errorMessage = '';

    if (this.registroForm.invalid) {
      this.registroForm.markAllAsTouched();
      return;
    }

    this.isSubmitting = true;
    this.usuarioService.registerMunicipio(this.registroForm.value).subscribe({
      next: () => {
        this.isSubmitting = false;
        this.successMessage =
          'Registro completado! Revisa tu correo.';
        this.registroForm.reset({ latitud: 0, longitud: 0 });
      },
      error: (err: HttpErrorResponse) => {
        this.isSubmitting = false;
        this.errorMessage =
          err.error?.detail ||
          err.error?.message ||
          'No se pudo completar el registro.';
      },
    });
  }
}
