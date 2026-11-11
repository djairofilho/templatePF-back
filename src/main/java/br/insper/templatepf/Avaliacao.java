package br.insper.templatepf;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class Avaliacao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254)
    private String emailAvaliador;

    @Column(nullable = false, length = 254)
    private String emailAvaliado;

    @Column(nullable = false, length = 2000)
    private String comentarios;

    @Column(nullable = false)
    private Integer nota;

    @Column(nullable = false)
    private Instant dataAvaliacao;

    protected Avaliacao() {
    }

    public Avaliacao(String emailAvaliador, NovaAvaliacao dados) {
        this.emailAvaliador = emailAvaliador;
        this.emailAvaliado = dados.emailAvaliado();
        this.comentarios = dados.comentarios();
        this.nota = dados.nota();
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

    public String getComentarios() {
        return comentarios;
    }

    public Integer getNota() {
        return nota;
    }

    public Instant getDataAvaliacao() {
        return dataAvaliacao;
    }
}
