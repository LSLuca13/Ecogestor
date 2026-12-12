package br.com.ecogestor.service;

import static org.junit.jupiter.api.Assertions.*;

import br.com.ecogestor.model.Cliente;
import br.com.ecogestor.model.Empresa;
import br.com.ecogestor.model.ItemOrcamento;
import br.com.ecogestor.model.Orcamento;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

class OrcamentoPdfServiceTest {
    @TempDir Path pasta;

    @Test
    void geraOrcamentoA4ComValoresEIdentificacao() throws Exception {
        Orcamento orcamento = exemplo();
        orcamento
                .getItens()
                .add(item("Fossa séptica 3.000 L", "Equipamento em fibra de vidro.", 2, "1234.56"));
        orcamento.setDescontoPercentual(new BigDecimal("10"));
        Path arquivo =
                new OrcamentoPdfService()
                        .gerar(orcamento, cliente(), empresa(), pasta.resolve("orcamento.pdf"));
        assertTrue(Files.size(arquivo) > 1_000);
        try (PDDocument pdf = Loader.loadPDF(arquivo.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertEquals(1, pdf.getNumberOfPages());
            assertEquals(PDRectangle.A4.getWidth(), pdf.getPage(0).getMediaBox().getWidth(), .1);
            assertTrue(texto.contains("Cliente de demonstração"));
            assertTrue(texto.contains("ORC-TESTE-001"));
            assertTrue(texto.contains("R$ 2.469,12"));
            assertTrue(texto.contains("R$ 246,91"));
            assertTrue(texto.contains("R$ 2.222,21"));
            assertTrue(texto.contains("Página 1 de 1"));
            assertFalse(texto.contains("NaN"));
        }
    }

    @Test
    void divideTabelaEObservacoesLongasSemPerderConteudo() throws Exception {
        Orcamento orcamento = exemplo();
        orcamento
                .getItens()
                .add(
                        item(
                                "PRIMEIRO-EQUIPAMENTO",
                                "Descrição longa de instalação e acabamento. ".repeat(500)
                                        + " FIM-DA-DESCRICAO",
                                1,
                                "500"));
        for (int numero = 1; numero <= 30; numero++) {
            orcamento
                    .getItens()
                    .add(
                            item(
                                    "EQUIPAMENTO-" + numero,
                                    "Descrição do equipamento " + numero,
                                    1,
                                    "100"));
        }
        orcamento.setObservacoes(
                "Observações específicas do cliente. ".repeat(250) + " FIM-DAS-OBSERVACOES");
        Path arquivo =
                new OrcamentoPdfService()
                        .gerar(orcamento, cliente(), empresa(), pasta.resolve("multipagina.pdf"));
        try (PDDocument pdf = Loader.loadPDF(arquivo.toFile())) {
            assertTrue(pdf.getNumberOfPages() >= 4);
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("FIM-DA-DESCRICAO"));
            assertTrue(texto.contains("EQUIPAMENTO-30"));
            assertTrue(texto.contains("FIM-DAS-OBSERVACOES"));
            assertTrue(texto.contains("R$ 3.500,00"));
            PDFTextStripper porPagina = new PDFTextStripper();
            for (int numero = 1; numero <= pdf.getNumberOfPages(); numero++) {
                porPagina.setStartPage(numero);
                porPagina.setEndPage(numero);
                String pagina = porPagina.getText(pdf);
                assertTrue(pagina.contains("Orçamento Fossas Ecológicas"));
                assertTrue(pagina.contains("Página " + numero + " de " + pdf.getNumberOfPages()));
            }
        }
    }

    @Test
    void preservaCentavosEPercentualFracionado() throws Exception {
        Orcamento orcamento = exemplo();
        orcamento.getItens().add(item("Filtro anaeróbio", "Modelo padrão", 3, "0.10"));
        orcamento.setDescontoPercentual(new BigDecimal("2.5"));
        Path arquivo =
                new OrcamentoPdfService()
                        .gerar(orcamento, cliente(), empresa(), pasta.resolve("centavos.pdf"));
        try (PDDocument pdf = Loader.loadPDF(arquivo.toFile())) {
            String texto = new PDFTextStripper().getText(pdf);
            assertTrue(texto.contains("Desconto (2,5%)"));
            assertTrue(texto.contains("R$ 0,30"));
            assertTrue(texto.contains("R$ 0,01"));
            assertTrue(texto.contains("R$ 0,29"));
        }
    }

    private Orcamento exemplo() {
        Orcamento orcamento = new Orcamento();
        orcamento.setNumero("ORC-TESTE-001");
        orcamento.setData(LocalDate.of(2026, 12, 11));
        orcamento.setValidade(LocalDate.of(2026, 12, 26));
        orcamento.setPagamento("À vista");
        orcamento.setFrete("Incluso");
        orcamento.setPrazoEntrega("10 dias úteis");
        orcamento.setResponsavel("Responsável de demonstração");
        return orcamento;
    }

    private ItemOrcamento item(String nome, String descricao, int quantidade, String valor) {
        ItemOrcamento item = new ItemOrcamento();
        item.setNome(nome);
        item.setDescricao(descricao);
        item.setQuantidade(quantidade);
        item.setValorUnitario(new BigDecimal(valor));
        return item;
    }

    private Cliente cliente() {
        Cliente cliente = new Cliente();
        cliente.setNome("Cliente de demonstração");
        cliente.setEndereco("Endereço de demonstração");
        cliente.setCidade("Porto Seguro/BA");
        cliente.setTelefone("(73) 00000-0000");
        return cliente;
    }

    private Empresa empresa() {
        Empresa empresa = new Empresa();
        empresa.setNome("Fossas Ecológicas");
        empresa.setDocumento("31.371.742/0001-57");
        empresa.setEndereco("Estrada Arraial D’Ajuda/Trancoso, km 07");
        empresa.setCidade("Porto Seguro/BA");
        empresa.setTelefone("(73) 99930550 / (73) 999944502");
        empresa.setEmail("alexfossasecologicas@gmail.com");
        empresa.setBanco("C6 Bank");
        empresa.setFavorecido("AFS Guimarães Eireli");
        return empresa;
    }
}
