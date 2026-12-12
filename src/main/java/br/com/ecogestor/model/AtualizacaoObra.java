package br.com.ecogestor.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AtualizacaoObra extends Entidade {
    private LocalDateTime data = LocalDateTime.now();
    private String autorId = "";
    private String etapa = "Início";
    private String descricao = "";
    private List<String> fotos = new ArrayList<>();

    public AtualizacaoObra() {}

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }

    public String getAutorId() {
        return autorId;
    }

    public void setAutorId(String autorId) {
        this.autorId = autorId == null ? "" : autorId;
    }

    public String getEtapa() {
        return etapa;
    }

    public void setEtapa(String etapa) {
        this.etapa = etapa == null ? "" : etapa;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao == null ? "" : descricao;
    }

    public List<String> getFotos() {
        return fotos;
    }

    public void setFotos(List<String> fotos) {
        this.fotos = fotos == null ? new ArrayList<>() : new ArrayList<>(fotos);
    }
}
