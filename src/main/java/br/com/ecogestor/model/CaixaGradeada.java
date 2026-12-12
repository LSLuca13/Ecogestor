package br.com.ecogestor.model;

public class CaixaGradeada extends Equipamento {
    public CaixaGradeada() {
        setTipo("Caixa gradeada");
    }

    @Override
    public String getDescricaoCompleta() {
        return descrever("Caixa gradeada para retenção de sólidos");
    }
}
