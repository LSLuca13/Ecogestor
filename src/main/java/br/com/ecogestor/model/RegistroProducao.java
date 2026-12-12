package br.com.ecogestor.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RegistroProducao extends Entidade {
    private String produtoId = "";
    private int quantidade = 1;
    private LocalDate data = LocalDate.now();
    private String status = "Concluído";
    private String descricao = "";
    private String autorId = "";
    private List<String> fotos = new ArrayList<>();

    public RegistroProducao() {}

    public String getProdutoId() {
        return produtoId;
    }

    public void setProdutoId(String produtoId) {
        this.produtoId = produtoId == null ? "" : produtoId;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(int quantidade) {
        this.quantidade = quantidade;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status == null ? "" : status;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao == null ? "" : descricao;
    }

    public String getAutorId() {
        return autorId;
    }

    public void setAutorId(String autorId) {
        this.autorId = autorId == null ? "" : autorId;
    }

    public List<String> getFotos() {
        return fotos;
    }

    public void setFotos(List<String> fotos) {
        this.fotos = fotos == null ? new ArrayList<>() : new ArrayList<>(fotos);
    }
}
