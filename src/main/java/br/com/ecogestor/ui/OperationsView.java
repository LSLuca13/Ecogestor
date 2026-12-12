package br.com.ecogestor.ui;

import br.com.ecogestor.model.*;
import br.com.ecogestor.service.EcoService;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import org.kordamp.ikonli.feather.Feather;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class OperationsView {
    private final MainWindow window;
    private final EcoService service;

    public OperationsView(MainWindow window) {
        this.window = window;
        service = window.service();
    }

    private String clientName(String id) {
        return service.listar(Cliente.class).stream()
                .filter(c -> c.getId().equals(id))
                .map(Cliente::getNome)
                .findFirst()
                .orElse("Cliente");
    }

    public Node works() {
        List<OrdemServico> works = service.listar(OrdemServico.class);
        TextField search = Ui.text("");
        search.setPromptText("Buscar obra, endereço ou cliente...");
        search.setPrefWidth(340);
        ComboBox<String> status =
                Ui.combo("Todas", "Todas", "Início", "Em andamento", "Concluído", "Com problema");
        FlowPane cards = new FlowPane(18, 18);
        Map<String, String> clients = new HashMap<>();
        service.listar(Cliente.class).forEach(c -> clients.put(c.getId(), c.getNome()));
        Runnable filter =
                () -> {
                    cards.getChildren().clear();
                    works.stream()
                            .filter(
                                    w ->
                                            (status.getValue().equals("Todas")
                                                            || w.getStatus()
                                                                    .equals(status.getValue()))
                                                    && (w.getTitulo()
                                                                    + " "
                                                                    + w.getEndereco()
                                                                    + " "
                                                                    + clients.getOrDefault(
                                                                            w.getClienteId(), ""))
                                                            .toLowerCase(Ui.BR)
                                                            .contains(
                                                                    search.getText()
                                                                            .toLowerCase(Ui.BR)))
                            .forEach(w -> cards.getChildren().add(workCard(w)));
                    if (cards.getChildren().isEmpty())
                        cards.getChildren()
                                .add(
                                        Ui.empty(
                                                "Nenhuma obra por aqui",
                                                "As instalações e manutenções da equipe aparecerão"
                                                    + " neste espaço.",
                                                null));
                };
        search.textProperty().addListener((o, a, b) -> filter.run());
        status.setOnAction(e -> filter.run());
        filter.run();
        HBox actions = Ui.row(search, status, Ui.spacer());
        if (window.is(Perfil.ADMINISTRADOR))
            actions.getChildren()
                    .add(
                            Ui.button(
                                    "Nova obra",
                                    Feather.PLUS,
                                    () -> {
                                        editWork(new OrdemServico());
                                        window.refresh();
                                    },
                                    "primary"));
        return Ui.page(
                "Obras e atividades",
                "Cada etapa da entrega, com fotos, responsáveis e histórico.",
                actions,
                cards);
    }

    public Node workCard(OrdemServico w) {
        ProgressBar bar = new ProgressBar(w.getProgresso() / 100.0);
        bar.setMaxWidth(Double.MAX_VALUE);
        VBox c =
                Ui.card(
                        Ui.row(Ui.icon(Feather.TOOL, 21), Ui.spacer(), Ui.badge(w.getStatus())),
                        Ui.label(clientName(w.getClienteId()).toUpperCase(Ui.BR), "eyebrow"),
                        Ui.label(w.getTitulo(), "work-title"),
                        Ui.label(w.getEndereco(), "muted"),
                        Ui.row(
                                Ui.label("Progresso da obra", "muted"),
                                Ui.spacer(),
                                Ui.label(w.getProgresso() + "%", "body-strong")),
                        bar,
                        Ui.row(
                                Ui.label(w.getTipo(), "muted"),
                                Ui.spacer(),
                                Ui.icon(Feather.CALENDAR, 14),
                                Ui.label(Ui.dateShort(w.getPrevisao()), "muted")),
                        Ui.button(
                                "Acompanhar obra",
                                Feather.ARROW_UP_RIGHT,
                                () -> workDetails(w),
                                "subtle"));
        c.setPrefWidth(305);
        c.setMinWidth(280);
        c.getStyleClass().add("work-card");
        return c;
    }

    public void editWork(OrdemServico w) {
        List<Cliente> clients = service.listar(Cliente.class);
        List<Funcionario> people =
                service.listar(Funcionario.class).stream()
                        .filter(
                                m ->
                                        m.isAtivo()
                                                && (m.getPerfil() == Perfil.OBRAS
                                                        || m.getPerfil() == Perfil.ADMINISTRADOR))
                        .toList();
        if (clients.isEmpty()) {
            Ui.details(
                    "Cadastre um cliente",
                    Ui.empty(
                            "A obra precisa de um cliente",
                            "Cadastre o cliente na área Clientes e depois abra a ordem de serviço.",
                            null));
            return;
        }
        TextField title = Ui.text(w.getTitulo()),
                address = Ui.text(w.getEndereco()),
                progress = Ui.text("" + w.getProgresso());
        TextArea description = Ui.area(w.getDescricao());
        ComboBox<Cliente> client =
                Ui.combo(
                        clients,
                        clients.stream()
                                .filter(c -> c.getId().equals(w.getClienteId()))
                                .findFirst()
                                .orElse(null),
                        Cliente::getNome);
        ComboBox<Funcionario> person =
                Ui.combo(
                        people,
                        people.stream()
                                .filter(m -> m.getId().equals(w.getResponsavelId()))
                                .findFirst()
                                .orElse(null),
                        Funcionario::getNome);
        ComboBox<String>
                status =
                        Ui.combo(
                                w.getStatus(),
                                "Início",
                                "Em andamento",
                                "Concluído",
                                "Com problema"),
                type = Ui.combo(w.getTipo(), "Instalação", "Manutenção");
        DatePicker start = new DatePicker(w.getInicio()), due = new DatePicker(w.getPrevisao());
        client.setOnAction(
                e -> {
                    if (address.getText().isBlank() && client.getValue() != null)
                        address.setText(client.getValue().getEndereco());
                });
        Ui.Form f = new Ui.Form();
        f.full("Título da obra *", title);
        f.field("Cliente *", client);
        f.field("Responsável *", person);
        f.full("Local / endereço *", address);
        f.field("Tipo de serviço", type);
        f.field("Situação", status);
        f.field("Início", start);
        f.field("Previsão de conclusão", due);
        f.field("Progresso (%)", progress);
        f.full("Descrição da atividade *", description);
        f.full(
                "",
                Ui.label(
                        "Depois de salvar, use Registrar atualização para adicionar fotos e contar"
                            + " como a tarefa está andando.",
                        "hint"));
        Ui.edit(
                w.getVersao() == 0 ? "Nova obra ou manutenção" : "Editar obra",
                f,
                () -> {
                    w.setTitulo(Ui.required(title, "o título"));
                    w.setClienteId(Ui.require(client, "o cliente").getId());
                    w.setResponsavelId(Ui.require(person, "o responsável").getId());
                    w.setEndereco(Ui.required(address, "o endereço"));
                    w.setTipo(type.getValue());
                    w.setStatus(status.getValue());
                    w.setInicio(start.getValue());
                    w.setPrevisao(due.getValue());
                    w.setProgresso(Ui.integer(progress));
                    w.setDescricao(Ui.required(description, "a descrição"));
                    service.salvar(w);
                });
    }

    public void workDetails(OrdemServico original) {
        VBox body = new VBox(20);
        Runnable populate =
                new Runnable() {
                    public void run() {
                        OrdemServico w =
                                service.listar(OrdemServico.class).stream()
                                        .filter(v -> v.getId().equals(original.getId()))
                                        .findFirst()
                                        .orElseThrow(
                                                () ->
                                                        new IllegalStateException(
                                                                "A obra não está mais"
                                                                    + " disponível."));
                        body.getChildren().clear();
                        ProgressBar progress = new ProgressBar(w.getProgresso() / 100.0);
                        progress.setMaxWidth(Double.MAX_VALUE);
                        body.getChildren()
                                .addAll(
                                        Ui.row(
                                                Ui.badge(w.getStatus()),
                                                Ui.spacer(),
                                                Ui.label(
                                                        w.getProgresso() + "% concluído",
                                                        "body-strong")),
                                        progress,
                                        Ui.label(w.getDescricao(), "body"),
                                        Ui.card(
                                                Ui.label(
                                                        clientName(w.getClienteId()),
                                                        "section-title"),
                                                Ui.label(w.getEndereco(), "subtitle"),
                                                Ui.label(
                                                        "Início: "
                                                                + Ui.date(w.getInicio())
                                                                + "    Previsão: "
                                                                + Ui.date(w.getPrevisao()),
                                                        "muted")));
                        HBox actions = Ui.row();
                        if (window.is(Perfil.ADMINISTRADOR, Perfil.OBRAS))
                            actions.getChildren()
                                    .add(
                                            Ui.button(
                                                    "Registrar atualização",
                                                    Feather.CAMERA,
                                                    () -> {
                                                        log(w);
                                                        run();
                                                    },
                                                    "primary"));
                        if (window.is(Perfil.ADMINISTRADOR))
                            actions.getChildren()
                                    .add(
                                            Ui.button(
                                                    "Editar obra",
                                                    Feather.EDIT_2,
                                                    () -> {
                                                        editWork(w);
                                                        run();
                                                    }));
                        body.getChildren()
                                .addAll(actions, Ui.label("Diário da obra", "section-title"));
                        List<AtualizacaoObra> logs = new ArrayList<>(w.getAtualizacoes());
                        Collections.reverse(logs);
                        if (logs.isEmpty())
                            body.getChildren()
                                    .add(
                                            Ui.label(
                                                    "As descrições, fotos e ocorrências serão"
                                                        + " registradas aqui.",
                                                    "subtitle"));
                        for (AtualizacaoObra l : logs)
                            body.getChildren()
                                    .add(
                                            Ui.card(
                                                    Ui.row(
                                                            Ui.label(
                                                                    l.getData()
                                                                            .format(
                                                                                    DateTimeFormatter
                                                                                            .ofPattern(
                                                                                                    "dd/MM/yyyy"
                                                                                                        + " HH:mm")),
                                                                    "body-strong"),
                                                            Ui.spacer(),
                                                            Ui.badge(l.getEtapa())),
                                                    Ui.label(l.getDescricao(), "body"),
                                                    PhotoPicker.gallery(service, l.getFotos())));
                    }
                };
        populate.run();
        Ui.details(original.getTitulo(), body);
        window.refresh();
    }

    // Cada atualização fica no histórico, mantendo o que a equipe já registrou.
    private void log(OrdemServico w) {
        ComboBox<String> status =
                Ui.combo(w.getStatus(), "Início", "Em andamento", "Concluído", "Com problema");
        Slider progress = new Slider(0, 100, w.getProgresso());
        progress.setShowTickLabels(true);
        progress.setMajorTickUnit(25);
        progress.setMinorTickCount(4);
        progress.setBlockIncrement(5);
        Label amount = Ui.label(w.getProgresso() + "%", "body-strong");
        progress.valueProperty()
                .addListener((o, a, b) -> amount.setText(Math.round(b.doubleValue()) + "%"));
        TextArea description = Ui.area("");
        PhotoPicker photos = new PhotoPicker(service, List.of());
        Ui.Form f = new Ui.Form();
        f.full("Obra", Ui.label(w.getTitulo(), "section-title"));
        f.field("Etapa atual", status);
        f.field("Progresso", Ui.row(progress, amount));
        f.full("O que foi feito? Há algum problema? *", description);
        f.full("Fotos", photos);
        Ui.edit(
                "Registrar atualização",
                f,
                () -> {
                    String desc = Ui.required(description, "a descrição");
                    AtualizacaoObra update = new AtualizacaoObra();
                    update.setAutorId(service.usuarioAtual().getId());
                    update.setData(LocalDateTime.now());
                    update.setEtapa(status.getValue());
                    update.setDescricao(desc);
                    update.setFotos(photos.savePhotos());
                    List<AtualizacaoObra> updates = new ArrayList<>(w.getAtualizacoes());
                    updates.add(update);
                    OrdemServico draft = copyWork(w);
                    draft.setAtualizacoes(updates);
                    draft.setStatus(status.getValue());
                    draft.setProgresso(
                            status.getValue().equals("Concluído")
                                    ? 100
                                    : (int) Math.round(progress.getValue()));
                    service.salvar(draft);
                });
    }

    private OrdemServico copyWork(OrdemServico original) {
        OrdemServico copy = new OrdemServico();
        copy.setId(original.getId());
        copy.setVersao(original.getVersao());
        copy.setTitulo(original.getTitulo());
        copy.setClienteId(original.getClienteId());
        copy.setOrcamentoId(original.getOrcamentoId());
        copy.setEndereco(original.getEndereco());
        copy.setResponsavelId(original.getResponsavelId());
        copy.setStatus(original.getStatus());
        copy.setTipo(original.getTipo());
        copy.setProgresso(original.getProgresso());
        copy.setInicio(original.getInicio());
        copy.setPrevisao(original.getPrevisao());
        copy.setDescricao(original.getDescricao());
        copy.setAtualizacoes(original.getAtualizacoes());
        return copy;
    }

    public Node production() {
        List<RegistroProducao> records = service.listar(RegistroProducao.class);
        Map<String, String> products = new HashMap<>();
        service.listar(Produto.class).forEach(p -> products.put(p.getId(), p.getNome()));
        TableView<RegistroProducao> table = Ui.table(records);
        Ui.column(table, "Data", 100, r -> Ui.date(r.getData()));
        Ui.column(
                table,
                "Equipamento",
                240,
                r -> products.getOrDefault(r.getProdutoId(), "Equipamento"));
        Ui.column(table, "Unidades", 90, r -> "" + r.getQuantidade());
        Ui.statusColumn(table, "Situação", RegistroProducao::getStatus);
        Ui.column(table, "Observações", 260, RegistroProducao::getDescricao);
        Ui.column(table, "Fotos", 65, r -> "" + r.getFotos().size());
        int today =
                records.stream()
                        .filter(
                                r ->
                                        r.getData().equals(LocalDate.now())
                                                && r.getStatus().equals("Concluído"))
                        .mapToInt(RegistroProducao::getQuantidade)
                        .sum();
        long faults = records.stream().filter(r -> r.getStatus().equals("Com falha")).count();
        HBox actions =
                Ui.row(
                        Ui.search(
                                table,
                                records,
                                r ->
                                        products.getOrDefault(r.getProdutoId(), "")
                                                + " "
                                                + r.getDescricao()
                                                + " "
                                                + r.getStatus()),
                        Ui.spacer(),
                        Ui.button(
                                "Ver fotos",
                                Feather.IMAGE,
                                () -> {
                                    RegistroProducao r = Ui.selected(table);
                                    Ui.details(
                                            "Fotos e observações",
                                            new VBox(
                                                    18,
                                                    Ui.badge(r.getStatus()),
                                                    Ui.label(r.getDescricao(), "body"),
                                                    PhotoPicker.gallery(service, r.getFotos())));
                                }),
                        Ui.button(
                                "Editar",
                                Feather.EDIT_2,
                                () -> {
                                    editProduction(Ui.selected(table));
                                    window.refresh();
                                }),
                        Ui.button(
                                "Registrar produção",
                                Feather.PLUS,
                                () -> {
                                    editProduction(new RegistroProducao());
                                    window.refresh();
                                },
                                "primary"));
        return Ui.page(
                "Produção",
                "Da primeira etapa ao equipamento pronto para entregar.",
                Ui.row(
                        Ui.card(
                                Ui.label("FINALIZADOS HOJE", "eyebrow"),
                                Ui.label("" + today, "metric-value"),
                                Ui.label("Equipamentos concluídos", "subtitle")),
                        Ui.card(
                                Ui.label("OCORRÊNCIAS", "eyebrow"),
                                Ui.label("" + faults, "metric-value"),
                                Ui.label("Registros com falha", "subtitle"))),
                actions,
                Ui.card(table),
                Ui.label(
                        "A produção registra os lotes. Após a conferência, a entrada física é"
                            + " lançada em Estoque → Movimentar.",
                        "hint"));
    }

    private void editProduction(RegistroProducao r) {
        List<Produto> products =
                service.listar(Produto.class).stream()
                        .filter(p -> !p.getTipo().equals("Serviço"))
                        .toList();
        ComboBox<Produto> product =
                Ui.combo(
                        products,
                        products.stream()
                                .filter(p -> p.getId().equals(r.getProdutoId()))
                                .findFirst()
                                .orElse(null),
                        Produto::getNome);
        TextField qty = Ui.text("" + r.getQuantidade());
        DatePicker date = new DatePicker(r.getData());
        ComboBox<String> status = Ui.combo(r.getStatus(), "Concluído", "Em produção", "Com falha");
        TextArea desc = Ui.area(r.getDescricao());
        PhotoPicker photos = new PhotoPicker(service, r.getFotos());
        Ui.Form f = new Ui.Form();
        f.full("Equipamento *", product);
        f.field("Quantidade *", qty);
        f.field("Data", date);
        f.full("Situação", status);
        f.full("Descrição / falhas encontradas *", desc);
        f.full("Fotos do lote", photos);
        Ui.edit(
                r.getVersao() == 0 ? "Registrar produção" : "Editar produção",
                f,
                () -> {
                    r.setProdutoId(Ui.require(product, "o equipamento").getId());
                    r.setQuantidade(Ui.integer(qty));
                    r.setData(date.getValue());
                    r.setStatus(status.getValue());
                    r.setDescricao(Ui.required(desc, "a descrição"));
                    if (r.getAutorId().isBlank()) r.setAutorId(service.usuarioAtual().getId());
                    r.setFotos(photos.savePhotos());
                    service.salvar(r);
                });
    }
}
