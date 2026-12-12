package br.com.ecogestor.ui;

import br.com.ecogestor.model.*;
import br.com.ecogestor.service.EcoService;

import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import org.kordamp.ikonli.feather.Feather;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class MainWindow {
    private final EcoService service;
    private final Runnable logout;
    private final StackPane root = new StackPane();
    private final BorderPane shell = new BorderPane();
    private final VBox menu = new VBox(6);
    private final Label breadcrumb = Ui.label("Visão geral", "breadcrumb-current");
    private final Map<String, Button> navigation = new LinkedHashMap<>();
    private String current = "Visão geral";

    public MainWindow(EcoService service, Runnable logout) {
        this.service = service;
        this.logout = logout;
        root.getChildren().add(shell);
        root.getStyleClass().add("app-root");
        shell.setLeft(sidebar());
        BorderPane body = new BorderPane();
        body.setTop(topbar());
        shell.setCenter(body);
        Ui.notification = this::notify;
        show("Visão geral");
    }

    public StackPane root() {
        return root;
    }

    public EcoService service() {
        return service;
    }

    public void refresh() {
        show(current);
    }

    public boolean is(Perfil... profiles) {
        return Arrays.asList(profiles).contains(service.usuarioAtual().getPerfil());
    }

    public void show(String page) {
        Ui.run(
                () -> {
                    current = page;
                    breadcrumb.setText(page);
                    navigation.forEach(
                            (name, b) -> {
                                b.getStyleClass().remove("nav-active");
                                if (name.equals(page)) b.getStyleClass().add("nav-active");
                            });
                    Node view =
                            switch (page) {
                                case "Clientes" -> new DataViews(this).clients();
                                case "Estoque" -> new DataViews(this).products();
                                case "Equipe e acessos" -> new DataViews(this).members();
                                case "Configurações" -> new DataViews(this).settings();
                                case "Orçamentos" -> new QuotesView(this).view();
                                case "Obras e atividades" -> new OperationsView(this).works();
                                case "Produção" -> new OperationsView(this).production();
                                default -> dashboard();
                            };
                    ((BorderPane) shell.getCenter()).setCenter(Ui.scroll(view));
                    Ui.animate(view);
                });
    }

    private Node sidebar() {
        VBox side = new VBox(24);
        side.getStyleClass().add("sidebar");
        side.setPrefWidth(246);
        side.setMinWidth(246);
        HBox brand =
                Ui.row(
                        Ui.icon(Feather.DROPLET, 31),
                        new VBox(
                                1,
                                Ui.label("EcoGestor", "brand-name"),
                                Ui.label("FOSSAS ECOLÓGICAS", "brand-caption")));
        brand.getStyleClass().add("brand-row");
        VBox workspace =
                new VBox(
                        5,
                        Ui.label("Fossas Ecológicas", "workspace-name"),
                        Ui.label("Gestão da operação", "workspace-caption"));
        workspace.getStyleClass().add("workspace");
        nav("Visão geral", Feather.GRID);
        if (is(Perfil.ADMINISTRADOR, Perfil.OBRAS, Perfil.COMERCIAL))
            nav("Obras e atividades", Feather.TOOL);
        if (is(Perfil.ADMINISTRADOR, Perfil.PRODUCAO)) nav("Produção", Feather.ACTIVITY);
        if (is(Perfil.ADMINISTRADOR, Perfil.ESTOQUE)) nav("Estoque", Feather.PACKAGE);
        if (is(Perfil.ADMINISTRADOR, Perfil.COMERCIAL)) {
            nav("Orçamentos", Feather.FILE_TEXT);
            nav("Clientes", Feather.USERS);
        }
        if (is(Perfil.ADMINISTRADOR)) nav("Equipe e acessos", Feather.USER_CHECK);
        Region stretch = new Region();
        VBox.setVgrow(stretch, Priority.ALWAYS);
        VBox purpose =
                new VBox(
                        8,
                        Ui.icon(Feather.FEATHER, 21),
                        Ui.label("Gestão com propósito.", "purpose-title"),
                        Ui.label("Organizar o presente.\nCuidar do futuro.", "purpose-copy"));
        purpose.getStyleClass().add("purpose");
        purpose.setMinHeight(Region.USE_PREF_SIZE);
        purpose.visibleProperty().bind(root.heightProperty().greaterThanOrEqualTo(810));
        purpose.managedProperty().bind(purpose.visibleProperty());
        Button settings =
                Ui.button(
                        "Configurações",
                        Feather.SETTINGS,
                        () -> show("Configurações"),
                        "nav-button");
        settings.setMaxWidth(Double.MAX_VALUE);
        if (!is(Perfil.ADMINISTRADOR)) {
            settings.setText("Minha senha");
            settings.setOnAction(e -> new DataViews(this).password(service.usuarioAtual()));
        }
        Button out = Ui.button("Sair da conta", Feather.LOG_OUT, logout, "nav-button");
        out.setMaxWidth(Double.MAX_VALUE);
        Label avatar =
                Ui.label(service.usuarioAtual().getNome().substring(0, 1).toUpperCase(), "avatar");
        HBox user =
                Ui.row(
                        avatar,
                        new VBox(
                                3,
                                Ui.label(service.usuarioAtual().getNome(), "user-name"),
                                Ui.label(
                                        service.usuarioAtual().getPerfil().toString(),
                                        "user-role")));
        user.getStyleClass().add("sidebar-user");
        side.getChildren()
                .addAll(
                        brand,
                        workspace,
                        Ui.label("PRINCIPAL", "nav-section"),
                        menu,
                        stretch,
                        purpose,
                        new VBox(4, settings, out),
                        user);
        return side;
    }

    private void nav(String name, Feather icon) {
        Button b = Ui.button(name, icon, () -> show(name), "nav-button");
        b.setMaxWidth(Double.MAX_VALUE);
        navigation.put(name, b);
        menu.getChildren().add(b);
    }

    private Node topbar() {
        HBox h =
                Ui.row(
                        Ui.label("Meu espaço", "muted"),
                        Ui.icon(Feather.CHEVRON_RIGHT, 14),
                        breadcrumb,
                        Ui.spacer(),
                        Ui.label("●  Operação local", "connected"),
                        Ui.button("Atualizar", Feather.REFRESH_CW, this::refresh, "subtle"));
        h.getStyleClass().add("topbar");
        return h;
    }

    private Node metric(String title, String value, String note, Feather icon, String color) {
        Label symbol = Ui.label("", "metric-icon");
        symbol.setGraphic(Ui.icon(icon, 21));
        symbol.getStyleClass().add(color);
        VBox v =
                Ui.card(
                        Ui.row(Ui.label(title, "metric-label"), Ui.spacer(), symbol),
                        Ui.label(value, "metric-value"),
                        Ui.label(note, "metric-note"));
        v.getStyleClass().add("metric-card");
        HBox.setHgrow(v, Priority.ALWAYS);
        v.setMaxWidth(Double.MAX_VALUE);
        return v;
    }

    private Node dashboard() {
        List<OrdemServico> works =
                is(Perfil.ADMINISTRADOR, Perfil.OBRAS, Perfil.COMERCIAL)
                        ? service.listar(OrdemServico.class)
                        : List.of();
        List<Orcamento> quotes =
                is(Perfil.ADMINISTRADOR, Perfil.COMERCIAL)
                        ? service.listar(Orcamento.class)
                        : List.of();
        List<Produto> products =
                is(Perfil.ADMINISTRADOR, Perfil.ESTOQUE, Perfil.PRODUCAO)
                        ? service.listar(Produto.class)
                        : List.of();
        List<RegistroProducao> production =
                is(Perfil.ADMINISTRADOR, Perfil.PRODUCAO)
                        ? service.listar(RegistroProducao.class)
                        : List.of();
        long active = works.stream().filter(w -> !w.getStatus().equals("Concluído")).count();
        int produced =
                production.stream()
                        .filter(
                                p ->
                                        p.getData().equals(LocalDate.now())
                                                && p.getStatus().equals("Concluído"))
                        .mapToInt(RegistroProducao::getQuantidade)
                        .sum();
        long low =
                products.stream()
                        .filter(
                                p ->
                                        !p.getTipo().equals("Serviço")
                                                && p.getEstoque() < p.getEstoqueMinimo())
                        .count();
        BigDecimal total =
                quotes.stream()
                        .filter(q -> q.getStatus().equals("Aprovado"))
                        .map(Orcamento::calcularTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        VBox p =
                Ui.page(
                        "Bom trabalho, " + service.usuarioAtual().getNome().split(" ")[0] + ".",
                        "Uma visão clara de tudo o que acontece na sua operação.");
        HBox date =
                Ui.row(
                        Ui.label("SEU DIA, MAIS ORGANIZADO", "eyebrow"),
                        Ui.spacer(),
                        Ui.label(
                                LocalDate.now()
                                        .format(
                                                DateTimeFormatter.ofPattern(
                                                        "EEEE, dd 'de' MMMM", Ui.BR)),
                                "date-chip"));
        p.getChildren().add(0, date);
        HBox metrics = Ui.row();
        if (is(Perfil.ADMINISTRADOR, Perfil.OBRAS, Perfil.COMERCIAL))
            metrics.getChildren()
                    .add(
                            metric(
                                    "Obras em andamento",
                                    String.format("%02d", active),
                                    "Instalações e manutenções",
                                    Feather.TOOL,
                                    "green"));
        if (is(Perfil.ADMINISTRADOR, Perfil.PRODUCAO))
            metrics.getChildren()
                    .add(
                            metric(
                                    "Finalizados hoje",
                                    String.format("%02d", produced),
                                    "Equipamentos prontos",
                                    Feather.ACTIVITY,
                                    "blue"));
        if (is(Perfil.ADMINISTRADOR, Perfil.COMERCIAL))
            metrics.getChildren()
                    .add(
                            metric(
                                    "Orçamentos aprovados",
                                    Ui.money(total),
                                    "Valor das propostas aprovadas",
                                    Feather.FILE_TEXT,
                                    "gold"));
        if (is(Perfil.ADMINISTRADOR, Perfil.ESTOQUE))
            metrics.getChildren()
                    .add(
                            metric(
                                    "Atenção ao estoque",
                                    String.format("%02d", low),
                                    "Itens abaixo do mínimo",
                                    Feather.PACKAGE,
                                    "orange"));
        p.getChildren().add(metrics);
        VBox banner =
                new VBox(
                        10,
                        Ui.label("DA PRIMEIRA PROPOSTA À ÚLTIMA ENTREGA", "banner-eyebrow"),
                        Ui.label("Cada etapa importa.\nToda a equipe conectada.", "banner-title"),
                        Ui.label(
                                "Registre o que foi feito, acompanhe o que falta\n"
                                    + "e mantenha o próximo passo sempre à vista.",
                                "banner-copy"));
        String target =
                is(Perfil.OBRAS, Perfil.ADMINISTRADOR)
                        ? "Obras e atividades"
                        : is(Perfil.PRODUCAO)
                                ? "Produção"
                                : is(Perfil.ESTOQUE) ? "Estoque" : "Orçamentos";
        banner.getChildren()
                .add(
                        Ui.button(
                                "Acompanhar a operação",
                                Feather.ARROW_RIGHT,
                                () -> show(target),
                                "banner-button"));
        StackPane art = new StackPane(Ui.logo(180));
        art.getStyleClass().add("banner-art");
        art.setMinWidth(230);
        HBox hero = Ui.row(banner, Ui.spacer(), art);
        hero.getStyleClass().add("hero");
        p.getChildren().add(hero);
        if (is(Perfil.ADMINISTRADOR) && service.listar(Cliente.class).isEmpty()) {
            HBox start =
                    Ui.row(
                            Ui.icon(Feather.CHECK_CIRCLE, 24),
                            new VBox(
                                    5,
                                    Ui.label(
                                            "Seu espaço está pronto para começar.",
                                            "section-title"),
                                    Ui.label(
                                            "Cadastre a equipe, os clientes e os equipamentos para"
                                                + " preparar a primeira proposta.",
                                            "subtitle")),
                            Ui.spacer(),
                            Ui.button(
                                    "Cadastrar cliente",
                                    Feather.PLUS,
                                    () -> {
                                        new DataViews(this).editClient(new Cliente());
                                        refresh();
                                    },
                                    "primary"));
            start.getStyleClass().add("onboarding");
            p.getChildren().add(start);
        }
        if (is(Perfil.ADMINISTRADOR, Perfil.OBRAS, Perfil.COMERCIAL)) {
            p.getChildren()
                    .add(
                            Ui.row(
                                    Ui.label("Obras em foco", "section-title"),
                                    Ui.spacer(),
                                    Ui.button(
                                            "Ver todas",
                                            Feather.ARROW_UP_RIGHT,
                                            () -> show("Obras e atividades"),
                                            "subtle")));
            if (works.isEmpty())
                p.getChildren()
                        .add(
                                Ui.card(
                                        Ui.empty(
                                                "Sua próxima obra começa aqui",
                                                "As etapas, fotos e ocorrências de cada instalação"
                                                    + " aparecerão neste espaço.",
                                                null)));
            else {
                FlowPane cards = new FlowPane(16, 16);
                works.stream()
                        .filter(w -> !w.getStatus().equals("Concluído"))
                        .limit(3)
                        .forEach(
                                w -> cards.getChildren().add(new OperationsView(this).workCard(w)));
                if (cards.getChildren().isEmpty())
                    cards.getChildren()
                            .add(Ui.label("Todas as obras foram concluídas.", "subtitle"));
                p.getChildren().add(cards);
            }
        }
        HBox bottom = new HBox(20);
        if (is(Perfil.ADMINISTRADOR, Perfil.PRODUCAO)) {
            CategoryAxis x = new CategoryAxis();
            NumberAxis y = new NumberAxis();
            y.setTickLabelFormatter(
                    new javafx.util.StringConverter<Number>() {
                        public String toString(Number n) {
                            return n.intValue() == n.doubleValue()
                                    ? String.valueOf(n.intValue())
                                    : "";
                        }

                        public Number fromString(String s) {
                            return 0;
                        }
                    });
            BarChart<String, Number> chart = new BarChart<>(x, y);
            chart.setLegendVisible(false);
            chart.setAnimated(Ui.animations);
            chart.setPrefHeight(240);
            chart.setCategoryGap(25);
            XYChart.Series<String, Number> values = new XYChart.Series<>();
            for (int i = 6; i >= 0; i--) {
                LocalDate d = LocalDate.now().minusDays(i);
                int n =
                        production.stream()
                                .filter(
                                        r ->
                                                r.getData().equals(d)
                                                        && r.getStatus().equals("Concluído"))
                                .mapToInt(RegistroProducao::getQuantidade)
                                .sum();
                values.getData()
                        .add(new XYChart.Data<>(d.format(DateTimeFormatter.ofPattern("dd/MM")), n));
            }
            chart.getData().add(values);
            VBox box =
                    Ui.card(
                            Ui.label("Ritmo da produção", "section-title"),
                            Ui.label("Equipamentos finalizados nos últimos sete dias", "subtitle"),
                            chart);
            HBox.setHgrow(box, Priority.ALWAYS);
            bottom.getChildren().add(box);
        }
        if (is(Perfil.ADMINISTRADOR, Perfil.ESTOQUE)) {
            VBox alerts =
                    Ui.card(
                            Ui.row(
                                    Ui.label("Estoque em atenção", "section-title"),
                                    Ui.spacer(),
                                    Ui.icon(Feather.ALERT_TRIANGLE, 20)),
                            Ui.label("Antecipe a próxima reposição.", "subtitle"));
            alerts.setMinWidth(320);
            HBox.setHgrow(alerts, Priority.ALWAYS);
            products.stream()
                    .filter(
                            q ->
                                    !q.getTipo().equals("Serviço")
                                            && q.getEstoque() < q.getEstoqueMinimo())
                    .limit(5)
                    .forEach(
                            q ->
                                    alerts.getChildren()
                                            .add(
                                                    Ui.row(
                                                            Ui.icon(Feather.PACKAGE, 18),
                                                            new VBox(
                                                                    4,
                                                                    Ui.label(
                                                                            q.getNome(),
                                                                            "body-strong"),
                                                                    Ui.label(
                                                                            "Mínimo: "
                                                                                    + q
                                                                                            .getEstoqueMinimo()
                                                                                    + " unidades",
                                                                            "muted")),
                                                            Ui.spacer(),
                                                            Ui.badge(
                                                                    q.getEstoque()
                                                                            + " em estoque"))));
            if (low == 0)
                alerts.getChildren()
                        .add(Ui.empty("Estoque em dia", "Nenhum item abaixo do mínimo.", null));
            bottom.getChildren().add(alerts);
        }
        if (!bottom.getChildren().isEmpty()) p.getChildren().add(bottom);
        p.getChildren()
                .add(
                        Ui.row(
                                Ui.label("EcoGestor  /  Fossas Ecológicas", "footer"),
                                Ui.spacer(),
                                Ui.label("Java 21 · Edição desktop", "footer")));
        return p;
    }

    private void notify(String text) {
        Label n = Ui.label(text, "toast");
        n.setGraphic(Ui.icon(Feather.CHECK_CIRCLE, 18));
        StackPane.setAlignment(n, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(n, new Insets(24));
        root.getChildren().add(n);
        Ui.animate(n);
        PauseTransition wait = new PauseTransition(Duration.seconds(4));
        wait.setOnFinished(e -> root.getChildren().remove(n));
        wait.play();
    }
}
