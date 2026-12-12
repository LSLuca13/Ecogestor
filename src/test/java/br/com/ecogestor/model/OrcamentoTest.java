package br.com.ecogestor.model;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

class OrcamentoTest {
    private static ItemOrcamento item(int quantidade, String valor) {
        ItemOrcamento item = new ItemOrcamento();
        item.setNome("Equipamento de teste");
        item.setQuantidade(quantidade);
        item.setValorUnitario(new BigDecimal(valor));
        return item;
    }

    @Test
    void somaValoresDecimaisSemPerdaDeCentavos() {
        Orcamento orcamento = new Orcamento();
        orcamento.setItens(List.of(item(1, "0.10"), item(1, "0.20"), item(3, "10.05")));
        orcamento.setDescontoPercentual(new BigDecimal("10"));

        assertEquals(new BigDecimal("30.45"), orcamento.calcularSubtotal());
        assertEquals(new BigDecimal("3.05"), orcamento.calcularDesconto());
        assertEquals(new BigDecimal("27.40"), orcamento.calcularTotal());
        assertEquals(
                orcamento.calcularSubtotal(),
                orcamento.calcularTotal().add(orcamento.calcularDesconto()));
    }

    @Test
    void arredondaODescontoUmaVezEConservaATotalizacao() {
        Orcamento orcamento = new Orcamento();
        orcamento.setItens(List.of(item(1, "10.05")));
        orcamento.setDescontoPercentual(new BigDecimal("50"));

        assertEquals(new BigDecimal("5.03"), orcamento.calcularDesconto());
        assertEquals(new BigDecimal("5.02"), orcamento.calcularTotal());
        assertEquals(
                orcamento.calcularSubtotal(),
                orcamento.calcularDesconto().add(orcamento.calcularTotal()));
    }

    @Test
    void aceitaOsLimitesDeDescontoERejeitaValoresForaDoIntervalo() {
        BigDecimal subtotal = new BigDecimal("32000.00");
        assertEquals(subtotal, CalculadoraDesconto.aplicarDesconto(subtotal, BigDecimal.ZERO));
        assertEquals(
                new BigDecimal("0.00"),
                CalculadoraDesconto.aplicarDesconto(subtotal, new BigDecimal("100")));
        assertEquals(
                new BigDecimal("28800.00"),
                CalculadoraDesconto.aplicarDesconto(subtotal, new BigDecimal("10")));

        assertThrows(
                IllegalArgumentException.class,
                () -> CalculadoraDesconto.aplicarDesconto(subtotal, new BigDecimal("-0.01")));
        assertThrows(
                IllegalArgumentException.class,
                () -> CalculadoraDesconto.aplicarDesconto(subtotal, new BigDecimal("100.01")));
        assertThrows(
                IllegalArgumentException.class,
                () -> CalculadoraDesconto.aplicarDesconto(new BigDecimal("-1"), BigDecimal.ZERO));
        assertThrows(
                IllegalArgumentException.class,
                () -> CalculadoraDesconto.aplicarDesconto(subtotal, null));
    }

    @Test
    void multiplicaQuantidadeAntesDeSomarOrcamento() {
        ItemOrcamento item = item(12, "2500.00");
        assertEquals(new BigDecimal("30000.00"), item.calcularTotal());
        Orcamento orcamento = new Orcamento();
        orcamento.setItens(List.of(item, item(1, "2000.00")));
        assertEquals(new BigDecimal("32000.00"), orcamento.calcularTotal());
    }

    @Test
    void equipamentoMantemDadosDoCatalogoNaEspecializacao() {
        Produto produto = new Produto();
        produto.setNome("Caixa de gordura 250 L");
        produto.setTipo("Caixa de gordura");
        produto.setDescricao("Tampa removível");
        produto.setCapacidade("250 litros");
        produto.setPreco(new BigDecimal("650.00"));
        produto.setEstoque(4);
        produto.setVersao(3);

        Equipamento equipamento = produto.criarEquipamento();
        assertInstanceOf(CaixaDeGordura.class, equipamento);
        assertEquals(produto.getId(), equipamento.getId());
        assertEquals(3, equipamento.getVersao());
        assertEquals(4, equipamento.getEstoque());
        assertEquals(new BigDecimal("650.00"), equipamento.calcularTotal());
        assertTrue(equipamento.getDescricaoCompleta().contains("250 litros"));
        assertTrue(equipamento.getDescricaoCompleta().contains("Tampa removível"));
    }
}
