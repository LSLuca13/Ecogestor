package br.com.ecogestor.model;

public enum Perfil {
    ADMINISTRADOR("Administrador"),
    OBRAS("Obras"),
    PRODUCAO("Produção"),
    ESTOQUE("Estoque"),
    COMERCIAL("Comercial");
    private final String descricao;

    Perfil(String descricao) {
        this.descricao = descricao;
    }

    @Override
    public String toString() {
        return descricao;
    }
}
