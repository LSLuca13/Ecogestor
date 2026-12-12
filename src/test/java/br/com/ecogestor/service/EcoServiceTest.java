package br.com.ecogestor.service;

import static org.junit.jupiter.api.Assertions.*;

import br.com.ecogestor.model.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.zip.ZipFile;

import javax.imageio.ImageIO;

class EcoServiceTest {
    private static final String ADMIN_EMAIL = "admin@example.com";
    private static final String SENHA = "TesteSeguro123!";
    @TempDir Path diretorio;
    private final List<EcoService> abertos = new ArrayList<>();

    private EcoService abrir(Path pasta) {
        EcoService service = new EcoService(pasta);
        abertos.add(service);
        return service;
    }

    @AfterEach
    void fecharConexoes() {
        abertos.forEach(EcoService::close);
    }

    private EcoService sistema() {
        EcoService service = abrir(diretorio);
        service.criarAdministrador("Administrador", ADMIN_EMAIL, senha());
        service.entrar(ADMIN_EMAIL, senha());
        return service;
    }

    private static char[] senha() {
        return SENHA.toCharArray();
    }

    private static <T extends Entidade> T buscar(EcoService service, Class<T> classe, String id) {
        return service.listar(classe).stream()
                .filter(registro -> registro.getId().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static Funcionario funcionario(
            EcoService service, String nome, String email, Perfil perfil) {
        Funcionario funcionario = new Funcionario();
        funcionario.setNome(nome);
        funcionario.setEmail(email);
        funcionario.setPerfil(perfil);
        service.cadastrarFuncionario(funcionario, senha());
        return buscar(service, Funcionario.class, funcionario.getId());
    }

    private static Cliente cliente(EcoService service, String nome) {
        Cliente cliente = new Cliente();
        cliente.setNome(nome);
        cliente.setEndereco("Rua das Palmeiras, 100");
        cliente.setCidade("Porto Seguro");
        return service.salvar(cliente);
    }

    private static Produto produto(EcoService service, int estoque) {
        Produto produto = new Produto();
        produto.setNome("ETE compacta 2.000 L");
        produto.setDescricao("Equipamento em fibra de vidro");
        produto.setPreco(new BigDecimal("2500.00"));
        produto.setEstoque(estoque);
        produto.setEstoqueMinimo(2);
        return service.salvar(produto);
    }

    private static OrdemServico obra(EcoService service, Cliente cliente, Funcionario responsavel) {
        OrdemServico obra = new OrdemServico();
        obra.setTitulo("Instalação para " + cliente.getNome());
        obra.setClienteId(cliente.getId());
        obra.setResponsavelId(responsavel.getId());
        obra.setEndereco(cliente.getEndereco());
        obra.setInicio(LocalDate.of(2026, 12, 11));
        obra.setPrevisao(LocalDate.of(2026, 12, 20));
        return service.salvar(obra);
    }

    private static Orcamento orcamento(Cliente cliente, Produto produto, String numero) {
        ItemOrcamento item = new ItemOrcamento();
        item.setProdutoId(produto.getId());
        item.setNome(produto.getNome());
        item.setDescricao(produto.getDescricao());
        item.setQuantidade(3);
        item.setValorUnitario(produto.getPreco());
        Orcamento orcamento = new Orcamento();
        orcamento.setNumero(numero);
        orcamento.setClienteId(cliente.getId());
        orcamento.setItens(List.of(item));
        orcamento.setDescontoPercentual(new BigDecimal("10"));
        return orcamento;
    }

    @Test
    void primeiroAdministradorEUnicoEOperacoesExigemLogin() {
        EcoService service = abrir(diretorio);
        assertFalse(service.possuiUsuarios());
        assertThrows(RuntimeException.class, () -> service.listar(Cliente.class));
        assertThrows(
                RuntimeException.class,
                () ->
                        service.criarAdministrador(
                                "Administrador", ADMIN_EMAIL, "curta".toCharArray()));
        assertFalse(service.possuiUsuarios());

        service.criarAdministrador("Administrador", ADMIN_EMAIL, senha());
        assertTrue(service.possuiUsuarios());
        service.entrar(ADMIN_EMAIL, senha());
        assertEquals(Perfil.ADMINISTRADOR, service.usuarioAtual().getPerfil());
        assertThrows(
                RuntimeException.class,
                () -> service.criarAdministrador("Intruso", "intruso@example.com", senha()));
        assertEquals(1, service.listar(Funcionario.class).size());
        service.sair();
        assertThrows(RuntimeException.class, () -> service.listar(Cliente.class));
    }

    @Test
    void persisteDadosEAutenticacaoAoReabrirAplicacao() {
        EcoService service = sistema();
        Cliente cliente = cliente(service, "Cliente persistente");
        Produto produto = produto(service, 5);
        Orcamento salvo = service.salvar(orcamento(cliente, produto, "ORC-2026-001"));
        Empresa empresa = service.empresa();
        empresa.setNome("Fossas Ecológicas de teste");
        empresa.setPagamento("50% na aprovação e 50% na entrega");
        service.salvarEmpresa(empresa);
        service.sair();

        assertTrue(Files.exists(diretorio.resolve("ecogestor.db")));
        EcoService reaberto = abrir(diretorio);
        assertTrue(reaberto.possuiUsuarios());
        assertThrows(
                RuntimeException.class,
                () -> reaberto.entrar(ADMIN_EMAIL, "senha-errada".toCharArray()));
        reaberto.entrar(ADMIN_EMAIL, senha());
        assertEquals(
                "Cliente persistente", buscar(reaberto, Cliente.class, cliente.getId()).getNome());
        Orcamento recuperado = buscar(reaberto, Orcamento.class, salvo.getId());
        assertEquals(new BigDecimal("6750.00"), recuperado.calcularTotal());
        assertEquals(salvo.getVersao(), recuperado.getVersao());
        assertEquals("Fossas Ecológicas de teste", reaberto.empresa().getNome());
    }

    @Test
    void usuarioInativoNaoEntraENaoPodePromoverSeuPerfil() {
        EcoService service = sistema();
        Funcionario trabalhador =
                funcionario(service, "Marcos", "marcos@example.com", Perfil.OBRAS);
        service.sair();
        service.entrar(trabalhador.getEmail(), senha());
        Funcionario promocao = service.usuarioAtual();
        promocao.setPerfil(Perfil.ADMINISTRADOR);
        assertThrows(RuntimeException.class, () -> service.salvar(promocao));
        service.sair();
        service.entrar(ADMIN_EMAIL, senha());
        Funcionario atual = buscar(service, Funcionario.class, trabalhador.getId());
        assertEquals(Perfil.OBRAS, atual.getPerfil());
        atual.setAtivo(false);
        service.salvar(atual);
        service.sair();
        assertThrows(RuntimeException.class, () -> service.entrar(trabalhador.getEmail(), senha()));
    }

    @Test
    void redefinicaoDeSenhaInvalidaSenhaAnterior() {
        EcoService service = sistema();
        Funcionario trabalhador = funcionario(service, "Ana", "ana@example.com", Perfil.PRODUCAO);
        service.alterarSenha(trabalhador.getId(), "NovaSenha123!".toCharArray());
        service.sair();
        assertThrows(RuntimeException.class, () -> service.entrar(trabalhador.getEmail(), senha()));
        service.entrar(trabalhador.getEmail(), "NovaSenha123!".toCharArray());
        assertEquals(trabalhador.getId(), service.usuarioAtual().getId());
    }

    @Test
    void gerenteSoVisualizaObraAtribuidaEAtualizaAndamento() {
        EcoService service = sistema();
        Funcionario gerente = funcionario(service, "Marcos", "marcos@example.com", Perfil.OBRAS);
        Funcionario outro = funcionario(service, "Pedro", "pedro@example.com", Perfil.OBRAS);
        OrdemServico propria = obra(service, cliente(service, "Cliente A"), gerente);
        OrdemServico alheia = obra(service, cliente(service, "Cliente B"), outro);
        service.sair();
        service.entrar(gerente.getEmail(), senha());
        assertEquals(
                List.of(propria.getId()),
                service.listar(OrdemServico.class).stream().map(Entidade::getId).toList());

        OrdemServico andamento = buscar(service, OrdemServico.class, propria.getId());
        andamento.setStatus("Em andamento");
        andamento.setProgresso(60);
        AtualizacaoObra registro = new AtualizacaoObra();
        registro.setEtapa("Em andamento");
        registro.setDescricao("Equipamento posicionado e conexões iniciadas");
        andamento.setAtualizacoes(List.of(registro));
        OrdemServico atualizada = service.salvar(andamento);
        assertEquals(60, atualizada.getProgresso());
        assertEquals(1, atualizada.getAtualizacoes().size());

        OrdemServico adulterada = buscar(service, OrdemServico.class, propria.getId());
        adulterada.setResponsavelId(outro.getId());
        assertThrows(RuntimeException.class, () -> service.salvar(adulterada));
        OrdemServico endereco = buscar(service, OrdemServico.class, propria.getId());
        endereco.setEndereco("Endereço não autorizado");
        assertThrows(RuntimeException.class, () -> service.salvar(endereco));
        alheia.setProgresso(99);
        assertThrows(RuntimeException.class, () -> service.salvar(alheia));
        assertEquals(
                gerente.getId(),
                buscar(service, OrdemServico.class, propria.getId()).getResponsavelId());
    }

    @Test
    void historicoDaObraNaoPodeSerApagadoOuReescrito() {
        EcoService service = sistema();
        Funcionario gerente = funcionario(service, "Marcos", "marcos@example.com", Perfil.OBRAS);
        OrdemServico propria = obra(service, cliente(service, "Cliente A"), gerente);
        AtualizacaoObra registro = new AtualizacaoObra();
        registro.setDescricao("Base preparada");
        propria.setAtualizacoes(List.of(registro));
        OrdemServico salva = service.salvar(propria);
        OrdemServico apagar = buscar(service, OrdemServico.class, salva.getId());
        apagar.setAtualizacoes(List.of());
        assertThrows(RuntimeException.class, () -> service.salvar(apagar));
        OrdemServico reescrever = buscar(service, OrdemServico.class, salva.getId());
        reescrever.getAtualizacoes().getFirst().setDescricao("Texto adulterado");
        assertThrows(RuntimeException.class, () -> service.salvar(reescrever));
        assertEquals(
                "Base preparada",
                buscar(service, OrdemServico.class, salva.getId())
                        .getAtualizacoes()
                        .getFirst()
                        .getDescricao());
    }

    @Test
    void producaoVinculaAutorEIsolaRegistrosDeOutrosTrabalhadores() {
        EcoService service = sistema();
        Produto equipamento = produto(service, 0);
        Funcionario ana = funcionario(service, "Ana", "ana@example.com", Perfil.PRODUCAO);
        Funcionario bia = funcionario(service, "Bia", "bia@example.com", Perfil.PRODUCAO);
        service.sair();
        service.entrar(ana.getEmail(), senha());
        RegistroProducao registro = new RegistroProducao();
        registro.setProdutoId(equipamento.getId());
        registro.setQuantidade(4);
        registro.setAutorId(bia.getId());
        registro.setDescricao("Lote finalizado e inspecionado");
        RegistroProducao salvo = service.salvar(registro);
        assertEquals(ana.getId(), salvo.getAutorId());
        service.sair();
        service.entrar(bia.getEmail(), senha());
        assertTrue(service.listar(RegistroProducao.class).isEmpty());
        salvo.setDescricao("Alteração indevida");
        assertThrows(RuntimeException.class, () -> service.salvar(salvo));
        service.sair();
        service.entrar(ADMIN_EMAIL, senha());
        assertEquals(
                "Lote finalizado e inspecionado",
                buscar(service, RegistroProducao.class, salvo.getId()).getDescricao());
    }

    @Test
    void estoqueAtomicoNaoFicaNegativoEMovimentosSaoPermanentes() {
        EcoService service = sistema();
        Produto equipamento = produto(service, 10);
        service.movimentarEstoque(equipamento.getId(), 4, true, "Lote recebido");
        assertEquals(14, buscar(service, Produto.class, equipamento.getId()).getEstoque());
        service.movimentarEstoque(equipamento.getId(), 3, false, "Entrega em obra");
        assertEquals(11, buscar(service, Produto.class, equipamento.getId()).getEstoque());
        int movimentos = service.movimentacoes().size();
        assertThrows(
                RuntimeException.class,
                () -> service.movimentarEstoque(equipamento.getId(), 12, false, "Saída excessiva"));
        assertThrows(
                RuntimeException.class,
                () ->
                        service.movimentarEstoque(
                                equipamento.getId(), 0, true, "Quantidade inválida"));
        assertEquals(11, buscar(service, Produto.class, equipamento.getId()).getEstoque());
        assertEquals(movimentos, service.movimentacoes().size());

        MovimentacaoEstoque movimento = service.movimentacoes().getFirst();
        movimento.setQuantidade(999);
        assertThrows(RuntimeException.class, () -> service.salvar(movimento));
        assertThrows(
                RuntimeException.class,
                () -> service.excluir(MovimentacaoEstoque.class, movimento.getId()));
        assertEquals(11, buscar(service, Produto.class, equipamento.getId()).getEstoque());
        assertEquals(movimentos, service.movimentacoes().size());
        service.movimentarEstoque(equipamento.getId(), 11, false, "Entrega final");
        assertEquals(0, buscar(service, Produto.class, equipamento.getId()).getEstoque());
    }

    @Test
    void estoqueSoMudaPorMovimentacaoEVersaoObsoletaNaoSobrescreveDados() {
        EcoService service = sistema();
        Produto equipamento = produto(service, 10);
        Produto alteracaoDireta = buscar(service, Produto.class, equipamento.getId());
        alteracaoDireta.setEstoque(50);
        assertThrows(RuntimeException.class, () -> service.salvar(alteracaoDireta));
        service.movimentarEstoque(equipamento.getId(), 2, true, "Lote finalizado");
        equipamento.setNome("Alteração com versão antiga");
        assertThrows(RuntimeException.class, () -> service.salvar(equipamento));
        Produto atual = buscar(service, Produto.class, equipamento.getId());
        assertEquals(12, atual.getEstoque());
        assertEquals("ETE compacta 2.000 L", atual.getNome());
        assertTrue(atual.getVersao() > equipamento.getVersao());

        Cliente cliente = cliente(service, "Nome inicial");
        Cliente antigo = buscar(service, Cliente.class, cliente.getId());
        cliente.setNome("Nome atualizado");
        Cliente salvo = service.salvar(cliente);
        antigo.setNome("Nome obsoleto");
        assertThrows(RuntimeException.class, () -> service.salvar(antigo));
        assertEquals("Nome atualizado", buscar(service, Cliente.class, salvo.getId()).getNome());
    }

    @Test
    void orcamentosExigemReferenciasValidasENumeroUnico() {
        EcoService service = sistema();
        Cliente cliente = cliente(service, "Residencial de teste");
        Produto equipamento = produto(service, 4);
        Orcamento salvo = service.salvar(orcamento(cliente, equipamento, "ORC-2026-001"));
        assertEquals(new BigDecimal("6750.00"), salvo.calcularTotal());
        assertThrows(
                RuntimeException.class,
                () -> service.salvar(orcamento(cliente, equipamento, "ORC-2026-001")));

        Orcamento semCliente = orcamento(cliente, equipamento, "ORC-2026-002");
        semCliente.setClienteId("cliente-inexistente");
        assertThrows(RuntimeException.class, () -> service.salvar(semCliente));
        Orcamento semProduto = orcamento(cliente, equipamento, "ORC-2026-003");
        semProduto.getItens().getFirst().setProdutoId("produto-inexistente");
        assertThrows(RuntimeException.class, () -> service.salvar(semProduto));
        assertThrows(RuntimeException.class, () -> service.excluir(Cliente.class, cliente.getId()));
        assertThrows(
                RuntimeException.class, () -> service.excluir(Produto.class, equipamento.getId()));
        assertEquals(1, service.listar(Orcamento.class).size());
    }

    @Test
    void converterOrcamentoVinculaObraAoMesmoCliente() {
        EcoService service = sistema();
        Cliente cliente = cliente(service, "Residencial de teste");
        Produto equipamento = produto(service, 4);
        Orcamento proposta = orcamento(cliente, equipamento, "ORC-2026-001");
        proposta.setStatus("Aprovado");
        Orcamento salva = service.salvar(proposta);
        service.converterEmObra(salva);
        OrdemServico obra = service.listar(OrdemServico.class).getFirst();
        assertEquals(salva.getId(), obra.getOrcamentoId());
        assertEquals(cliente.getId(), obra.getClienteId());
        assertEquals(cliente.getEndereco(), obra.getEndereco());
        assertEquals(obra.getId(), service.converterEmObra(salva).getId());
        assertEquals(1, service.listar(OrdemServico.class).size());
    }

    @Test
    void mudarObjetoDeSessaoNaoAlteraPermissoesEAcessoRevogadoValeImediatamente() {
        EcoService admin = sistema();
        Funcionario empregado = funcionario(admin, "Pedro", "pedro@example.com", Perfil.ESTOQUE);
        EcoService trabalhador = abrir(diretorio);
        trabalhador.entrar(empregado.getEmail(), senha());
        trabalhador.usuarioAtual().setPerfil(Perfil.ADMINISTRADOR);
        assertEquals(Perfil.ESTOQUE, trabalhador.usuarioAtual().getPerfil());
        assertThrows(
                IllegalStateException.class,
                () -> trabalhador.cadastrarFuncionario(new Funcionario(), senha()));
        empregado.setAtivo(false);
        admin.salvar(empregado);
        assertNull(trabalhador.usuarioAtual());
        assertThrows(IllegalStateException.class, () -> trabalhador.listar(Produto.class));
    }

    @Test
    void cadaPerfilTemApenasAsOperacoesDaSuaFuncao() {
        EcoService admin = sistema();
        Produto equipamento = produto(admin, 10);
        Cliente cliente = cliente(admin, "Cliente comercial");
        Funcionario estoque = funcionario(admin, "Estoque", "estoque@example.com", Perfil.ESTOQUE);
        Funcionario comercial =
                funcionario(admin, "Comercial", "comercial@example.com", Perfil.COMERCIAL);
        Funcionario producao =
                funcionario(admin, "Produção", "producao@example.com", Perfil.PRODUCAO);
        admin.entrar(estoque.getEmail(), senha());
        admin.movimentarEstoque(equipamento.getId(), 1, false, "Separação para entrega");
        assertTrue(admin.listar(Cliente.class).isEmpty());
        assertThrows(IllegalStateException.class, () -> admin.salvar(cliente));
        admin.entrar(comercial.getEmail(), senha());
        assertEquals(1, admin.listar(Cliente.class).size());
        assertTrue(admin.movimentacoes().isEmpty());
        assertThrows(
                IllegalStateException.class,
                () -> admin.movimentarEstoque(equipamento.getId(), 1, true, "Sem permissão"));
        Orcamento salvo = admin.salvar(orcamento(cliente, equipamento, "ORC-COMERCIAL"));
        assertEquals("ORC-COMERCIAL", salvo.getNumero());
        admin.entrar(producao.getEmail(), senha());
        assertEquals(BigDecimal.ZERO, admin.listar(Produto.class).getFirst().getPreco());
        assertTrue(admin.listar(Orcamento.class).isEmpty());
        assertThrows(IllegalStateException.class, () -> admin.salvar(equipamento));
    }

    @Test
    void ultimoAdministradorEFiltroDeClientesSaoProtegidos() throws Exception {
        EcoService service = sistema();
        Funcionario admin = service.usuarioAtual();
        admin.setPerfil(Perfil.OBRAS);
        assertThrows(IllegalStateException.class, () -> service.salvar(admin));
        assertThrows(
                IllegalStateException.class,
                () -> service.excluir(Funcionario.class, admin.getId()));
        try (var conexao =
                        DriverManager.getConnection(
                                "jdbc:sqlite:" + diretorio.resolve("ecogestor.db"));
                var sql = conexao.createStatement()) {
            assertThrows(
                    SQLException.class,
                    () ->
                            sql.executeUpdate(
                                    "UPDATE registros SET dados=json_set(dados,'$.ativo',0) WHERE"
                                        + " tipo='funcionarios'"));
        }
        assertEquals(Perfil.ADMINISTRADOR, service.usuarioAtual().getPerfil());
        Funcionario gerente = funcionario(service, "Gerente", "gerente@example.com", Perfil.OBRAS);
        Cliente permitido = cliente(service, "Cliente da obra");
        permitido.setDocumento("123456789");
        permitido.setObservacoes("Dados internos");
        permitido = service.salvar(permitido);
        obra(service, permitido, gerente);
        cliente(service, "Cliente sem vínculo");
        service.entrar(gerente.getEmail(), senha());
        assertEquals(1, service.listar(Cliente.class).size());
        assertEquals("", service.listar(Cliente.class).getFirst().getDocumento());
        assertEquals("", service.listar(Cliente.class).getFirst().getObservacoes());
    }

    @Test
    void saidasConcorrentesUsamMesmoSaldoSemPerderMovimentacao() throws Exception {
        EcoService primeiro = sistema();
        Produto equipamento = produto(primeiro, 10);
        EcoService segundo = abrir(diretorio);
        segundo.entrar(ADMIN_EMAIL, senha());
        CountDownLatch iniciar = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var uma =
                    executor.submit(
                            () -> {
                                iniciar.await();
                                try {
                                    primeiro.movimentarEstoque(
                                            equipamento.getId(), 7, false, "Saída A");
                                    return true;
                                } catch (IllegalArgumentException e) {
                                    return false;
                                }
                            });
            var outra =
                    executor.submit(
                            () -> {
                                iniciar.await();
                                try {
                                    segundo.movimentarEstoque(
                                            equipamento.getId(), 7, false, "Saída B");
                                    return true;
                                } catch (IllegalArgumentException e) {
                                    return false;
                                }
                            });
            iniciar.countDown();
            assertNotEquals(uma.get(), outra.get());
        }
        assertEquals(3, buscar(primeiro, Produto.class, equipamento.getId()).getEstoque());
        assertEquals(1, primeiro.movimentacoes().size());
    }

    @Test
    void primeiraContaConcorrenteCriaSomenteUmAdministrador() throws Exception {
        EcoService primeiro = abrir(diretorio);
        EcoService segundo = abrir(diretorio);
        CountDownLatch iniciar = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var uma =
                    executor.submit(
                            () -> {
                                iniciar.await();
                                try {
                                    primeiro.criarAdministrador(
                                            "Primeiro", "primeiro@example.com", senha());
                                    return true;
                                } catch (IllegalStateException e) {
                                    return false;
                                }
                            });
            var outra =
                    executor.submit(
                            () -> {
                                iniciar.await();
                                try {
                                    segundo.criarAdministrador(
                                            "Segundo", "segundo@example.com", senha());
                                    return true;
                                } catch (IllegalStateException e) {
                                    return false;
                                }
                            });
            iniciar.countDown();
            boolean venceuPrimeiro = uma.get();
            assertNotEquals(venceuPrimeiro, outra.get());
            assertEquals(1, (venceuPrimeiro ? primeiro : segundo).listar(Funcionario.class).size());
        }
    }

    @Test
    void senhaNaoEGravadaEmTextoEHistoricoDeAuditoriaNaoAceitaAlteracao() throws Exception {
        EcoService service = sistema();
        Produto equipamento = produto(service, 1);
        service.movimentarEstoque(equipamento.getId(), 2, true, "Produção recebida");
        try (var conexao =
                        DriverManager.getConnection(
                                "jdbc:sqlite:" + diretorio.resolve("ecogestor.db"));
                var sql = conexao.createStatement()) {
            try (var rs = sql.executeQuery("SELECT senha FROM credenciais")) {
                assertTrue(rs.next());
                assertTrue(rs.getString(1).startsWith("pbkdf2-sha256$"));
                assertFalse(rs.getString(1).contains(SENHA));
            }
            try (var rs =
                    sql.executeQuery(
                            "SELECT COUNT(*) FROM auditoria WHERE tipo='movimentacoes' AND"
                                + " acao='cadastro'")) {
                assertTrue(rs.next());
                assertEquals(1, rs.getInt(1));
            }
            assertThrows(
                    SQLException.class,
                    () -> sql.executeUpdate("UPDATE auditoria SET acao='adulterado'"));
            assertThrows(SQLException.class, () -> sql.executeUpdate("DELETE FROM auditoria"));
        }
    }

    @Test
    void fotosSaoCopiadasEProtegidasPorRegistroEPermissao() throws Exception {
        EcoService service = sistema();
        Produto equipamento = produto(service, 0);
        Funcionario ana = funcionario(service, "Ana", "ana@example.com", Perfil.PRODUCAO);
        Funcionario bia = funcionario(service, "Bia", "bia@example.com", Perfil.PRODUCAO);
        Path origem = diretorio.resolve("original.png");
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", origem.toFile());
        service.entrar(ana.getEmail(), senha());
        Path foto = service.importarFoto(origem);
        assertFalse(foto.isAbsolute());
        assertTrue(Files.exists(diretorio.resolve(foto)));
        RegistroProducao registro = new RegistroProducao();
        registro.setProdutoId(equipamento.getId());
        registro.setFotos(List.of(foto.toString()));
        RegistroProducao salvo = service.salvar(registro);
        assertTrue(salvo.getFotos().getFirst().startsWith("fotos/"));
        service.entrar(bia.getEmail(), senha());
        RegistroProducao outro = new RegistroProducao();
        outro.setProdutoId(equipamento.getId());
        outro.setFotos(List.of(foto.toString()));
        assertThrows(IllegalArgumentException.class, () -> service.salvar(outro));
        outro.setFotos(List.of("../original.png"));
        assertThrows(IllegalArgumentException.class, () -> service.salvar(outro));
        Path falso = diretorio.resolve("falso.jpg");
        Files.writeString(falso, "não sou uma imagem");
        assertThrows(IllegalArgumentException.class, () -> service.importarFoto(falso));
        assertTrue(service.listar(RegistroProducao.class).isEmpty());
    }

    @Test
    void backupContemSnapshotRestauravelEFotos() throws Exception {
        EcoService service = sistema();
        Cliente original = cliente(service, "Cliente no backup");
        Path imagem = diretorio.resolve("origem.png");
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", imagem.toFile());
        Path foto = service.importarFoto(imagem);
        Path zip = service.criarBackup(diretorio.resolve("copia.zip"));
        Path restaurado = diretorio.resolve("restaurado");
        Files.createDirectories(restaurado);
        try (ZipFile arquivo = new ZipFile(zip.toFile())) {
            assertNotNull(arquivo.getEntry("ecogestor.db"));
            assertNotNull(arquivo.getEntry(foto.toString().replace('\\', '/')));
            assertNotNull(arquivo.getEntry("LEIA-ME.txt"));
            try (var entrada = arquivo.getInputStream(arquivo.getEntry("ecogestor.db"))) {
                Files.copy(entrada, restaurado.resolve("ecogestor.db"));
            }
        }
        EcoService recuperado = abrir(restaurado);
        recuperado.entrar(ADMIN_EMAIL, senha());
        assertEquals(
                original.getNome(), buscar(recuperado, Cliente.class, original.getId()).getNome());
        assertThrows(IllegalArgumentException.class, () -> service.criarBackup(zip));
    }
}
