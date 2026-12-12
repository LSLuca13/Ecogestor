package br.com.ecogestor.ui;

import br.com.ecogestor.service.EcoService;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import org.kordamp.ikonli.feather.Feather;

import java.awt.Desktop;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class PhotoPicker extends VBox {
    private final EcoService service;
    private final List<String> saved;
    private final List<Path> pending = new ArrayList<>();
    private final FlowPane list = new FlowPane(9, 9);

    public PhotoPicker(EcoService service, List<String> existing) {
        super(12);
        this.service = service;
        saved = new ArrayList<>(existing);
        getStyleClass().add("photo-picker");
        Button add =
                Ui.button(
                        "Adicionar fotos",
                        Feather.CAMERA,
                        () -> {
                            FileChooser f = new FileChooser();
                            f.setTitle("Selecionar fotos do registro");
                            f.getExtensionFilters()
                                    .add(
                                            new FileChooser.ExtensionFilter(
                                                    "Fotos JPG, PNG ou WebP",
                                                    "*.jpg",
                                                    "*.jpeg",
                                                    "*.png",
                                                    "*.webp"));
                            List<File> selected = f.showOpenMultipleDialog(Ui.owner);
                            if (selected != null) {
                                for (File file : selected) {
                                    if (file.length() > 8 * 1024 * 1024)
                                        throw new IllegalArgumentException(
                                                "Cada foto deve ter até 8 MB.");
                                    if (!pending.contains(file.toPath()))
                                        pending.add(file.toPath());
                                }
                                render();
                            }
                        });
        getChildren()
                .addAll(
                        Ui.row(
                                Ui.icon(Feather.IMAGE, 20),
                                Ui.label("Registre cada etapa com imagens.", "subtitle"),
                                Ui.spacer(),
                                add),
                        Ui.label(
                                "JPG, PNG ou WebP · até 8 MB por foto. As imagens são copiadas para"
                                    + " a pasta do sistema.",
                                "hint"),
                        list);
        render();
    }

    private void render() {
        list.getChildren().clear();
        for (String file : saved) list.getChildren().add(Ui.label("✓ Foto salva", "photo-chip"));
        for (Path path : pending) {
            Button remove =
                    Ui.button(
                            path.getFileName().toString(),
                            Feather.X,
                            () -> {
                                pending.remove(path);
                                render();
                            },
                            "photo-chip");
            list.getChildren().add(remove);
        }
    }

    // Copia as imagens selecionadas quando o registro é confirmado.
    public List<String> savePhotos() {
        for (Path p : new ArrayList<>(pending)) {
            saved.add(service.importarFoto(p).toString().replace('\\', '/'));
            pending.remove(p);
        }
        return new ArrayList<>(saved);
    }

    public static Node gallery(EcoService service, List<String> photos) {
        FlowPane pane = new FlowPane(12, 12);
        for (String relative : photos) {
            Path path = service.diretorioDados().resolve(relative).normalize();
            if (!path.startsWith(service.diretorioDados().toAbsolutePath().normalize())) continue;
            Button open = new Button();
            open.getStyleClass().add("photo-thumbnail");
            if (Files.exists(path) && !relative.toLowerCase().endsWith(".webp")) {
                Image image = new Image(path.toUri().toString(), 145, 105, true, true, true);
                ImageView iv = new ImageView(image);
                iv.setFitWidth(145);
                iv.setFitHeight(105);
                iv.setPreserveRatio(true);
                open.setGraphic(iv);
            } else open.setGraphic(Ui.icon(Feather.IMAGE, 32));
            open.setTooltip(new Tooltip("Abrir foto"));
            open.setOnAction(
                    e ->
                            Ui.run(
                                    () -> {
                                        try {
                                            Desktop.getDesktop().open(path.toFile());
                                        } catch (Exception ex) {
                                            throw new IllegalStateException(
                                                    "Não foi possível abrir esta foto.", ex);
                                        }
                                    }));
            pane.getChildren().add(open);
        }
        return pane;
    }
}
