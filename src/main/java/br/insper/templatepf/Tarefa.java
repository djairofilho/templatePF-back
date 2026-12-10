package br.insper.templatepf;

import com.fasterxml.jackson.annotation.JsonCreator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Tarefa {
    // public enum Prioridade {
    //     BAIXA, MEDIA, ALTA;

    //     @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    //     public static Prioridade ler(String valor) {
    //         return valueOf(valor);
    //     }
    // }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String titulo;

    @Column(nullable = false, length = 2000)
    private String descricao;

    // @Enumerated(EnumType.STRING)
    // @Column(nullable = false, length = 5)
    // private Prioridade prioridade;
    @Column(nullable = false, length = 2000)
    private String data;
    
    @Column(nullable = false, length = 2000)
    private String local;

    @Column(nullable = false, length = 254)
    private String emailCriador;


    protected Tarefa() {
    }

    public Tarefa(String titulo, String descricao, String data, String local, String emailCriador) {
        this.titulo = titulo;
        this.descricao = descricao;
        // this.prioridade = prioridade;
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

    // public Prioridade getPrioridade() {
    //     return prioridade;
    // }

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
