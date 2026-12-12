package br.com.ecogestor.model;

import java.math.BigDecimal;

public class Servico extends Produto implements Calculavel {
    public Servico() {
        setTipo("Serviço");
        setUnidade("serviço");
    }

    @Override
    public BigDecimal calcularTotal() {
        return getPreco();
    }

    public String getDescricaoCompleta() {
        return getNome() + (getDescricao().isBlank() ? "" : ". " + getDescricao());
    }
}
