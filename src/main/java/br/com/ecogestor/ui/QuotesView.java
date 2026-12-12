package br.com.ecogestor.ui;

import br.com.ecogestor.model.*;
import br.com.ecogestor.service.EcoService;
import br.com.ecogestor.service.OrcamentoPdfService;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import org.kordamp.ikonli.feather.Feather;

import java.awt.Desktop;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.*;

public final class QuotesView {
    private final MainWindow window;
    private final EcoService service;

    public QuotesView(MainWindow window) {
        this.window = window;
        service = window.service();
    }

    private Map<String, Cliente> clients() {
        Map<String, Cliente> c = new HashMap<>();
        service.listar(Cliente.class).forEach(x -> c.put(x.getId(), x));
        return c;
    }

    public Node view() {
        Map<String, Cliente> clients = clients();
        List<Orcamento> quotes = service.listar(Orcamento.class);
        TableView<Orcamento> table = Ui.table(quotes);
        Ui.column(table, "Proposta", 155, Orcamento::getNumero);
        Ui.column(
                table,
                "Cliente",
                230,
                q ->
                        clients.containsKey(q.getClienteId())
                                ? clients.get(q.getClienteId()).getNome()
                                : "Cliente não encontrado");
        Ui.column(table, "Emissão", 105, q -> Ui.date(q.getData()));
        Ui.column(table, "Total", 140, q -> Ui.money(q.calcularTotal()));
        Ui.statusColumn(table, "Situação", Orcamento::getStatus);
        TextField search = Ui.text("");
        search.setPromptText("Buscar proposta ou cliente...");
        search.setPrefWidth(280);
        ComboBox<String> status =
                Ui.combo(
                        "Todos",
                        "Todos",
                        "Rascunho",
                        "Enviado",
                        "Aprovado",
                        "Concluído",
                        "Com problema");
        Runnable filter =
                () ->
                        table.getItems()
                                .setAll(
                                        quotes.stream()
                                                .filter(
                                                        q ->
                                                                (status.getValue().equals("Todos")
                                                                                || q.getStatus()
                                                                                        .equals(
                                                                                                status
                                                                                                        .getValue()))
                                                                        && (q.getNumero()
                                                                                        + " "
                                                                                        + Optional
                                                                                                .ofNullable(
                                                                                                        clients
                                                                                                                .get(
                                                                                                                        q
                                                                                                                                .getClienteId()))
                                                                                                .map(
                                                                                                        Cliente
                                                                                                                ::getNome)
                                                                                                .orElse(
                                                                                                        ""))
                                                                                .toLowerCase(Ui.BR)
                                                                                .contains(
                                                                                        search.getText()
                                                                                                .toLowerCase(
                                                                                                        Ui
                                                                                                                .BR)))
                                                .toList());
        search.textProperty().addListener((o, a, b) -> filter.run());
        status.setOnAction(e -> filter.run());
        HBox actions =
                Ui.row(
                        search,
                        status,
                        Ui.spacer(),
                        Ui.button(
                                "Novo orçamento",
                                Feather.PLUS,
                                () -> {
                                    edit(new Orcamento());
                                    window.refresh();
                                },
                                "primary"));
        HBox tools =
                Ui.row(
                        Ui.button(
                                "Editar proposta",
                                Feather.EDIT_2,
                                () -> {
                                    edit(Ui.selected(table));
                                    window.refresh();
                                }),
                        Ui.button("Gerar PDF", Feather.DOWNLOAD, () -> export(Ui.selected(table))));
        if (window.is(Perfil.ADMINISTRADOR))
            tools.getChildren()
                    .add(
                            Ui.button(
                                    "Converter em obra",
                                    Feather.TOOL,
                                    () -> {
                                        Orcamento q = Ui.selected(table);
                                        if (!Ui.confirm(
                                                "Criar ordem de serviço?",
                                                "A obra será criada com os dados desta proposta. O"
                                                    + " orçamento precisa estar aprovado."))
                                            return;
                                        OrdemServico w = service.converterEmObra(q);
                                        new OperationsView(window).editWork(w);
                                        window.show("Obras e atividades");
                                    }));
        table.setOnMouseClicked(
                e -> {
                    if (e.getClickCount() == 2)
                        Ui.run(
                                () -> {
                                    edit(Ui.selected(table));
                                    window.refresh();
                                });
                });
        return Ui.page(
                "Orçamentos",
                "Propostas profissionais, do primeiro contato à aprovação.",
                actions,
                Ui.card(tools, table),
                Ui.label(
                        "O PDF segue o modelo da Fossas Ecológicas, com dados do cliente, tabela de"
                            + " itens e condições comerciais.",
                        "hint"));
    }

    // O orçamento guarda a descrição e o preço escolhidos, mesmo se o catálogo mudar.
    public void edit(Orcamento q) {
        List<Cliente> clients = service.listar(Cliente.class);
        List<Produto> products = service.listar(Produto.class);
        if (clients.isEmpty() || products.isEmpty()) {
            Ui.details(
                    "Prepare seu primeiro orçamento",
                    Ui.empty(
                            "Faltam dados para a proposta",
                            "Cadastre pelo menos um cliente e um item no estoque antes de criar o"
                                + " orçamento.",
                            null));
            return;
        }
        Empresa company = service.empresa();
        TextField number =
                Ui.text(
                        q.getNumero().isBlank()
                                ? "ORC-"
                                        + LocalDate.now().getYear()
                                        + "-"
                                        + String.format(
                                                "%04d", service.listar(Orcamento.class).size() + 1)
                                : q.getNumero());
        ComboBox<Cliente> client =
                Ui.combo(
                        clients,
                        clients.stream()
                                .filter(c -> c.getId().equals(q.getClienteId()))
                                .findFirst()
                                .orElse(null),
                        Cliente::getNome);
        client.setDisable(
                service.listar(OrdemServico.class).stream()
                        .anyMatch(w -> w.getOrcamentoId().equals(q.getId())));
        DatePicker validity = new DatePicker(q.getValidade()), issued = new DatePicker(q.getData());
        ComboBox<String> status =
                Ui.combo(
                        q.getStatus(),
                        "Rascunho",
                        "Enviado",
                        "Aprovado",
                        "Concluído",
                        "Com problema");
        TextField discount = Ui.text(q.getDescontoPercentual().toPlainString().replace('.', ','));
        TextArea
                payment =
                        Ui.area(
                                q.getPagamento().isBlank()
                                        ? company.getPagamento()
                                        : q.getPagamento()),
                notes =
                        Ui.area(
                                q.getObservacoes().isBlank()
                                        ? company.getObservacoes()
                                        : q.getObservacoes());
        TextField freight = Ui.text(q.getFrete()),
                delivery = Ui.text(q.getPrazoEntrega()),
                responsible = Ui.text(q.getResponsavel());
        ObservableList<ItemOrcamento> items = FXCollections.observableArrayList(q.getItens());
        TableView<ItemOrcamento> table = Ui.table(items);
        table.setItems(items);
        table.setPrefHeight(250);
        Ui.column(table, "Item / serviço", 230, ItemOrcamento::getNome);
        Ui.column(table, "Qtd.", 55, i -> "" + i.getQuantidade());
        Ui.column(table, "Unitário", 100, i -> Ui.money(i.getValorUnitario()));
        Ui.column(table, "Total", 110, i -> Ui.money(i.calcularTotal()));
        Label subtotal = Ui.label("", "total-line"),
                discountValue = Ui.label("", "total-line"),
                total = Ui.label("", "quote-total");
        Runnable recalculate =
                () -> {
                    try {
                        Orcamento temp = new Orcamento();
                        temp.setItens(new ArrayList<>(items));
                        temp.setDescontoPercentual(Ui.decimal(discount.getText()));
                        subtotal.setText("Subtotal    " + Ui.money(temp.calcularSubtotal()));
                        discountValue.setText("Desconto    − " + Ui.money(temp.calcularDesconto()));
                        total.setText("Total da proposta    " + Ui.money(temp.calcularTotal()));
                    } catch (Exception e) {
                        total.setText("Confira o desconto informado");
                    }
                };
        items.addListener(
                (javafx.collections.ListChangeListener<ItemOrcamento>) c -> recalculate.run());
        discount.textProperty().addListener((o, a, b) -> recalculate.run());
        ComboBox<Produto> product = Ui.combo(products, null, Produto::getNome);
        HBox.setHgrow(product, Priority.ALWAYS);
        Button add =
                Ui.button(
                        "Adicionar",
                        Feather.PLUS,
                        () -> {
                            Produto p = Ui.require(product, "um equipamento");
                            ItemOrcamento i = new ItemOrcamento();
                            i.setProdutoId(p.getId());
                            i.setNome(p.getNome());
                            i.setDescricao(p.getDescricao());
                            i.setModelo(p.getCapacidade());
                            i.setQuantidade(1);
                            i.setValorUnitario(p.getPreco());
                            editItem(i, () -> items.add(i));
                            product.setValue(null);
                        });
        Button change =
                Ui.button(
                        "Editar item",
                        Feather.EDIT_2,
                        () -> {
                            editItem(Ui.selected(table), () -> {});
                            table.refresh();
                            recalculate.run();
                        });
        Button remove =
                Ui.button(
                        "Remover item",
                        Feather.TRASH_2,
                        () -> items.remove(Ui.selected(table)),
                        "danger-subtle");
        table.setOnMouseClicked(
                e -> {
                    if (e.getClickCount() == 2)
                        Ui.run(
                                () -> {
                                    editItem(Ui.selected(table), () -> {});
                                    table.refresh();
                                    recalculate.run();
                                });
                });
        Ui.Form f = new Ui.Form();
        f.field("Número da proposta *", number);
        f.field("Cliente *", client);
        f.field("Emissão", issued);
        f.field("Válido até", validity);
        f.field("Situação", status);
        f.field("Desconto geral (%)", discount);
        f.full(
                "Equipamentos e serviços",
                new VBox(
                        12,
                        Ui.row(product, add),
                        table,
                        Ui.row(change, remove),
                        Ui.card(subtotal, discountValue, total)));
        f.field("Frete", freight);
        f.field("Prazo de entrega", delivery);
        f.full("Responsável pela obra", responsible);
        f.full("Condições de pagamento *", payment);
        f.full("Observações", notes);
        recalculate.run();
        Ui.edit(
                q.getVersao() == 0 ? "Novo orçamento" : "Editar orçamento",
                f,
                () -> {
                    q.setNumero(Ui.required(number, "o número da proposta"));
                    q.setClienteId(Ui.require(client, "o cliente").getId());
                    q.setData(issued.getValue());
                    q.setValidade(validity.getValue());
                    q.setStatus(status.getValue());
                    q.setItens(new ArrayList<>(items));
                    q.setDescontoPercentual(Ui.decimal(discount.getText()));
                    q.setPagamento(Ui.required(payment, "as condições de pagamento"));
                    q.setObservacoes(notes.getText());
                    q.setFrete(freight.getText());
                    q.setPrazoEntrega(delivery.getText());
                    q.setResponsavel(responsible.getText());
                    service.salvar(q);
                });
    }

    private void editItem(ItemOrcamento item, Runnable after) {
        TextField name = Ui.text(item.getNome()),
                qty = Ui.text("" + item.getQuantidade()),
                price = Ui.text(item.getValorUnitario().toPlainString().replace('.', ',')),
                model = Ui.text(item.getModelo()),
                location = Ui.text(item.getLocal());
        TextArea desc = Ui.area(item.getDescricao());
        Ui.Form f = new Ui.Form();
        f.full("Nome na proposta *", name);
        f.full("Descrição padrão", desc);
        f.field("Quantidade *", qty);
        f.field("Valor unitário (R$) *", price);
        f.field("Modelo / capacidade", model);
        f.field("Local de instalação", location);
        Ui.edit(
                "Item do orçamento",
                f,
                () -> {
                    int n = Ui.integer(qty);
                    BigDecimal unit = Ui.decimal(price.getText());
                    if (n <= 0 || unit.signum() < 0)
                        throw new IllegalArgumentException(
                                "A quantidade deve ser positiva e o preço não pode ser negativo.");
                    item.setNome(Ui.required(name, "o nome"));
                    item.setDescricao(desc.getText());
                    item.setQuantidade(n);
                    item.setValorUnitario(unit);
                    item.setModelo(model.getText());
                    item.setLocal(location.getText());
                    after.run();
                });
    }

    public void export(Orcamento q) {
        Cliente client = clients().get(q.getClienteId());
        if (client == null)
            throw new IllegalStateException("O cliente desta proposta não foi encontrado.");
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Salvar orçamento em PDF");
        chooser.getExtensionFilters()
                .add(new FileChooser.ExtensionFilter("Documento PDF", "*.pdf"));
        chooser.setInitialFileName(q.getNumero().replaceAll("[^A-Za-z0-9_-]", "_") + ".pdf");
        java.io.File output = chooser.showSaveDialog(Ui.owner);
        if (output == null) return;
        Path dest = output.toPath();
        if (!dest.getFileName().toString().toLowerCase().endsWith(".pdf"))
            dest = Path.of(dest + ".pdf");
        try {
            new OrcamentoPdfService().gerar(q, client, service.empresa(), dest);
            Ui.notification.accept("PDF salvo em " + dest.getFileName());
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dest.toFile());
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Não foi possível gerar ou abrir o PDF: " + e.getMessage(), e);
        }
    }
}
