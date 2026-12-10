package br.insper.templatepf;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Tarefa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String titulo;

    @Column(nullable = false, length = 2000)
    private String descricao;

    @Column(length = 2000)
    private String data;

    @Column(length = 2000)
    private String local;

    @Column(nullable = false, length = 254)
    private String emailCriador;


    protected Tarefa() {
    }

    public Tarefa(String titulo, String descricao, String data, String local, String emailCriador) {
        this.titulo = titulo;
        this.descricao = descricao;
        this.data = data;
        this.local = local;
        this.emailCriador = emailCriador;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getEmailCriador() {
        return emailCriador;
    }

    public String getLocal() {
        return local;
    }

    public String getData() {
        return data;
    }

}
