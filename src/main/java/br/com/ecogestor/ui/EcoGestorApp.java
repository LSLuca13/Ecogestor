package br.com.ecogestor.ui;

import atlantafx.base.theme.PrimerLight;

import br.com.ecogestor.service.EcoService;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import org.kordamp.ikonli.feather.Feather;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;

public class EcoGestorApp extends Application {
    private EcoService service;
    private Stage stage;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Ui.owner = stage;
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        stage.setTitle("EcoGestor · Fossas Ecológicas");
        stage.setMinWidth(1040);
        stage.setMinHeight(720);
        var icon = getClass().getResource("/images/brand-mark.png");
        if (icon != null) stage.getIcons().add(new Image(icon.toExternalForm()));
        try {
            service = new EcoService(dataDirectory());
            login();
            stage.show();
        } catch (Exception e) {
            Ui.error(e);
            Platform.exit();
        }
    }

    private Path dataDirectory() {
        String configured = System.getProperty("ecogestor.data");
        if (configured != null && !configured.isBlank()) return Path.of(configured);
        String executable = System.getProperty("jpackage.app-path");
        return executable == null
                ? Path.of("dados").toAbsolutePath()
                : Path.of(executable).getParent().resolve("dados");
    }

    private void scene(javafx.scene.Parent content) {
        Scene s = new Scene(content, 1340, 850);
        s.getStylesheets()
                .add(
                        Objects.requireNonNull(getClass().getResource("/styles/ecogestor.css"))
                                .toExternalForm());
        stage.setScene(s);
    }

    // O primeiro acesso cadastra o administrador, sem senha fixa no programa.
    private void login() {
        boolean first = !service.possuiUsuarios();
        VBox brand =
                new VBox(
                        22,
                        Ui.logo(165),
                        Ui.label("O cuidado começa\ncom uma boa gestão.", "login-slogan"),
                        Ui.label(
                                "Da proposta à entrega, cada etapa da sua operação em um só lugar.",
                                "login-copy"));
        brand.getStyleClass().add("login-brand");
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPrefWidth(510);
        brand.setPadding(new Insets(65));
        Label eyebrow = Ui.label("FOSSAS ECOLÓGICAS  /  ECOGESTOR", "eyebrow");
        Label title = Ui.label(first ? "Vamos começar?" : "Bem-vindo de volta.", "login-title");
        Label sub =
                Ui.label(
                        first
                                ? "Cadastre sua conta de administrador para organizar a empresa."
                                : "Entre na sua conta para acompanhar a operação.",
                        "subtitle");
        TextField name = Ui.text("");
        name.setPromptText("Seu nome completo");
        name.setId("login-nome");
        TextField email = Ui.text("");
        email.setPromptText("voce@empresa.com.br");
        email.setId("login-email");
        PasswordField password = new PasswordField();
        password.setPromptText("Mínimo de 8 caracteres");
        password.setId("login-senha");
        PasswordField repeat = new PasswordField();
        repeat.setPromptText("Repita sua senha");
        repeat.setId("login-confirmar");
        Label validation = Ui.label("", "validation");
        VBox fields = new VBox(10);
        if (first) fields.getChildren().addAll(Ui.label("Nome", "field-label"), name);
        fields.getChildren()
                .addAll(
                        Ui.label("E-mail", "field-label"),
                        email,
                        Ui.label("Senha", "field-label"),
                        password);
        if (first) fields.getChildren().addAll(Ui.label("Confirme a senha", "field-label"), repeat);
        Button enter =
                Ui.button(
                        first ? "Criar minha conta" : "Entrar no EcoGestor",
                        Feather.ARROW_RIGHT,
                        () -> {},
                        "primary",
                        "login-button");
        enter.setMaxWidth(Double.MAX_VALUE);
        enter.setDefaultButton(true);
        enter.setOnAction(
                e -> {
                    char[] secret = password.getText().toCharArray();
                    try {
                        if (first) {
                            if (!password.getText().equals(repeat.getText()))
                                throw new IllegalArgumentException(
                                        "As senhas precisam ser iguais.");
                            service.criarAdministrador(
                                    Ui.required(name, "seu nome"),
                                    Ui.required(email, "o e-mail"),
                                    secret);
                        } else service.entrar(Ui.required(email, "o e-mail"), secret);
                        password.clear();
                        repeat.clear();
                        main();
                    } catch (Exception ex) {
                        validation.setText(ex.getMessage());
                    } finally {
                        Arrays.fill(secret, '\0');
                    }
                });
        VBox form =
                new VBox(
                        23,
                        eyebrow,
                        new VBox(9, title, sub),
                        fields,
                        validation,
                        enter,
                        Ui.label(
                                "Seus dados ficam salvos neste computador.\n"
                                    + "Contas e permissões são gerenciadas pela administração.",
                                "login-footnote"));
        form.setMaxWidth(410);
        form.setAlignment(Pos.CENTER_LEFT);
        StackPane right = new StackPane(form);
        right.setPadding(new Insets(45));
        HBox.setHgrow(right, Priority.ALWAYS);
        HBox root = new HBox(brand, right);
        root.getStyleClass().add("login-root");
        scene(root);
        Ui.animate(form);
        Platform.runLater(() -> (first ? name : email).requestFocus());
    }

    private void main() {
        MainWindow window =
                new MainWindow(
                        service,
                        () -> {
                            service.sair();
                            login();
                        });
        scene(window.root());
    }

    @Override
    public void stop() {
        if (service != null) service.close();
    }
}
