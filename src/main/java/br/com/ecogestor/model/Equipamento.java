package br.com.ecogestor.model;

import java.math.BigDecimal;

public abstract class Equipamento extends Produto implements Calculavel {
    public Equipamento() {}

    public abstract String getDescricaoCompleta();

    @Override
    public BigDecimal calcularTotal() {
        return getPreco();
    }

    // O catálogo escolhe a especialização sem duplicar os dados do equipamento.
    public static Equipamento deProduto(Produto produto) {
        String tipo = produto.getTipo().toLowerCase(java.util.Locale.ROOT);
        Equipamento equipamento =
                tipo.contains("gordura")
                        ? new CaixaDeGordura()
                        : tipo.contains("grade") ? new CaixaGradeada() : new ETE();
        equipamento.setId(produto.getId());
        equipamento.setVersao(produto.getVersao());
        equipamento.setNome(produto.getNome());
        equipamento.setDescricao(produto.getDescricao());
        equipamento.setCapacidade(produto.getCapacidade());
        equipamento.setUnidade(produto.getUnidade());
        equipamento.setPreco(produto.getPreco());
        equipamento.setEstoque(produto.getEstoque());
        equipamento.setEstoqueMinimo(produto.getEstoqueMinimo());
        return equipamento;
    }

    protected String descrever(String categoria) {
        return categoria
                + (getCapacidade().isBlank() ? "" : " — " + getCapacidade())
                + (getDescricao().isBlank() ? "" : ". " + getDescricao());
    }
}
