package br.com.ecogestor.ui;

import br.com.ecogestor.model.*;
import br.com.ecogestor.service.EcoService;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import org.kordamp.ikonli.feather.Feather;

import java.awt.Desktop;
import java.util.*;

public final class DataViews {
    private final MainWindow window;
    private final EcoService service;

    public DataViews(MainWindow window) {
        this.window = window;
        this.service = window.service();
    }

    public Node clients() {
        List<Cliente> clients = service.listar(Cliente.class);
        TableView<Cliente> table = Ui.table(clients);
        Ui.column(table, "Cliente", 220, Cliente::getNome);
        Ui.column(table, "Telefone", 140, Cliente::getTelefone);
        Ui.column(table, "E-mail", 210, Cliente::getEmail);
        Ui.column(table, "Cidade", 150, Cliente::getCidade);
        TextField search =
                Ui.search(
                        table,
                        clients,
                        c ->
                                c.getNome()
                                        + " "
                                        + c.getDocumento()
                                        + " "
                                        + c.getCidade()
                                        + " "
                                        + c.getEmail());
        Button create =
                Ui.button(
                        "Novo cliente",
                        Feather.PLUS,
                        () -> {
                            editClient(new Cliente());
                            window.refresh();
                        },
                        "primary");
        Button edit =
                Ui.button(
                        "Editar",
                        Feather.EDIT_2,
                        () -> {
                            editClient(Ui.selected(table));
                            window.refresh();
                        });
        Button history =
                Ui.button("Ver histórico", Feather.CLOCK, () -> clientHistory(Ui.selected(table)));
        table.setOnMouseClicked(
                e -> {
                    if (e.getClickCount() == 2) Ui.run(() -> clientHistory(Ui.selected(table)));
                });
        HBox actions = Ui.row(search, Ui.spacer(), history, edit, create);
        VBox card = Ui.card(table);
        return Ui.page(
                "Clientes",
                "Cadastros, propostas e entregas reunidos no mesmo lugar.",
                actions,
                card,
                Ui.label(clients.size() + " clientes cadastrados", "muted"));
    }

    // O cadastro do cliente é reaproveitado nos próximos orçamentos.
    public void editClient(Cliente c) {
        TextField name = Ui.text(c.getNome()),
                document = Ui.text(c.getDocumento()),
                email = Ui.text(c.getEmail()),
                phone = Ui.text(c.getTelefone()),
                address = Ui.text(c.getEndereco()),
                city = Ui.text(c.getCidade());
        TextArea notes = Ui.area(c.getObservacoes());
        Ui.Form form = new Ui.Form();
        form.full("Nome / razão social *", name);
        form.field("CPF / CNPJ", document);
        form.field("Telefone / WhatsApp", phone);
        form.field("E-mail", email);
        form.field("Cidade / UF", city);
        form.full("Endereço completo", address);
        form.full("Observações", notes);
        Ui.edit(
                c.getVersao() == 0 ? "Novo cliente" : "Editar cliente",
                form,
                () -> {
                    c.setNome(Ui.required(name, "o nome"));
                    c.setDocumento(document.getText());
                    c.setEmail(email.getText());
                    c.setTelefone(phone.getText());
                    c.setEndereco(address.getText());
                    c.setCidade(city.getText());
                    c.setObservacoes(notes.getText());
                    service.salvar(c);
                });
    }

    private void clientHistory(Cliente client) {
        VBox box = new VBox(20);
        box.getChildren()
                .add(
                        Ui.card(
                                Ui.label(client.getNome(), "section-title"),
                                Ui.label(
                                        client.getEndereco() + " · " + client.getCidade(),
                                        "subtitle"),
                                Ui.label(
                                        client.getTelefone() + "  /  " + client.getEmail(),
                                        "muted")));
        List<Orcamento> quotes =
                service.listar(Orcamento.class).stream()
                        .filter(q -> q.getClienteId().equals(client.getId()))
                        .toList();
        TableView<Orcamento> qt = Ui.table(quotes);
        qt.setPrefHeight(230);
        Ui.column(qt, "Proposta", 150, Orcamento::getNumero);
        Ui.column(qt, "Valor", 150, q -> Ui.money(q.calcularTotal()));
        Ui.statusColumn(qt, "Situação", Orcamento::getStatus);
        box.getChildren()
                .addAll(
                        Ui.row(
                                Ui.label("Orçamentos", "section-title"),
                                Ui.spacer(),
                                Ui.button(
                                        "Gerar PDF",
                                        Feather.DOWNLOAD,
                                        () -> new QuotesView(window).export(Ui.selected(qt)))),
                        qt);
        List<OrdemServico> works =
                service.listar(OrdemServico.class).stream()
                        .filter(w -> w.getClienteId().equals(client.getId()))
                        .toList();
        TableView<OrdemServico> wt = Ui.table(works);
        wt.setPrefHeight(220);
        Ui.column(wt, "Obra / serviço", 260, OrdemServico::getTitulo);
        Ui.statusColumn(wt, "Situação", OrdemServico::getStatus);
        Ui.column(wt, "Avanço", 95, w -> w.getProgresso() + "%");
        wt.setOnMouseClicked(
                e -> {
                    if (e.getClickCount() == 2)
                        Ui.run(() -> new OperationsView(window).workDetails(Ui.selected(wt)));
                });
        box.getChildren()
                .addAll(
                        Ui.label("Obras e entregas", "section-title"),
                        wt,
                        Ui.button(
                                "Novo orçamento para este cliente",
                                Feather.PLUS,
                                () -> {
                                    Orcamento q = new Orcamento();
                                    q.setClienteId(client.getId());
                                    new QuotesView(window).edit(q);
                                },
                                "primary"));
        Ui.details("Histórico do cliente", box);
        window.refresh();
    }

    public Node products() {
        List<Produto> products = service.listar(Produto.class);
        TableView<Produto> table = Ui.table(products);
        Ui.column(table, "Equipamento / serviço", 260, Produto::getNome);
        Ui.column(table, "Categoria", 145, Produto::getTipo);
        Ui.column(table, "Preço base", 125, p -> Ui.money(p.getPreco()));
        Ui.column(
                table,
                "Disponível",
                100,
                p -> p.getTipo().equals("Serviço") ? "—" : p.getEstoque() + " " + p.getUnidade());
        Ui.statusColumn(
                table,
                "Estoque",
                p ->
                        p.getTipo().equals("Serviço")
                                ? "Serviço"
                                : p.getEstoque() < p.getEstoqueMinimo()
                                        ? "Estoque baixo"
                                        : "Adequado");
        TextField search =
                Ui.search(
                        table,
                        products,
                        p -> p.getNome() + " " + p.getDescricao() + " " + p.getTipo());
        HBox actions =
                Ui.row(
                        search,
                        Ui.spacer(),
                        Ui.button(
                                "Movimentar",
                                Feather.REPEAT,
                                () -> {
                                    movement(products);
                                    window.refresh();
                                }),
                        Ui.button(
                                "Editar",
                                Feather.EDIT_2,
                                () -> {
                                    editProduct(Ui.selected(table));
                                    window.refresh();
                                }),
                        Ui.button(
                                "Novo item",
                                Feather.PLUS,
                                () -> {
                                    editProduct(new Produto());
                                    window.refresh();
                                },
                                "primary"));
        TableView<MovimentacaoEstoque> mt = Ui.table(service.movimentacoes());
        mt.setPrefHeight(235);
        Map<String, String> names = new HashMap<>();
        products.forEach(p -> names.put(p.getId(), p.getNome()));
        Ui.column(
                mt,
                "Data",
                150,
                m ->
                        m.getData()
                                .format(
                                        java.time.format.DateTimeFormatter.ofPattern(
                                                "dd/MM/yyyy HH:mm")));
        Ui.column(
                mt,
                "Equipamento",
                230,
                m -> names.getOrDefault(m.getProdutoId(), m.getProdutoId()));
        Ui.column(
                mt,
                "Movimentação",
                140,
                m -> (m.isEntrada() ? "Entrada de " : "Saída de ") + m.getQuantidade());
        Ui.column(mt, "Motivo", 250, MovimentacaoEstoque::getMotivo);
        return Ui.page(
                "Estoque",
                "Um catálogo organizado. Cada entrada e saída no seu lugar.",
                actions,
                Ui.card(table),
                Ui.card(Ui.label("Histórico de movimentações", "section-title"), mt));
    }

    private void editProduct(Produto p) {
        TextField name = Ui.text(p.getNome()),
                capacity = Ui.text(p.getCapacidade()),
                unit = Ui.text(p.getUnidade()),
                price = Ui.text(p.getPreco().toPlainString().replace('.', ',')),
                stock = Ui.text("" + p.getEstoque()),
                minimum = Ui.text("" + p.getEstoqueMinimo());
        TextArea description = Ui.area(p.getDescricao());
        ComboBox<String> type =
                Ui.combo(
                        p.getVersao() == 0 ? "ETE" : p.getTipo(),
                        "ETE",
                        "Fossa séptica",
                        "Filtro anaeróbio",
                        "Caixa gradeada",
                        "Caixa de gordura",
                        "Material",
                        "Serviço");
        stock.setDisable(p.getVersao() > 0);
        Ui.Form f = new Ui.Form();
        f.full("Nome do equipamento ou serviço *", name);
        f.field("Tipo", type);
        f.field("Capacidade / modelo", capacity);
        f.field("Unidade de medida", unit);
        f.field("Preço base (R$) *", price);
        f.field("Saldo inicial", stock);
        f.field("Estoque mínimo", minimum);
        f.full("Descrição padrão para os orçamentos *", description);
        f.full(
                "",
                Ui.label(
                        "Após o cadastro, o saldo muda somente pelas movimentações de entrada ou"
                            + " saída.",
                        "hint"));
        Ui.edit(
                p.getVersao() == 0 ? "Novo equipamento ou serviço" : "Editar item do catálogo",
                f,
                () -> {
                    p.setNome(Ui.required(name, "o nome"));
                    p.setTipo(type.getValue());
                    p.setCapacidade(capacity.getText());
                    p.setUnidade(Ui.required(unit, "a unidade"));
                    p.setPreco(Ui.decimal(price.getText()));
                    p.setEstoque(Ui.integer(stock));
                    p.setEstoqueMinimo(Ui.integer(minimum));
                    p.setDescricao(Ui.required(description, "a descrição"));
                    service.salvar(p);
                });
    }

    private void movement(List<Produto> products) {
        ComboBox<Produto> product =
                Ui.combo(
                        products.stream().filter(p -> !p.getTipo().equals("Serviço")).toList(),
                        null,
                        Produto::getNome);
        ComboBox<String> type = Ui.combo("Entrada", "Entrada", "Saída");
        TextField qty = Ui.text("1");
        TextArea reason = Ui.area("");
        Ui.Form f = new Ui.Form();
        f.full("Equipamento / material *", product);
        f.field("Movimentação", type);
        f.field("Quantidade *", qty);
        f.full("Motivo / referência *", reason);
        Ui.edit(
                "Registrar movimentação",
                f,
                () ->
                        service.movimentarEstoque(
                                Ui.require(product, "o equipamento").getId(),
                                Ui.integer(qty),
                                type.getValue().equals("Entrada"),
                                Ui.required(reason, "o motivo")));
    }

    public Node members() {
        List<Funcionario> members = service.listar(Funcionario.class);
        TableView<Funcionario> table = Ui.table(members);
        Ui.column(table, "Pessoa", 230, Funcionario::getNome);
        Ui.column(table, "E-mail de acesso", 270, Funcionario::getEmail);
        Ui.column(table, "Função", 180, m -> m.getPerfil().toString());
        Ui.statusColumn(table, "Acesso", m -> m.isAtivo() ? "Ativo" : "Inativo");
        HBox actions =
                Ui.row(
                        Ui.search(table, members, m -> m.getNome() + " " + m.getEmail()),
                        Ui.spacer(),
                        Ui.button("Senha", Feather.KEY, () -> password(Ui.selected(table))),
                        Ui.button(
                                "Editar",
                                Feather.EDIT_2,
                                () -> {
                                    editMember(Ui.selected(table));
                                    window.refresh();
                                }),
                        Ui.button(
                                "Adicionar pessoa",
                                Feather.PLUS,
                                () -> {
                                    editMember(new Funcionario());
                                    window.refresh();
                                },
                                "primary"));
        Node info =
                Ui.card(
                        Ui.row(
                                Ui.icon(Feather.SHIELD, 22),
                                Ui.label("Cada pessoa acessa o que precisa.", "section-title")),
                        Ui.label(
                                "Administradores gerenciam tudo. Obras acompanha seus serviços;"
                                    + " produção registra seus lotes; estoque controla os saldos;"
                                    + " comercial gerencia clientes e propostas.",
                                "subtitle"));
        return Ui.page(
                "Equipe e acessos",
                "Permissões claras para trabalhar com autonomia.",
                actions,
                info,
                Ui.card(table));
    }

    private void editMember(Funcionario m) {
        TextField name = Ui.text(m.getNome()), email = Ui.text(m.getEmail());
        ComboBox<Perfil> role =
                Ui.combo(Arrays.asList(Perfil.values()), m.getPerfil(), Perfil::toString);
        CheckBox active = new CheckBox("Acesso ativo");
        active.setSelected(m.isAtivo());
        PasswordField password = new PasswordField(), repeat = new PasswordField();
        boolean first = m.getVersao() == 0;
        Ui.Form f = new Ui.Form();
        f.full("Nome completo *", name);
        f.full("E-mail de acesso *", email);
        f.field("Função", role);
        f.field("Situação", active);
        if (first) {
            f.field("Senha inicial *", password);
            f.field("Confirme a senha *", repeat);
        }
        Ui.edit(
                first ? "Adicionar pessoa" : "Editar pessoa",
                f,
                () -> {
                    m.setNome(Ui.required(name, "o nome"));
                    m.setEmail(Ui.required(email, "o e-mail"));
                    m.setPerfil(Ui.require(role, "a função"));
                    m.setAtivo(active.isSelected());
                    if (first) {
                        if (!password.getText().equals(repeat.getText()))
                            throw new IllegalArgumentException("As senhas precisam ser iguais.");
                        char[] secret = password.getText().toCharArray();
                        try {
                            service.cadastrarFuncionario(m, secret);
                        } finally {
                            Arrays.fill(secret, '\0');
                        }
                    } else service.salvar(m);
                });
    }

    public void password(Funcionario m) {
        PasswordField p = new PasswordField(), r = new PasswordField();
        Ui.Form f = new Ui.Form();
        f.full("Nova senha para " + m.getNome() + " (mínimo 8 caracteres)", p);
        f.full("Confirme a nova senha", r);
        Ui.edit(
                "Alterar senha",
                f,
                () -> {
                    if (!p.getText().equals(r.getText()))
                        throw new IllegalArgumentException("As senhas precisam ser iguais.");
                    char[] secret = p.getText().toCharArray();
                    try {
                        service.alterarSenha(m.getId(), secret);
                    } finally {
                        Arrays.fill(secret, '\0');
                    }
                });
    }

    public Node settings() {
        Empresa e = service.empresa();
        Ui.Form f = new Ui.Form();
        Map<String, TextField> fields = new LinkedHashMap<>();
        add(f, fields, "nome", "Empresa", e.getNome());
        add(f, fields, "documento", "CNPJ", e.getDocumento());
        add(f, fields, "email", "E-mail", e.getEmail());
        add(f, fields, "telefone", "Telefone", e.getTelefone());
        add(f, fields, "endereco", "Endereço", e.getEndereco());
        add(f, fields, "cidade", "Cidade / UF", e.getCidade());
        add(f, fields, "cep", "CEP", e.getCep());
        add(f, fields, "banco", "Banco", e.getBanco());
        add(f, fields, "favorecido", "Favorecido", e.getFavorecido());
        add(f, fields, "agencia", "Agência", e.getAgencia());
        add(f, fields, "conta", "Conta", e.getConta());
        add(f, fields, "pix", "Chave PIX conferida", e.getPix());
        TextArea payment = Ui.area(e.getPagamento()), notes = Ui.area(e.getObservacoes());
        f.full("Condições de pagamento padrão", payment);
        f.full("Observações padrão", notes);
        Button save =
                Ui.button(
                        "Salvar dados da empresa",
                        Feather.SAVE,
                        () -> {
                            e.setNome(fields.get("nome").getText());
                            e.setDocumento(fields.get("documento").getText());
                            e.setEmail(fields.get("email").getText());
                            e.setTelefone(fields.get("telefone").getText());
                            e.setEndereco(fields.get("endereco").getText());
                            e.setCidade(fields.get("cidade").getText());
                            e.setCep(fields.get("cep").getText());
                            e.setBanco(fields.get("banco").getText());
                            e.setFavorecido(fields.get("favorecido").getText());
                            e.setAgencia(fields.get("agencia").getText());
                            e.setConta(fields.get("conta").getText());
                            e.setPix(fields.get("pix").getText());
                            e.setPagamento(payment.getText());
                            e.setObservacoes(notes.getText());
                            service.salvarEmpresa(e);
                            Ui.notification.accept("Dados da empresa atualizados.");
                        },
                        "primary");
        CheckBox effects = new CheckBox("Ativar transições suaves entre as telas");
        effects.setSelected(Ui.animations);
        effects.setOnAction(x -> Ui.animations = effects.isSelected());
        Button folder =
                Ui.button(
                        "Abrir pasta de dados",
                        Feather.FOLDER,
                        () -> {
                            try {
                                Desktop.getDesktop().open(service.diretorioDados().toFile());
                            } catch (Exception ex) {
                                throw new IllegalStateException(
                                        "Não foi possível abrir a pasta: "
                                                + service.diretorioDados());
                            }
                        });
        Button backup =
                Ui.button(
                        "Criar backup",
                        Feather.DOWNLOAD,
                        () -> {
                            FileChooser chooser = new FileChooser();
                            chooser.setTitle("Salvar backup da empresa");
                            chooser.setInitialFileName(
                                    "EcoGestor-backup-"
                                            + java.time.LocalDateTime.now()
                                                    .format(
                                                            java.time.format.DateTimeFormatter
                                                                    .ofPattern("yyyyMMdd-HHmmss"))
                                            + ".zip");
                            chooser.getExtensionFilters()
                                    .add(new FileChooser.ExtensionFilter("Backup ZIP", "*.zip"));
                            java.io.File file = chooser.showSaveDialog(Ui.owner);
                            if (file != null) {
                                service.criarBackup(file.toPath());
                                Ui.notification.accept(
                                        "Backup criado com os dados e as fotos da empresa.");
                            }
                        });
        return Ui.page(
                "Configurações",
                "Os dados da sua empresa, em cada proposta e entrega.",
                Ui.card(
                        Ui.label("Identificação e dados comerciais", "section-title"),
                        f,
                        Ui.row(Ui.spacer(), save)),
                Ui.card(
                        Ui.label("Aplicativo e armazenamento", "section-title"),
                        effects,
                        Ui.label("Banco de dados e fotos: " + service.diretorioDados(), "hint"),
                        Ui.row(
                                backup,
                                folder,
                                Ui.button(
                                        "Alterar minha senha",
                                        Feather.KEY,
                                        () -> password(service.usuarioAtual())))));
    }

    private void add(
            Ui.Form f, Map<String, TextField> fields, String key, String label, String value) {
        TextField t = Ui.text(value);
        fields.put(key, t);
        f.field(label, t);
    }
}
