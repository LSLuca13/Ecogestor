package br.com.ecogestor.model;

import java.math.BigDecimal;

public class Produto extends Entidade {
    private String nome = "";
    private String descricao = "";
    private String tipo = "Equipamento";
    private String capacidade = "";
    private String unidade = "un";
    private BigDecimal preco = BigDecimal.ZERO;
    private int estoque = 0;
    private int estoqueMinimo = 0;

    public Produto() {}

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

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo == null ? "" : tipo;
    }

    public String getCapacidade() {
        return capacidade;
    }

    public void setCapacidade(String capacidade) {
        this.capacidade = capacidade == null ? "" : capacidade;
    }

    public String getUnidade() {
        return unidade;
    }

    public void setUnidade(String unidade) {
        this.unidade = unidade == null ? "" : unidade;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public void setPreco(BigDecimal preco) {
        this.preco = preco == null ? BigDecimal.ZERO : preco;
    }

    public int getEstoque() {
        return estoque;
    }

    public void setEstoque(int estoque) {
        this.estoque = estoque;
    }

    public int getEstoqueMinimo() {
        return estoqueMinimo;
    }

    public void setEstoqueMinimo(int estoqueMinimo) {
        this.estoqueMinimo = estoqueMinimo;
    }

    public Equipamento criarEquipamento() {
        return Equipamento.deProduto(this);
    }

    @Override
    public String toString() {
        return nome;
    }
}
