package br.com.ecogestor.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class ItemOrcamento implements Calculavel {
    private String produtoId = "";
    private String nome = "";
    private String descricao = "";
    private String modelo = "";
    private String local = "";
    private int quantidade = 1;
    private BigDecimal valorUnitario = BigDecimal.ZERO;

    public ItemOrcamento() {}

    public String getProdutoId() {
        return produtoId;
    }

    public void setProdutoId(String produtoId) {
        this.produtoId = produtoId == null ? "" : produtoId;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome == null ? "" : nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao == null ? "" : descricao;
    }

    public String getModelo() {
        return modelo;
    }

    public void setModelo(String modelo) {
        this.modelo = modelo == null ? "" : modelo;
    }

    public String getLocal() {
        return local;
    }

    public void setLocal(String local) {
        this.local = local == null ? "" : local;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(int quantidade) {
        this.quantidade = quantidade;
    }

    public BigDecimal getValorUnitario() {
        return valorUnitario;
    }

    public void setValorUnitario(BigDecimal valorUnitario) {
        this.valorUnitario = valorUnitario == null ? BigDecimal.ZERO : valorUnitario;
    }

    @Override
    public BigDecimal calcularTotal() {
        return valorUnitario
                .multiply(BigDecimal.valueOf(quantidade))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
