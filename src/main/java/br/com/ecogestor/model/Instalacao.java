package br.com.ecogestor.model;

public class Instalacao extends OrdemServico {
    public Instalacao() {
        setTipo("Instalação");
    }

    public String descricaoAtendimento() {
        return "Instalação e conferência dos equipamentos: " + getTitulo();
    }
}
