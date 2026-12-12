package br.com.ecogestor.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Orcamento extends Entidade implements Calculavel {
    private String numero = "";
    private String clienteId = "";
    private List<ItemOrcamento> itens = new ArrayList<>();
    private BigDecimal descontoPercentual = BigDecimal.ZERO;
    private String status = "Rascunho";
    private LocalDate data = LocalDate.now();
    private LocalDate validade = LocalDate.now().plusDays(15);
    private String pagamento = "";
    private String observacoes = "";
    private String frete = "";
    private String prazoEntrega = "";
    private String responsavel = "";

    public Orcamento() {}

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero == null ? "" : numero;
    }

    public String getClienteId() {
        return clienteId;
    }

    public void setClienteId(String clienteId) {
        this.clienteId = clienteId == null ? "" : clienteId;
    }

    public List<ItemOrcamento> getItens() {
        return itens;
    }

    public void setItens(List<ItemOrcamento> itens) {
        this.itens = itens == null ? new ArrayList<>() : new ArrayList<>(itens);
    }

    public BigDecimal getDescontoPercentual() {
        return descontoPercentual;
    }

    public void setDescontoPercentual(BigDecimal descontoPercentual) {
        this.descontoPercentual = descontoPercentual == null ? BigDecimal.ZERO : descontoPercentual;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status == null ? "" : status;
    }

    public LocalDate getData() {
        return data;
    }

    public void setData(LocalDate data) {
        this.data = data;
    }

    public LocalDate getValidade() {
        return validade;
    }

    public void setValidade(LocalDate validade) {
        this.validade = validade;
    }

    public String getPagamento() {
        return pagamento;
    }

    public void setPagamento(String pagamento) {
        this.pagamento = pagamento == null ? "" : pagamento;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public void setObservacoes(String observacoes) {
        this.observacoes = observacoes == null ? "" : observacoes;
    }

    public String getFrete() {
        return frete;
    }

    public void setFrete(String frete) {
        this.frete = frete == null ? "" : frete;
    }

    public String getPrazoEntrega() {
        return prazoEntrega;
    }

    public void setPrazoEntrega(String prazoEntrega) {
        this.prazoEntrega = prazoEntrega == null ? "" : prazoEntrega;
    }

    public String getResponsavel() {
        return responsavel;
    }

    public void setResponsavel(String responsavel) {
        this.responsavel = responsavel == null ? "" : responsavel;
    }

    public BigDecimal calcularSubtotal() {
        return itens.stream()
                .map(ItemOrcamento::calcularTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calcularDesconto() {
        return CalculadoraDesconto.calcularDesconto(calcularSubtotal(), descontoPercentual);
    }

    @Override
    public BigDecimal calcularTotal() {
        return CalculadoraDesconto.aplicarDesconto(calcularSubtotal(), descontoPercentual);
    }
}
