package br.com.ecogestor.model;

import java.time.LocalDateTime;

public class MovimentacaoEstoque extends Entidade {
    private String produtoId = "";
    private int quantidade = 1;
    private boolean entrada = true;
    private String motivo = "";
    private String autorId = "";
    private LocalDateTime data = LocalDateTime.now();

    public MovimentacaoEstoque() {}

    public String getProdutoId() {
        return produtoId;
    }

    public void setProdutoId(String produtoId) {
        this.produtoId = produtoId == null ? "" : produtoId;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(int quantidade) {
        this.quantidade = quantidade;
    }

    public boolean isEntrada() {
        return entrada;
    }

    public void setEntrada(boolean entrada) {
        this.entrada = entrada;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo == null ? "" : motivo;
    }

    public String getAutorId() {
        return autorId;
    }

    public void setAutorId(String autorId) {
        this.autorId = autorId == null ? "" : autorId;
    }

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }
}
