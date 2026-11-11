package br.insper.templatepf;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NovaAvaliacao(
        @NotBlank @Email @Size(max = 254) String emailAvaliado,
        @NotBlank @Size(max = 2000) String comentarios,
        @NotNull @Min(0) @Max(10) Integer nota) {
}
