package daw2a.gestioneventos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganizadorRequestDTO {

    @NotBlank(message = "El nombre del organizador es obligatorio")
    @Size(max = 150, message = "El nombre del organizador no puede superar los 150 caracteres")
    private String nombre;
}
