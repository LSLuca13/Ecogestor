package br.com.ecogestor.model;

public class ETE extends Equipamento {
    public ETE() {
        setTipo("ETE");
    }

    @Override
    public String getDescricaoCompleta() {
        return descrever("Estação de tratamento de esgoto");
    }
}
