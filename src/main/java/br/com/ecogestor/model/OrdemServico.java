package br.com.ecogestor.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class OrdemServico extends Entidade {
    private String titulo = "";
    private String clienteId = "";
    private String orcamentoId = "";
    private String endereco = "";
    private String responsavelId = "";
    private String status = "Início";
    private String tipo = "Instalação";
    private int progresso = 0;
    private LocalDate inicio = LocalDate.now();
    private LocalDate previsao;
    private String descricao = "";
    private List<AtualizacaoObra> atualizacoes = new ArrayList<>();

    public OrdemServico() {}

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo == null ? "" : titulo;
    }

    public String getClienteId() {
        return clienteId;
    }

    public void setClienteId(String clienteId) {
        this.clienteId = clienteId == null ? "" : clienteId;
    }

    public String getOrcamentoId() {
        return orcamentoId;
    }

    public void setOrcamentoId(String orcamentoId) {
        this.orcamentoId = orcamentoId == null ? "" : orcamentoId;
    }

    public String getEndereco() {
        return endereco;
    }

    public void setEndereco(String endereco) {
        this.endereco = endereco == null ? "" : endereco;
    }

    public String getResponsavelId() {
        return responsavelId;
    }

    public void setResponsavelId(String responsavelId) {
        this.responsavelId = responsavelId == null ? "" : responsavelId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status == null ? "" : status;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo == null ? "" : tipo;
    }

    public int getProgresso() {
        return progresso;
    }

    public void setProgresso(int progresso) {
        this.progresso = progresso;
    }

    public LocalDate getInicio() {
        return inicio;
    }

    public void setInicio(LocalDate inicio) {
        this.inicio = inicio;
    }

    public LocalDate getPrevisao() {
        return previsao;
    }

    public void setPrevisao(LocalDate previsao) {
        this.previsao = previsao;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao == null ? "" : descricao;
    }

    public List<AtualizacaoObra> getAtualizacoes() {
        return atualizacoes;
    }

    public void setAtualizacoes(List<AtualizacaoObra> atualizacoes) {
        this.atualizacoes =
                atualizacoes == null ? new ArrayList<>() : new ArrayList<>(atualizacoes);
    }
}
