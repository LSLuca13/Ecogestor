package br.com.ecogestor.ui;

import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Window;
import javafx.util.Duration;
import javafx.util.StringConverter;

import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;

public final class Ui {
    public static final Locale BR = Locale.forLanguageTag("pt-BR");
    public static Window owner;
    public static Consumer<String> notification = s -> {};
    public static boolean animations = true;

    private Ui() {}

    public static Label label(String text, String style) {
        Label l = new Label(text);
        l.getStyleClass().add(style);
        l.setWrapText(true);
        return l;
    }

    public static FontIcon icon(Feather type, int size) {
        return FontIcon.of(type, size);
    }

    public static Button button(String text, Feather icon, Runnable action, String... styles) {
        Button b = new Button(text, icon(icon, 17));
        b.getStyleClass().addAll(styles);
        b.setOnAction(e -> run(action));
        return b;
    }

    public static void run(Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            error(e);
        }
    }

    public static void error(Throwable e) {
        Alert a =
                new Alert(
                        Alert.AlertType.ERROR,
                        e.getMessage() == null
                                ? "Não foi possível concluir esta operação."
                                : e.getMessage(),
                        ButtonType.OK);
        a.initOwner(owner);
        a.setTitle("Confira as informações");
        a.setHeaderText("Precisamos ajustar uma informação");
        style(a.getDialogPane());
        a.showAndWait();
    }

    public static boolean confirm(String title, String detail) {
        Alert a =
                new Alert(
                        Alert.AlertType.CONFIRMATION,
                        detail,
                        new ButtonType("Confirmar", ButtonBar.ButtonData.OK_DONE),
                        ButtonType.CANCEL);
        a.initOwner(owner);
        a.setTitle(title);
        a.setHeaderText(title);
        style(a.getDialogPane());
        return a.showAndWait()
                .map(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                .orElse(false);
    }

    public static void style(DialogPane pane) {
        pane.getStylesheets()
                .add(
                        Objects.requireNonNull(Ui.class.getResource("/styles/ecogestor.css"))
                                .toExternalForm());
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    public static HBox row(Node... nodes) {
        HBox h = new HBox(12, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    public static VBox box(String css, Node... nodes) {
        VBox b = new VBox(14, nodes);
        b.getStyleClass().add(css);
        return b;
    }

    public static VBox page(String title, String subtitle, Node... nodes) {
        VBox p = new VBox(23);
        p.getStyleClass().add("page");
        p.getChildren().add(new VBox(7, label(title, "page-title"), label(subtitle, "subtitle")));
        p.getChildren().addAll(nodes);
        return p;
    }

    public static ScrollPane scroll(Node child) {
        ScrollPane s = new ScrollPane(child);
        s.setFitToWidth(true);
        s.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        s.getStyleClass().add("page-scroll");
        return s;
    }

    public static Node logo(double width) {
        var resource = Ui.class.getResource("/images/brand-company.png");
        if (resource != null) {
            ImageView i = new ImageView(new Image(resource.toExternalForm()));
            i.setFitWidth(width);
            i.setPreserveRatio(true);
            return i;
        }
        return label("FOSSAS\nECOLÓGICAS", "brand-fallback");
    }

    public static String money(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(BR).format(value == null ? BigDecimal.ZERO : value);
    }

    public static String date(LocalDate d) {
        return d == null ? "—" : d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    public static String dateShort(LocalDate d) {
        return d == null ? "Sem previsão" : d.format(DateTimeFormatter.ofPattern("dd MMM", BR));
    }

    public static BigDecimal decimal(String value) {
        String s = value.trim().replace("R$", "").replace(" ", "");
        // O ponto separa milhares no formato brasileiro; a vírgula separa centavos.
        if (s.matches("-?\\d{1,3}(\\.\\d{3})+(,\\d{1,2})?"))
            s = s.replace(".", "").replace(',', '.');
        else if (s.matches("-?\\d+(,\\d{1,2})?")) s = s.replace(',', '.');
        else if (!s.matches("-?\\d+\\.\\d{1,2}"))
            throw new IllegalArgumentException(
                    "Use o formato 2.500,00, com até duas casas decimais.");
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe um valor numérico válido, como 2.500,00.");
        }
    }

    public static int integer(TextField f) {
        try {
            return Integer.parseInt(f.getText().trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Informe uma quantidade inteira válida.");
        }
    }

    public static TextField text(String value) {
        TextField f = new TextField(value == null ? "" : value);
        f.setMaxWidth(Double.MAX_VALUE);
        return f;
    }

    public static TextArea area(String value) {
        TextArea a = new TextArea(value == null ? "" : value);
        a.setPrefRowCount(3);
        a.setWrapText(true);
        return a;
    }

    public static <T> ComboBox<T> combo(
            Collection<T> items, T selected, Function<T, String> display) {
        ComboBox<T> c = new ComboBox<>(FXCollections.observableArrayList(items));
        c.setMaxWidth(Double.MAX_VALUE);
        c.setConverter(
                new StringConverter<>() {
                    public String toString(T t) {
                        return t == null ? "Selecione..." : display.apply(t);
                    }

                    public T fromString(String s) {
                        return null;
                    }
                });
        c.setValue(selected);
        return c;
    }

    public static ComboBox<String> combo(String value, String... values) {
        return combo(Arrays.asList(values), value, s -> s);
    }

    public static <T> T require(ComboBox<T> combo, String label) {
        if (combo.getValue() == null)
            throw new IllegalArgumentException("Selecione " + label + ".");
        return combo.getValue();
    }

    public static String required(TextInputControl field, String label) {
        String s = field.getText().trim();
        if (s.isEmpty()) throw new IllegalArgumentException("Preencha " + label + ".");
        return s;
    }

    public static Label badge(String status) {
        Label b = new Label(status);
        b.getStyleClass().add("badge");
        String s = status.toLowerCase(BR);
        b.getStyleClass()
                .add(
                        s.contains("problema") || s.contains("falha") || s.contains("baixo")
                                ? "badge-danger"
                                : s.contains("conclu") || s.contains("aprov") || s.equals("ativo")
                                        ? "badge-success"
                                        : s.contains("andamento")
                                                        || s.contains("enviado")
                                                        || s.contains("produção")
                                                ? "badge-info"
                                                : "badge-neutral");
        return b;
    }

    public static <T> TableView<T> table(List<T> items) {
        TableView<T> t = new TableView<>(FXCollections.observableArrayList(items));
        t.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        t.setPrefHeight(395);
        t.setMinHeight(220);
        t.setPlaceholder(
                new VBox(
                        8,
                        label("Nenhum registro encontrado", "empty-title"),
                        label("Cadastre o primeiro item ou ajuste a busca.", "subtitle")) {
                    {
                        setAlignment(Pos.CENTER);
                    }
                });
        return t;
    }

    public static <T> void column(
            TableView<T> table, String title, double width, Function<T, String> value) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setPrefWidth(width);
        c.setCellValueFactory(d -> new ReadOnlyStringWrapper(value.apply(d.getValue())));
        table.getColumns().add(c);
    }

    public static <T> void statusColumn(
            TableView<T> table, String title, Function<T, String> value) {
        TableColumn<T, String> c = new TableColumn<>(title);
        c.setPrefWidth(145);
        c.setCellValueFactory(d -> new ReadOnlyStringWrapper(value.apply(d.getValue())));
        c.setCellFactory(
                col ->
                        new TableCell<>() {
                            @Override
                            protected void updateItem(String v, boolean empty) {
                                super.updateItem(v, empty);
                                setText(null);
                                setGraphic(empty || v == null ? null : badge(v));
                            }
                        });
        table.getColumns().add(c);
    }

    public static <T> T selected(TableView<T> table) {
        T t = table.getSelectionModel().getSelectedItem();
        if (t == null)
            throw new IllegalArgumentException("Selecione um registro na lista primeiro.");
        return t;
    }

    public static <T> TextField search(
            TableView<T> table, List<T> all, Function<T, String> searchable) {
        TextField f = text("");
        f.setPromptText("Buscar por nome, descrição ou referência...");
        f.setPrefWidth(350);
        f.textProperty()
                .addListener(
                        (o, a, b) ->
                                table.getItems()
                                        .setAll(
                                                all.stream()
                                                        .filter(
                                                                x ->
                                                                        searchable
                                                                                .apply(x)
                                                                                .toLowerCase(BR)
                                                                                .contains(
                                                                                        b
                                                                                                .toLowerCase(
                                                                                                        BR)))
                                                        .toList()));
        return f;
    }

    public static VBox card(Node... children) {
        VBox v = box("card", children);
        return v;
    }

    public static Node empty(String title, String body, Button action) {
        VBox v =
                box(
                        "empty-state",
                        icon(Feather.INBOX, 36),
                        label(title, "empty-title"),
                        label(body, "subtitle"));
        v.setAlignment(Pos.CENTER);
        if (action != null) v.getChildren().add(action);
        return v;
    }

    // Valida o formulário antes de fechar a janela de edição.
    public static void edit(String title, Node content, Runnable save) {
        Dialog<Void> d = new Dialog<>();
        d.initOwner(owner);
        d.setTitle(title);
        d.setHeaderText(title);
        d.setResizable(true);
        ButtonType ok = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        d.getDialogPane().getButtonTypes().addAll(ok, ButtonType.CANCEL);
        ScrollPane scroll = scroll(content);
        scroll.setPrefViewportHeight(490);
        scroll.setPrefViewportWidth(680);
        d.getDialogPane().setContent(scroll);
        style(d.getDialogPane());
        Button button = (Button) d.getDialogPane().lookupButton(ok);
        button.getStyleClass().add("primary");
        button.addEventFilter(
                javafx.event.ActionEvent.ACTION,
                e -> {
                    try {
                        save.run();
                        notification.accept("Registro salvo com sucesso.");
                    } catch (Exception ex) {
                        e.consume();
                        error(ex);
                    }
                });
        d.showAndWait();
    }

    public static void details(String title, Node content) {
        Dialog<Void> d = new Dialog<>();
        d.initOwner(owner);
        d.setTitle(title);
        d.setHeaderText(title);
        d.setResizable(true);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        ScrollPane s = scroll(content);
        s.setPrefViewportWidth(800);
        s.setPrefViewportHeight(540);
        d.getDialogPane().setContent(s);
        style(d.getDialogPane());
        d.showAndWait();
    }

    public static void animate(Node node) {
        if (!animations) return;
        FadeTransition fade = new FadeTransition(Duration.millis(210), node);
        fade.setFromValue(.1);
        fade.setToValue(1);
        fade.play();
        TranslateTransition move = new TranslateTransition(Duration.millis(210), node);
        move.setFromY(7);
        move.setToY(0);
        move.play();
    }

    public static final class Form extends GridPane {
        private int next;

        public Form() {
            setHgap(18);
            setVgap(18);
            setPadding(new Insets(8, 4, 15, 4));
            ColumnConstraints a = new ColumnConstraints();
            a.setPercentWidth(50);
            ColumnConstraints b = new ColumnConstraints();
            b.setPercentWidth(50);
            getColumnConstraints().addAll(a, b);
        }

        public void field(String label, Node control) {
            VBox v = new VBox(7, Ui.label(label, "field-label"), control);
            add(v, next % 2, next / 2);
            GridPane.setHgrow(v, Priority.ALWAYS);
            next++;
        }

        public void full(String label, Node control) {
            if (next % 2 != 0) next++;
            VBox v =
                    label.isEmpty()
                            ? new VBox(control)
                            : new VBox(7, Ui.label(label, "field-label"), control);
            add(v, 0, next / 2, 2, 1);
            next += 2;
        }
    }
}
