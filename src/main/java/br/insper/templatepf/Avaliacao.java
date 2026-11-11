package br.insper.templatepf;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

@Entity
public class Avaliacao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Long id;

    @Column(nullable = false, length = 254)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String emailAvaliador;

    @NotBlank
    @Email
    @Size(max = 254)
    @Column(nullable = false, length = 254)
    private String emailAvaliado;

    @NotBlank
    @Size(max = 2000)
    @Column(nullable = false, length = 2000)
    private String comentarios;

    @NotNull
    @Min(0)
    @Max(10)
    @Column(nullable = false)
    private Integer nota;

    @Column(nullable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant dataAvaliacao;

    protected Avaliacao() {
    }

    public Avaliacao(String emailAvaliador, String emailAvaliado, String comentarios, Integer nota) {
        this.emailAvaliador = emailAvaliador;
        this.emailAvaliado = emailAvaliado;
        this.comentarios = comentarios;
        this.nota = nota;
        this.dataAvaliacao = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getEmailAvaliador() {
        return emailAvaliador;
    }

    public String getEmailAvaliado() {
        return emailAvaliado;
    }

    public void setEmailAvaliado(String emailAvaliado) {
        this.emailAvaliado = emailAvaliado;
    }

    public String getComentarios() {
        return comentarios;
    }

    public void setComentarios(String comentarios) {
        this.comentarios = comentarios;
    }

    public Integer getNota() {
        return nota;
    }

    public void setNota(Integer nota) {
        this.nota = nota;
    }

    public Instant getDataAvaliacao() {
        return dataAvaliacao;
    }
}
