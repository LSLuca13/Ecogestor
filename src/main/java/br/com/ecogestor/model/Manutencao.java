package br.com.ecogestor.model;

public class Manutencao extends OrdemServico {
    public Manutencao() {
        setTipo("Manutenção");
    }

    public String descricaoAtendimento() {
        return "Inspeção e manutenção preventiva: " + getTitulo();
    }
}
