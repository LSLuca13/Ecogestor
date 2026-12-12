package br.com.ecogestor.service;

import br.com.ecogestor.model.Cliente;
import br.com.ecogestor.model.Empresa;
import br.com.ecogestor.model.ItemOrcamento;
import br.com.ecogestor.model.Orcamento;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Gera o orçamento comercial com a estrutura do modelo da empresa. */
public class OrcamentoPdfService {
    private static final Locale BRASIL = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color VERMELHO = new Color(183, 24, 24);
    private static final Color VERDE = new Color(23, 63, 49);
    private static final float MARGEM = 36;
    private static final float RODAPE = 48;
    private static final float LARGURA = PDRectangle.A4.getWidth() - MARGEM * 2;
    private static final float ENTRELINHA = 10.6f;
    private static final float PREENCHIMENTO = 4;
    private static final float[] PROPORCOES = {.06f, .085f, .33f, .115f, .15f, .105f, .155f};

    public Path gerar(Orcamento orcamento, Cliente cliente, Empresa empresa, Path destino)
            throws IOException {
        Objects.requireNonNull(orcamento, "Informe o orçamento.");
        Objects.requireNonNull(cliente, "Informe o cliente.");
        Objects.requireNonNull(empresa, "Informe a empresa.");
        Objects.requireNonNull(destino, "Informe o arquivo de destino.");
        Path arquivo = destino.toAbsolutePath().normalize();
        Files.createDirectories(arquivo.getParent());
        Path temporario = Files.createTempFile(arquivo.getParent(), "ecogestor-orcamento-", ".pdf");
        try {
            try (PDDocument documento = new PDDocument()) {
                documento
                        .getDocumentInformation()
                        .setTitle("Orçamento " + texto(orcamento.getNumero()));
                documento.getDocumentInformation().setAuthor(texto(empresa.getNome()));
                documento
                        .getDocumentInformation()
                        .setSubject("Proposta comercial para " + texto(cliente.getNome()));
                try (Compositor compositor =
                        new Compositor(documento, orcamento, cliente, empresa)) {
                    compositor.compor();
                }
                documento.save(temporario.toFile());
            }
            // O arquivo escolhido só é substituído depois que o PDF está completo.
            try {
                Files.move(
                        temporario,
                        arquivo,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException excecao) {
                Files.move(temporario, arquivo, StandardCopyOption.REPLACE_EXISTING);
            }
            return arquivo;
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    private static String texto(Object valor) {
        return valor == null ? "" : valor.toString().strip();
    }

    private static String informado(Object valor) {
        return texto(valor).isBlank() ? "Não informado" : texto(valor);
    }

    private static String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(BRASIL)
                .format(valor == null ? BigDecimal.ZERO : valor)
                .replace('\u00a0', ' ');
    }

    private static String data(LocalDate valor) {
        return valor == null ? "Não informada" : DATA.format(valor);
    }

    private static final class Compositor implements AutoCloseable {
        private final PDDocument documento;
        private final Orcamento orcamento;
        private final Cliente cliente;
        private final Empresa empresa;
        private final PDFont normal = new PDType1Font(Standard14Fonts.FontName.TIMES_ROMAN);
        private final PDFont negrito = new PDType1Font(Standard14Fonts.FontName.TIMES_BOLD);
        private final PDFont sans = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private final PDFont sansNegrito = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        private final float[] colunas = new float[PROPORCOES.length];
        private final PDImageXObject logo;
        private PDPageContentStream conteudo;
        private float y;

        private Compositor(
                PDDocument documento, Orcamento orcamento, Cliente cliente, Empresa empresa)
                throws IOException {
            this.documento = documento;
            this.orcamento = orcamento;
            this.cliente = cliente;
            this.empresa = empresa;
            for (int i = 0; i < colunas.length; i++) colunas[i] = LARGURA * PROPORCOES[i];
            try (InputStream imagem =
                    OrcamentoPdfService.class.getResourceAsStream("/images/brand-company.png")) {
                logo =
                        imagem == null
                                ? null
                                : PDImageXObject.createFromByteArray(
                                        documento, imagem.readAllBytes(), "Fossas Ecológicas");
            }
        }

        private void compor() throws IOException {
            novaPagina(false);
            dadosCliente();
            tituloTabela();
            cabecalhoTabela();
            List<ItemOrcamento> itens =
                    orcamento.getItens() == null ? List.of() : orcamento.getItens();
            for (ItemOrcamento item : itens) linhaItem(item);
            if (itens.isEmpty())
                linhaTabela(List.of("", "", "Nenhum item informado", "", "", "", ""), normal, 8.7f);
            // Mantém o espaço visual de preenchimento do orçamento de referência.
            for (int i = itens.size(); i < 4; i++)
                linhaTabela(List.of("", "", "", "", "", "", ""), normal, 8.7f);
            totais();
            if (!texto(orcamento.getObservacoes()).isBlank()) {
                y -= 8;
                paragrafo("Obs.: " + texto(orcamento.getObservacoes()), normal, 9, Color.BLACK);
            }
            y -= 10;
            condicoes();
            deposito();
            y -= 10;
            paragrafo(
                    informado(empresa.getCidade()) + ", " + data(orcamento.getData()),
                    negrito,
                    10,
                    Color.BLACK);
            fecharPagina();
            numerarPaginas();
        }

        private void novaPagina(boolean repetirTabela) throws IOException {
            fecharPagina();
            PDPage pagina = new PDPage(PDRectangle.A4);
            documento.addPage(pagina);
            conteudo = new PDPageContentStream(documento, pagina);
            y = PDRectangle.A4.getHeight() - MARGEM;
            cabecalhoEmpresa();
            if (documento.getNumberOfPages() > 1) {
                paragrafo(
                        "Cliente: "
                                + informado(cliente.getNome())
                                + " | Continuação do orçamento "
                                + informado(orcamento.getNumero()),
                        negrito,
                        9,
                        Color.BLACK);
                y -= 6;
            }
            if (repetirTabela) {
                tituloTabela();
                cabecalhoTabela();
            }
        }

        private void cabecalhoEmpresa() throws IOException {
            if (logo != null) {
                float altura = 68;
                float largura = altura * logo.getWidth() / logo.getHeight();
                conteudo.drawImage(
                        logo,
                        (PDRectangle.A4.getWidth() - largura) / 2,
                        y - altura,
                        largura,
                        altura);
                y -= altura + 7;
            }
            centralizado("Orçamento " + informado(empresa.getNome()), sansNegrito, 13, Color.BLACK);
            y -= 3;
            centralizado(
                    informado(empresa.getNome()) + " - CNPJ: " + informado(empresa.getDocumento()),
                    sans,
                    8.7f,
                    Color.BLACK);
            centralizado(
                    "Endereço: "
                            + informado(empresa.getEndereco())
                            + complemento(empresa.getCidade(), " - ")
                            + complemento(empresa.getCep(), " | CEP: "),
                    sans,
                    8.5f,
                    Color.BLACK);
            centralizado(
                    "Telefone: "
                            + informado(empresa.getTelefone())
                            + " | Email: "
                            + informado(empresa.getEmail()),
                    sans,
                    8.5f,
                    Color.BLACK);
            y -= 5;
            centralizado(
                    "Orçamento nº "
                            + informado(orcamento.getNumero())
                            + " | Emissão: "
                            + data(orcamento.getData())
                            + " | Validade: "
                            + data(orcamento.getValidade()),
                    sans,
                    8,
                    VERDE);
            y -= 12;
        }

        private String complemento(String valor, String prefixo) {
            return texto(valor).isBlank() ? "" : prefixo + texto(valor);
        }

        private void dadosCliente() throws IOException {
            paragrafo("DADOS DO CLIENTE:", negrito, 10.3f, Color.BLACK);
            paragrafo(
                    "Nome: "
                            + informado(cliente.getNome())
                            + "     CPF ou CNPJ: "
                            + informado(cliente.getDocumento()),
                    normal,
                    9.5f,
                    Color.BLACK);
            paragrafo(
                    "Endereço: "
                            + informado(cliente.getEndereco())
                            + complemento(cliente.getCidade(), " - "),
                    normal,
                    9.5f,
                    Color.BLACK);
            paragrafo(
                    "Telefone: "
                            + informado(cliente.getTelefone())
                            + "     Responsável pela obra: "
                            + informado(orcamento.getResponsavel()),
                    normal,
                    9.5f,
                    Color.BLACK);
            y -= 10;
        }

        private void tituloTabela() throws IOException {
            garantirEspaco(47, false);
            float altura = 22;
            caixa(MARGEM, y - altura, LARGURA, altura);
            escrever(
                    "FOSSAS ECOLÓGICAS TRATAMENTO DE ESGOTOS - ORÇAMENTO",
                    negrito,
                    9.2f,
                    MARGEM
                            + (LARGURA
                                            - largura(
                                                    "FOSSAS ECOLÓGICAS TRATAMENTO DE ESGOTOS -"
                                                        + " ORÇAMENTO",
                                                    negrito,
                                                    9.2f))
                                    / 2,
                    y - 14,
                    Color.BLACK);
            y -= altura + 10;
        }

        private void cabecalhoTabela() throws IOException {
            String[] titulos = {
                "Quant.", "Mod.", "Descrição", "Local", "Valor unit.", "Desconto", "Valor total"
            };
            float x = MARGEM;
            float altura = 21;
            for (int i = 0; i < colunas.length; i++) {
                caixa(x, y - altura, colunas[i], altura);
                escrever(
                        titulos[i],
                        negrito,
                        8.1f,
                        x + (colunas[i] - largura(titulos[i], negrito, 8.1f)) / 2,
                        y - 13,
                        Color.BLACK);
                x += colunas[i];
            }
            y -= altura;
        }

        private void linhaItem(ItemOrcamento item) throws IOException {
            Objects.requireNonNull(item, "O orçamento contém um item vazio.");
            String descricao = informado(item.getNome());
            if (!texto(item.getDescricao()).isBlank())
                descricao += "\n" + texto(item.getDescricao());
            linhaTabela(
                    List.of(
                            String.format(BRASIL, "%02d", item.getQuantidade()),
                            texto(item.getModelo()),
                            descricao,
                            texto(item.getLocal()),
                            moeda(item.getValorUnitario()),
                            "-",
                            moeda(item.calcularTotal())),
                    normal,
                    8.7f);
        }

        // Uma descrição pode continuar em outra página sem perder nenhuma linha.
        private void linhaTabela(List<String> valores, PDFont fonte, float tamanho)
                throws IOException {
            List<List<String>> celulas = new ArrayList<>();
            int maior = 1;
            for (int i = 0; i < colunas.length; i++) {
                List<String> linhas =
                        quebrar(valores.get(i), fonte, tamanho, colunas[i] - PREENCHIMENTO * 2);
                celulas.add(linhas);
                maior = Math.max(maior, linhas.size());
            }
            int inicio = 0;
            while (inicio < maior) {
                int disponiveis = (int) Math.floor((y - RODAPE - PREENCHIMENTO * 2) / ENTRELINHA);
                if (disponiveis < 1) {
                    novaPagina(true);
                    continue;
                }
                int quantidade = Math.min(maior - inicio, disponiveis);
                float altura = quantidade * ENTRELINHA + PREENCHIMENTO * 2;
                float x = MARGEM;
                for (int coluna = 0; coluna < colunas.length; coluna++) {
                    caixa(x, y - altura, colunas[coluna], altura);
                    List<String> linhas = celulas.get(coluna);
                    for (int linha = 0;
                            linha < quantidade && inicio + linha < linhas.size();
                            linha++) {
                        String valor = linhas.get(inicio + linha);
                        float textoX = x + PREENCHIMENTO;
                        if (coluna == 0)
                            textoX = x + (colunas[coluna] - largura(valor, fonte, tamanho)) / 2;
                        if (coluna >= 4)
                            textoX =
                                    x
                                            + colunas[coluna]
                                            - PREENCHIMENTO
                                            - largura(valor, fonte, tamanho);
                        escrever(
                                valor,
                                fonte,
                                tamanho,
                                textoX,
                                y - PREENCHIMENTO - tamanho - linha * ENTRELINHA,
                                Color.BLACK);
                    }
                    x += colunas[coluna];
                }
                y -= altura;
                inicio += quantidade;
                if (inicio < maior) novaPagina(true);
            }
        }

        private void totais() throws IOException {
            float desconto = 20;
            float alturaTotal = 24;
            garantirEspaco(desconto * 2 + alturaTotal, true);
            float larguraRotulo = colunas[5] + colunas[4];
            float larguraValor = colunas[6];
            float inicioResumo = MARGEM + LARGURA - larguraRotulo - larguraValor;
            String percentual =
                    NumberFormat.getNumberInstance(BRASIL)
                            .format(
                                    orcamento.getDescontoPercentual() == null
                                            ? BigDecimal.ZERO
                                            : orcamento.getDescontoPercentual());
            String[] rotulos = {"TOTAL", "Desconto (" + percentual + "%)", "VALOR TOTAL"};
            BigDecimal[] valores = {
                orcamento.calcularSubtotal(),
                orcamento.calcularDesconto(),
                orcamento.calcularTotal()
            };
            for (int i = 0; i < rotulos.length; i++) {
                float altura = i == 2 ? alturaTotal : desconto;
                caixa(MARGEM, y - altura, inicioResumo - MARGEM, altura);
                caixa(inicioResumo, y - altura, larguraRotulo, altura);
                caixa(inicioResumo + larguraRotulo, y - altura, larguraValor, altura);
                escrever(rotulos[i], negrito, 9, inicioResumo + 6, y - altura / 2 - 3, Color.BLACK);
                String valor = moeda(valores[i]);
                float tamanho = 9;
                while (largura(valor, negrito, tamanho) > larguraValor - 8 && tamanho > 6)
                    tamanho -= .25f;
                escrever(
                        valor,
                        negrito,
                        tamanho,
                        MARGEM + LARGURA - 4 - largura(valor, negrito, tamanho),
                        y - altura / 2 - 3,
                        Color.BLACK);
                y -= altura;
            }
        }

        private void condicoes() throws IOException {
            String pagamento =
                    texto(orcamento.getPagamento()).isBlank()
                            ? informado(empresa.getPagamento())
                            : orcamento.getPagamento();
            paragrafo("FORMA DE PAGAMENTO: " + pagamento, negrito, 9, Color.BLACK);
            paragrafo(
                    "FRETE: "
                            + (texto(orcamento.getFrete()).isBlank()
                                    ? "A combinar"
                                    : orcamento.getFrete()),
                    normal,
                    9,
                    Color.BLACK);
            paragrafo(
                    "PRAZO DE ENTREGA: "
                            + (texto(orcamento.getPrazoEntrega()).isBlank()
                                    ? "A combinar"
                                    : orcamento.getPrazoEntrega()),
                    negrito,
                    9,
                    Color.BLACK);
            paragrafo(
                    "NA CONFIRMAÇÃO DO PEDIDO ENCAMINHAREMOS: Nota fiscal, manuais e contrato.",
                    normal,
                    9,
                    Color.BLACK);
            paragrafo(
                    "NÃO FAZEM PARTE DO ESCOPO DE FORNECIMENTO: Conexões hidráulicas de"
                        + " interligação entre os equipamentos ou materiais necessários para"
                        + " instalação, como brita, areia e maquinário, salvo quando discriminados"
                        + " neste orçamento.",
                    normal,
                    9,
                    VERMELHO);
            paragrafo(
                    "INSTALAÇÃO: O valor da instalação é definido mediante avaliação do local,"
                        + " considerando encanações, tipo de solo e terreno, e não está incluso no"
                        + " valor dos equipamentos, salvo indicação expressa neste orçamento.",
                    normal,
                    9,
                    Color.BLACK);
            paragrafo(
                    "IMPORTANTE: O serviço de instalação não contempla acabamentos como alvenaria"
                        + " ou laje, jardinagem, marcenaria, eletricidade e encanamento interno,"
                        + " nem retirada de entulho ou caçamba. Se necessários, esses serviços"
                        + " serão cobrados à parte.",
                    negrito,
                    9,
                    VERMELHO);
            if (!texto(empresa.getObservacoes()).isBlank())
                paragrafo("OBS.: " + empresa.getObservacoes(), normal, 9, Color.BLACK);
        }

        private void deposito() throws IOException {
            if (texto(empresa.getBanco()).isBlank()
                    && texto(empresa.getPix()).isBlank()
                    && texto(empresa.getFavorecido()).isBlank()) return;
            y -= 12;
            garantirEspaco(60, false);
            paragrafo("DADOS PARA DEPÓSITO:", negrito, 10, Color.BLACK);
            if (!texto(empresa.getBanco()).isBlank())
                paragrafo("Banco: " + empresa.getBanco(), sans, 9, Color.BLACK);
            if (!texto(empresa.getFavorecido()).isBlank())
                paragrafo("Favorecido: " + empresa.getFavorecido(), sans, 9, Color.BLACK);
            if (!texto(empresa.getDocumento()).isBlank())
                paragrafo("CNPJ: " + empresa.getDocumento(), sans, 9, Color.BLACK);
            if (!texto(empresa.getAgencia()).isBlank() || !texto(empresa.getConta()).isBlank()) {
                paragrafo(
                        "Agência: "
                                + informado(empresa.getAgencia())
                                + " | Conta: "
                                + informado(empresa.getConta()),
                        sans,
                        9,
                        Color.BLACK);
            }
            if (!texto(empresa.getPix()).isBlank())
                paragrafo("PIX: " + empresa.getPix(), sans, 9, Color.BLACK);
        }

        private void centralizado(String valor, PDFont fonte, float tamanho, Color cor)
                throws IOException {
            for (String linha : quebrar(valor, fonte, tamanho, LARGURA)) {
                escrever(
                        linha,
                        fonte,
                        tamanho,
                        MARGEM + (LARGURA - largura(linha, fonte, tamanho)) / 2,
                        y - tamanho,
                        cor);
                y -= tamanho + 3;
            }
        }

        private void paragrafo(String valor, PDFont fonte, float tamanho, Color cor)
                throws IOException {
            float entrelinha = tamanho + 2.2f;
            for (String linha : quebrar(valor, fonte, tamanho, LARGURA)) {
                garantirEspaco(entrelinha, false);
                escrever(linha, fonte, tamanho, MARGEM, y - tamanho, cor);
                y -= entrelinha;
            }
        }

        private void garantirEspaco(float altura, boolean tabela) throws IOException {
            if (y - altura < RODAPE) novaPagina(tabela);
        }

        private void caixa(float x, float base, float largura, float altura) throws IOException {
            conteudo.setStrokingColor(Color.BLACK);
            conteudo.setLineWidth(.55f);
            conteudo.addRect(x, base, largura, altura);
            conteudo.stroke();
        }

        private void escrever(
                String valor, PDFont fonte, float tamanho, float x, float base, Color cor)
                throws IOException {
            conteudo.beginText();
            conteudo.setFont(fonte, tamanho);
            conteudo.setNonStrokingColor(cor);
            conteudo.newLineAtOffset(x, base);
            conteudo.showText(compativel(valor, fonte));
            conteudo.endText();
        }

        private float largura(String valor, PDFont fonte, float tamanho) throws IOException {
            return fonte.getStringWidth(compativel(valor, fonte)) / 1000 * tamanho;
        }

        // Preserva acentos do português e normaliza caracteres fora da fonte PDF padrão.
        private String compativel(String valor, PDFont fonte) throws IOException {
            String original =
                    texto(valor)
                            .replace('\u00a0', ' ')
                            .replace('\u2011', '-')
                            .replace('\u2013', '-')
                            .replace('\u2014', '-');
            StringBuilder resultado = new StringBuilder();
            for (int codigo : original.codePoints().toArray()) {
                if (Character.isISOControl(codigo)) {
                    resultado.append(' ');
                    continue;
                }
                String caractere = new String(Character.toChars(codigo));
                try {
                    fonte.encode(caractere);
                    resultado.append(caractere);
                } catch (IllegalArgumentException excecao) {
                    resultado.append('?');
                }
            }
            return resultado.toString();
        }

        private List<String> quebrar(String valor, PDFont fonte, float tamanho, float limite)
                throws IOException {
            List<String> linhas = new ArrayList<>();
            String original = texto(valor);
            for (String paragrafo : original.split("\\R", -1)) {
                StringBuilder atual = new StringBuilder();
                for (String palavraOriginal : paragrafo.strip().split("\\s+")) {
                    String palavra = compativel(palavraOriginal, fonte);
                    if (palavra.isEmpty()) continue;
                    String candidato = atual.isEmpty() ? palavra : atual + " " + palavra;
                    if (largura(candidato, fonte, tamanho) <= limite) {
                        if (!atual.isEmpty()) atual.append(' ');
                        atual.append(palavra);
                        continue;
                    }
                    if (!atual.isEmpty()) {
                        linhas.add(atual.toString());
                        atual.setLength(0);
                    }
                    for (int codigo : palavra.codePoints().toArray()) {
                        String caractere = new String(Character.toChars(codigo));
                        if (!atual.isEmpty()
                                && largura(atual + caractere, fonte, tamanho) > limite) {
                            linhas.add(atual.toString());
                            atual.setLength(0);
                        }
                        atual.append(caractere);
                    }
                }
                if (!atual.isEmpty() || paragrafo.isBlank()) linhas.add(atual.toString());
            }
            return linhas.isEmpty() ? List.of("") : linhas;
        }

        private void numerarPaginas() throws IOException {
            int total = documento.getNumberOfPages();
            for (int indice = 0; indice < total; indice++) {
                PDPage pagina = documento.getPage(indice);
                try (PDPageContentStream rodape =
                        new PDPageContentStream(
                                documento,
                                pagina,
                                PDPageContentStream.AppendMode.APPEND,
                                true,
                                true)) {
                    rodape.setStrokingColor(new Color(190, 196, 190));
                    rodape.setLineWidth(.4f);
                    rodape.moveTo(MARGEM, 35);
                    rodape.lineTo(MARGEM + LARGURA, 35);
                    rodape.stroke();
                    String numero = "Página " + (indice + 1) + " de " + total;
                    rodape.beginText();
                    rodape.setFont(sans, 8);
                    rodape.setNonStrokingColor(new Color(80, 88, 80));
                    rodape.newLineAtOffset(MARGEM + LARGURA - largura(numero, sans, 8), 23);
                    rodape.showText(compativel(numero, sans));
                    rodape.endText();
                    rodape.beginText();
                    rodape.setFont(sans, 8);
                    rodape.newLineAtOffset(MARGEM, 23);
                    rodape.showText(
                            "EcoGestor | " + compativel(texto(orcamento.getNumero()), sans));
                    rodape.endText();
                }
            }
        }

        private void fecharPagina() throws IOException {
            if (conteudo != null) {
                conteudo.close();
                conteudo = null;
            }
        }

        @Override
        public void close() throws IOException {
            fecharPagina();
        }
    }
}
