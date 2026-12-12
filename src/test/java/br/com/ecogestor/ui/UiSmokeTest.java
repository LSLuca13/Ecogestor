package br.com.ecogestor.ui;

import static org.junit.jupiter.api.Assertions.*;

import atlantafx.base.theme.PrimerLight;

import br.com.ecogestor.model.*;
import br.com.ecogestor.service.EcoService;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import javax.imageio.ImageIO;

@EnabledIfSystemProperty(named = "ecogestor.uiTest", matches = "true")
class UiSmokeTest {
    @TempDir Path data;

    // Abre as telas com dados de teste em um banco separado do banco da empresa.
    @Test
    void navegaPelasTelasSemErro() throws Exception {
        EcoService service = new EcoService(data);
        Funcionario admin =
                service.criarAdministrador(
                        "Luca", "qa@example.com", "TesteLocal123!".toCharArray());
        Funcionario worker = new Funcionario();
        worker.setNome("Marcos Oliveira");
        worker.setEmail("obra@example.com");
        worker.setPerfil(Perfil.OBRAS);
        worker = service.cadastrarFuncionario(worker, "TesteLocal123!".toCharArray());
        List<Cliente> clients = new ArrayList<>();
        for (String name :
                List.of(
                        "Residencial Ipê",
                        "Pousada Brisa do Mar",
                        "Sítio Boa Vista",
                        "Condomínio Vila Verde")) {
            Cliente c = new Cliente();
            c.setNome(name);
            c.setCidade("Porto Seguro / BA");
            c.setEndereco("Endereço ilustrativo para teste");
            c.setEmail("contato@example.com");
            clients.add(service.salvar(c));
        }
        List<Produto> products = new ArrayList<>();
        String[] names = {
            "ETE compacta · 2.000 L",
            "Fossa séptica · 3.000 L",
            "Filtro anaeróbio · 1.500 L",
            "Caixa de gordura · 250 L"
        };
        for (int i = 0; i < 4; i++) {
            Produto p = new Produto();
            p.setNome(names[i]);
            p.setTipo(i == 0 ? "ETE" : "Fossa séptica");
            p.setPreco(new BigDecimal("2500.00"));
            p.setDescricao("Equipamento em fibra de vidro com tampa de inspeção.");
            p.setEstoque(i < 2 ? 10 : 2);
            p.setEstoqueMinimo(4);
            p.setCapacidade("2.000 L");
            products.add(service.salvar(p));
        }
        for (int i = 0; i < 4; i++) {
            Orcamento q = new Orcamento();
            q.setNumero("ORC-2026-000" + (i + 1));
            q.setClienteId(clients.get(i).getId());
            ItemOrcamento it = new ItemOrcamento();
            it.setNome(products.get(i).getNome());
            it.setProdutoId(products.get(i).getId());
            it.setValorUnitario(products.get(i).getPreco());
            it.setQuantidade(2);
            q.setItens(List.of(it));
            q.setStatus(i < 2 ? "Aprovado" : "Enviado");
            q.setPagamento("50% na aprovação e 50% na entrega.");
            service.salvar(q);
        }
        for (int i = 0; i < 3; i++) {
            OrdemServico w = new OrdemServico();
            w.setTitulo(
                    List.of(
                                    "Instalação de sistema séptico",
                                    "Ampliação do tratamento",
                                    "Implantação de filtro anaeróbio")
                            .get(i));
            w.setClienteId(clients.get(i).getId());
            w.setResponsavelId(worker.getId());
            w.setEndereco("Porto Seguro / BA");
            w.setStatus(List.of("Em andamento", "Início", "Com problema").get(i));
            w.setDescricao("Instalação e conexão do equipamento à rede local.");
            w.setProgresso(List.of(65, 15, 40).get(i));
            w.setPrevisao(LocalDate.now().plusDays(5));
            service.salvar(w);
        }
        for (int i = 0; i < 7; i++) {
            RegistroProducao r = new RegistroProducao();
            r.setProdutoId(products.get(i % 4).getId());
            r.setQuantidade(new int[] {6, 9, 7, 12, 8, 4, 10}[i]);
            r.setData(LocalDate.now().minusDays(6 - i));
            r.setStatus("Concluído");
            r.setDescricao("Lote de exemplo para verificar a interface.");
            service.salvar(r);
        }
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        assertTrue(started.await(15, TimeUnit.SECONDS));
        Platform.setImplicitExit(false);
        List<Throwable> errors = new CopyOnWriteArrayList<>();
        CompletableFuture<MainWindow> created = new CompletableFuture<>();
        Platform.runLater(
                () -> {
                    try {
                        Thread.currentThread().setUncaughtExceptionHandler((t, e) -> errors.add(e));
                        Application.setUserAgentStylesheet(
                                new PrimerLight().getUserAgentStylesheet());
                        Ui.animations = false;
                        Stage stage = new Stage();
                        Ui.owner = stage;
                        MainWindow window = new MainWindow(service, () -> {});
                        Scene scene = new Scene(window.root(), 1340, 850);
                        scene.getStylesheets()
                                .add(
                                        Objects.requireNonNull(
                                                        Ui.class.getResource(
                                                                "/styles/ecogestor.css"))
                                                .toExternalForm());
                        stage.setScene(scene);
                        stage.setTitle("EcoGestor · Validação visual");
                        stage.show();
                        created.complete(window);
                    } catch (Throwable e) {
                        created.completeExceptionally(e);
                    }
                });
        MainWindow window = created.get(20, TimeUnit.SECONDS);
        String[] views = {
            "Visão geral",
            "Clientes",
            "Estoque",
            "Orçamentos",
            "Obras e atividades",
            "Produção",
            "Equipe e acessos",
            "Configurações"
        };
        int index = 0;
        for (String view : views) {
            CompletableFuture<Void> shown = new CompletableFuture<>();
            Platform.runLater(
                    () -> {
                        try {
                            window.show(view);
                            window.root().applyCss();
                            window.root().layout();
                            shown.complete(null);
                        } catch (Throwable e) {
                            shown.completeExceptionally(e);
                        }
                    });
            shown.get(20, TimeUnit.SECONDS);
            Thread.sleep(250);
            CompletableFuture<Void> captured = new CompletableFuture<>();
            int fileIndex = ++index;
            Platform.runLater(
                    () -> {
                        try {
                            String folder = System.getProperty("ecogestor.screenshots");
                            if (folder != null) {
                                WritableImage image = window.root().snapshot(null, null);
                                BufferedImage bitmap =
                                        new BufferedImage(
                                                (int) image.getWidth(),
                                                (int) image.getHeight(),
                                                BufferedImage.TYPE_INT_ARGB);
                                for (int y = 0; y < bitmap.getHeight(); y++)
                                    for (int x = 0; x < bitmap.getWidth(); x++)
                                        bitmap.setRGB(x, y, image.getPixelReader().getArgb(x, y));
                                Path dir = Path.of(folder);
                                Files.createDirectories(dir);
                                ImageIO.write(
                                        bitmap,
                                        "png",
                                        dir.resolve(fileIndex + "-tela.png").toFile());
                            }
                            captured.complete(null);
                        } catch (Throwable e) {
                            captured.completeExceptionally(e);
                        }
                    });
            captured.get(20, TimeUnit.SECONDS);
        }
        CompletableFuture<Void> closed = new CompletableFuture<>();
        Platform.runLater(
                () -> {
                    Ui.owner.hide();
                    closed.complete(null);
                });
        closed.get(10, TimeUnit.SECONDS);
        service.close();
        Platform.exit();
        assertTrue(errors.isEmpty(), errors.toString());
    }
}
