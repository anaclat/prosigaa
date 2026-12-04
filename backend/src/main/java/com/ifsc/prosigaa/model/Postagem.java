package com.ifsc.prosigaa.model;

import com.ifsc.prosigaa.enums.TipoPostagem;
import com.ifsc.prosigaa.enums.StatusProcessamentoAnexos;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Postagem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String titulo;

    @Column(columnDefinition = "TEXT")
    private String conteudo;

    private String urlImagem;

    private Boolean anonima;

    @Enumerated(EnumType.STRING)
    private TipoPostagem tipo;

    @Enumerated(EnumType.STRING)
    private StatusProcessamentoAnexos statusAnexos;

    private LocalDateTime criadoEm;

    @ManyToOne(optional = false)
    private Usuario usuario;

    @ManyToOne(optional = false)
    private Fase fase;

    @ManyToOne(optional = false)
    private Materia materia;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "postagem", cascade = CascadeType.ALL)
    private List<Comentario> comentarios = new ArrayList<>();

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "postagem", cascade = CascadeType.ALL)
    private List<CurtidaPostagem> curtidas = new ArrayList<>();

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "postagem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AnexoPostagem> anexos = new ArrayList<>();

    protected Postagem() {
    }

    public Postagem(String titulo, String conteudo, String urlImagem, TipoPostagem tipo,
                    Usuario usuario, Fase fase, Materia materia) {
        this(titulo, conteudo, urlImagem, tipo, usuario, fase, materia, false);
    }

    public Postagem(String titulo, String conteudo, String urlImagem, TipoPostagem tipo,
                    Usuario usuario, Fase fase, Materia materia, Boolean anonima) {
        this.titulo = titulo;
        this.conteudo = conteudo;
        this.urlImagem = urlImagem;
        this.anonima = Boolean.TRUE.equals(anonima);
        this.tipo = tipo;
        this.statusAnexos = StatusProcessamentoAnexos.SEM_ANEXOS;
        this.usuario = usuario;
        this.fase = fase;
        this.materia = materia;
        this.criadoEm = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getConteudo() {
        return conteudo;
    }

    public String getUrlImagem() {
        return urlImagem;
    }

    public boolean isAnonima() {
        return Boolean.TRUE.equals(anonima);
    }

    public TipoPostagem getTipo() {
        return tipo;
    }

    public StatusProcessamentoAnexos getStatusAnexos() {
        return statusAnexos == null ? StatusProcessamentoAnexos.SEM_ANEXOS : statusAnexos;
    }

    public void marcarAnexosPendentes() {
        statusAnexos = StatusProcessamentoAnexos.PENDENTE;
    }

    public void marcarAnexosEmProcessamento() {
        statusAnexos = StatusProcessamentoAnexos.PROCESSANDO;
    }

    public void marcarAnexosConcluidos() {
        statusAnexos = StatusProcessamentoAnexos.CONCLUIDO;
    }

    public void marcarFalhaNoProcessamentoDeAnexos() {
        statusAnexos = StatusProcessamentoAnexos.FALHOU;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Fase getFase() {
        return fase;
    }

    public Materia getMateria() {
        return materia;
    }

    public List<Comentario> getComentarios() {
        return comentarios;
    }

    public List<CurtidaPostagem> getCurtidas() {
        return curtidas;
    }

    public List<AnexoPostagem> getAnexos() {
        return anexos;
    }

    public void adicionarAnexo(AnexoPostagem anexo) {
        anexos.add(anexo);
    }

    public void adicionarComentario(Comentario comentario) {
        comentarios.add(comentario);
    }
}
