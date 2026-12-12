package br.com.ecogestor.model;

import java.util.UUID;

public abstract class Entidade {
    private String id = UUID.randomUUID().toString();
    private long versao;

    public Entidade() {}

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public long getVersao() {
        return versao;
    }

    public void setVersao(long versao) {
        this.versao = versao;
    }
}
