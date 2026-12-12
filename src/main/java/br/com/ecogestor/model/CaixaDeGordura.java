package br.com.ecogestor.model;

public class CaixaDeGordura extends Equipamento {
    public CaixaDeGordura() {
        setTipo("Caixa de gordura");
    }

    @Override
    public String getDescricaoCompleta() {
        return descrever("Caixa separadora de gordura");
    }
}
