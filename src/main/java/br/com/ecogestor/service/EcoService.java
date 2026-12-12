package br.com.ecogestor.service;

import br.com.ecogestor.model.*;
import br.com.ecogestor.persistence.BancoDados;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class EcoService implements AutoCloseable {
    private static final Set<String> STATUS_ORCAMENTO =
            Set.of("Rascunho", "Enviado", "Aprovado", "Concluído", "Com problema");
    private static final Set<String> STATUS_OBRA =
            Set.of("Início", "Em andamento", "Concluído", "Com problema");
    private static final Set<String> STATUS_PRODUCAO =
            Set.of("Concluído", "Em produção", "Com falha");
    private static final int LIMITE_FOTO = 8 * 1024 * 1024;
    private final Path diretorio;
    private final BancoDados banco;
    private final PasswordService senhas = new PasswordService();
    private String usuarioId;

    public EcoService(Path dataDirectory) {
        if (dataDirectory == null)
            throw new IllegalArgumentException("Informe o diretório de dados.");
        diretorio = dataDirectory.toAbsolutePath().normalize();
        banco = new BancoDados(diretorio);
    }

    public Path diretorioDados() {
        return diretorio;
    }

    public boolean possuiUsuarios() {
        return !banco.listar(Funcionario.class).isEmpty();
    }

    public Funcionario criarAdministrador(String nome, String email, char[] senha) {
        String hash = senhas.gerarHash(senha);
        Funcionario funcionario = new Funcionario();
        funcionario.setNome(nome);
        funcionario.setEmail(email);
        funcionario.setPerfil(Perfil.ADMINISTRADOR);
        validarFuncionario(funcionario);
        Funcionario salvo =
                banco.transacao(
                        () -> {
                            if (possuiUsuarios())
                                throw new IllegalStateException(
                                        "O administrador inicial já foi cadastrado. Entre com sua"
                                            + " conta.");
                            banco.salvar(funcionario, funcionario.getId());
                            banco.salvarCredencial(
                                    funcionario.getId(), funcionario.getEmail(), hash);
                            return funcionario;
                        });
        usuarioId = salvo.getId();
        return banco.copiar(salvo, Funcionario.class);
    }

    public Funcionario entrar(String email, char[] senha) {
        usuarioId = null;
        String[] credencial = banco.credencialPorEmail(normalizarEmail(email));
        if (credencial == null || !senhas.verificar(senha, credencial[1]))
            throw new IllegalArgumentException("E-mail ou senha incorretos.");
        Funcionario funcionario = banco.buscar(Funcionario.class, credencial[0]);
        if (funcionario == null || !funcionario.isAtivo())
            throw new IllegalStateException(
                    "Seu acesso está desativado. Fale com o administrador.");
        usuarioId = funcionario.getId();
        return funcionario;
    }

    public void sair() {
        usuarioId = null;
    }

    public Funcionario usuarioAtual() {
        if (usuarioId == null) return null;
        Funcionario usuario = banco.buscar(Funcionario.class, usuarioId);
        if (usuario == null || !usuario.isAtivo()) {
            usuarioId = null;
            return null;
        }
        return usuario;
    }

    private Funcionario exigirUsuario() {
        Funcionario usuario = usuarioAtual();
        if (usuario == null) throw new IllegalStateException("Entre com sua conta para continuar.");
        return usuario;
    }

    private Funcionario exigirAdministrador() {
        Funcionario usuario = exigirUsuario();
        if (usuario.getPerfil() != Perfil.ADMINISTRADOR)
            throw new IllegalStateException("Esta ação é permitida apenas para administradores.");
        return usuario;
    }

    public Funcionario cadastrarFuncionario(Funcionario funcionario, char[] senha) {
        exigirAdministrador();
        if (funcionario == null) throw new IllegalArgumentException("Informe o funcionário.");
        Funcionario copia = banco.copiar(funcionario, Funcionario.class);
        validarId(copia);
        validarFuncionario(copia);
        String hash = senhas.gerarHash(senha);
        return banco.transacao(
                () -> {
                    Funcionario administrador = exigirAdministrador();
                    if (banco.buscar(Funcionario.class, copia.getId()) != null
                            || copia.getVersao() != 0)
                        throw new IllegalArgumentException("Este funcionário já foi cadastrado.");
                    banco.salvar(copia, administrador.getId());
                    banco.salvarCredencial(copia.getId(), copia.getEmail(), hash);
                    return copia;
                });
    }

    public void alterarSenha(String funcionarioId, char[] novaSenha) {
        Funcionario usuario = exigirUsuario();
        if (usuario.getPerfil() != Perfil.ADMINISTRADOR && !usuario.getId().equals(funcionarioId))
            throw new IllegalStateException("Você só pode alterar sua própria senha.");
        String hash = senhas.gerarHash(novaSenha);
        banco.transacao(
                () -> {
                    Funcionario atual = exigirUsuario();
                    if (atual.getPerfil() != Perfil.ADMINISTRADOR
                            && !atual.getId().equals(funcionarioId))
                        throw new IllegalStateException("Acesso não permitido.");
                    Funcionario alvo =
                            obter(Funcionario.class, funcionarioId, "Funcionário não encontrado.");
                    banco.salvarCredencial(alvo.getId(), alvo.getEmail(), hash);
                    banco.auditar(
                            alvo.getId(),
                            "funcionarios",
                            "alteracao_senha",
                            atual.getId(),
                            null,
                            null);
                    return null;
                });
    }

    public <T> List<T> listar(Class<T> tipo) {
        Funcionario usuario = exigirUsuario();
        List<T> resultado = new ArrayList<>();
        Set<String> clientesDasObras = new HashSet<>();
        if (usuario.getPerfil() == Perfil.OBRAS)
            for (OrdemServico obra : banco.listar(OrdemServico.class))
                if (obra.getResponsavelId().equals(usuario.getId()))
                    clientesDasObras.add(obra.getClienteId());
        for (T item : banco.listar(tipo)) {
            if (!podeLer(usuario, item, clientesDasObras)) continue;
            if (item instanceof Produto produto
                    && (usuario.getPerfil() == Perfil.OBRAS
                            || usuario.getPerfil() == Perfil.PRODUCAO))
                produto.setPreco(BigDecimal.ZERO);
            if (item instanceof Cliente cliente && usuario.getPerfil() == Perfil.OBRAS) {
                cliente.setDocumento("");
                cliente.setEmail("");
                cliente.setObservacoes("");
            }
            resultado.add(item);
        }
        return resultado;
    }

    private boolean podeLer(Funcionario usuario, Object item, Set<String> clientesDasObras) {
        Perfil perfil = usuario.getPerfil();
        if (perfil == Perfil.ADMINISTRADOR) return true;
        if (item instanceof Produto) return true;
        if (item instanceof Funcionario pessoa) return pessoa.getId().equals(usuario.getId());
        return switch (perfil) {
            case COMERCIAL ->
                    item instanceof Cliente
                            || item instanceof Orcamento
                            || item instanceof OrdemServico;
            case OBRAS ->
                    item instanceof OrdemServico obra
                                    && obra.getResponsavelId().equals(usuario.getId())
                            || item instanceof Cliente cliente
                                    && clientesDasObras.contains(cliente.getId());
            case PRODUCAO ->
                    item instanceof RegistroProducao producao
                            && producao.getAutorId().equals(usuario.getId());
            case ESTOQUE -> item instanceof MovimentacaoEstoque;
            default -> false;
        };
    }

    @SuppressWarnings("unchecked")
    public <T> T salvar(T entidade) {
        exigirUsuario();
        if (!(entidade instanceof Entidade original))
            throw new IllegalArgumentException("Tipo de cadastro não suportado.");
        BancoDados.tipo(entidade.getClass());
        Entidade copia = banco.copiar(original, (Class<Entidade>) original.getClass());
        validarId(copia);
        return (T)
                banco.transacao(
                        () -> {
                            Funcionario usuario = exigirUsuario();
                            Entidade anterior =
                                    banco.buscar((Class<Entidade>) copia.getClass(), copia.getId());
                            autorizarEdicao(usuario, copia, anterior);
                            if (anterior == null && copia.getVersao() != 0)
                                throw new IllegalStateException(
                                        "Este registro foi removido. Atualize a tela.");
                            if (anterior != null && anterior.getVersao() != copia.getVersao())
                                throw new IllegalStateException(
                                        "Este registro foi alterado por outra sessão. Atualize a"
                                            + " tela.");
                            validarEntidade(copia, anterior, usuario);
                            if (copia instanceof Funcionario funcionario) {
                                if (anterior == null)
                                    throw new IllegalArgumentException(
                                            "Cadastre o funcionário informando a senha inicial.");
                                banco.salvarCredencial(
                                        funcionario.getId(),
                                        funcionario.getEmail(),
                                        banco.senhaPorId(funcionario.getId()));
                            }
                            return banco.salvar(copia, usuario.getId());
                        });
    }

    private void autorizarEdicao(Funcionario usuario, Entidade entidade, Entidade anterior) {
        if (entidade instanceof MovimentacaoEstoque)
            throw new IllegalStateException(
                    "Use a entrada ou saída de estoque. Movimentações não podem ser editadas.");
        Perfil perfil = usuario.getPerfil();
        if (perfil == Perfil.ADMINISTRADOR) return;
        if (perfil == Perfil.COMERCIAL
                && (entidade instanceof Cliente || entidade instanceof Orcamento)) return;
        if (perfil == Perfil.ESTOQUE && entidade instanceof Produto) return;
        if (perfil == Perfil.PRODUCAO
                && entidade instanceof RegistroProducao
                && (anterior == null
                        || ((RegistroProducao) anterior).getAutorId().equals(usuario.getId())))
            return;
        if (perfil == Perfil.OBRAS
                && entidade instanceof OrdemServico obra
                && anterior instanceof OrdemServico antiga
                && antiga.getResponsavelId().equals(usuario.getId())) {
            boolean alterouCadastro =
                    !Objects.equals(obra.getTitulo(), antiga.getTitulo())
                            || !Objects.equals(obra.getClienteId(), antiga.getClienteId())
                            || !Objects.equals(obra.getOrcamentoId(), antiga.getOrcamentoId())
                            || !Objects.equals(obra.getEndereco(), antiga.getEndereco())
                            || !Objects.equals(obra.getResponsavelId(), antiga.getResponsavelId())
                            || !Objects.equals(obra.getTipo(), antiga.getTipo())
                            || !Objects.equals(obra.getInicio(), antiga.getInicio())
                            || !Objects.equals(obra.getPrevisao(), antiga.getPrevisao())
                            || !Objects.equals(obra.getDescricao(), antiga.getDescricao());
            if (alterouCadastro)
                throw new IllegalStateException(
                        "Seu perfil pode atualizar o andamento e o histórico da sua obra.");
            return;
        }
        throw new IllegalStateException("Seu perfil não possui permissão para esta ação.");
    }

    private void validarEntidade(Entidade entidade, Entidade anterior, Funcionario usuario) {
        if (entidade instanceof Cliente cliente) {
            cliente.setNome(obrigatorio(cliente.getNome(), "nome do cliente", 250));
            cliente.setEmail(emailOpcional(cliente.getEmail()));
            texto(cliente.getDocumento(), "documento", 100);
            texto(cliente.getTelefone(), "telefone", 80);
            texto(cliente.getEndereco(), "endereço", 500);
            texto(cliente.getCidade(), "cidade", 200);
            texto(cliente.getObservacoes(), "observações", 10000);
        } else if (entidade instanceof Funcionario funcionario) {
            validarFuncionario(funcionario);
            if (funcionario.getId().equals(usuario.getId())
                    && (!funcionario.isAtivo() || funcionario.getPerfil() != Perfil.ADMINISTRADOR))
                throw new IllegalStateException(
                        "Você não pode remover seu próprio acesso de administrador.");
            if (anterior instanceof Funcionario antiga
                    && antiga.getPerfil() == Perfil.ADMINISTRADOR
                    && antiga.isAtivo()
                    && (funcionario.getPerfil() != Perfil.ADMINISTRADOR
                            || !funcionario.isAtivo())) {
                long outros =
                        banco.listar(Funcionario.class).stream()
                                .filter(
                                        f ->
                                                !f.getId().equals(funcionario.getId())
                                                        && f.isAtivo()
                                                        && f.getPerfil() == Perfil.ADMINISTRADOR)
                                .count();
                if (outros == 0)
                    throw new IllegalStateException("É necessário manter um administrador ativo.");
            }
        } else if (entidade instanceof Produto produto) {
            produto.setNome(obrigatorio(produto.getNome(), "nome do equipamento", 250));
            produto.setTipo(obrigatorio(produto.getTipo(), "tipo", 100));
            produto.setUnidade(obrigatorio(produto.getUnidade(), "unidade", 30));
            texto(produto.getDescricao(), "descrição", 10000);
            texto(produto.getCapacidade(), "capacidade", 250);
            dinheiro(produto.getPreco(), "preço");
            quantidade(produto.getEstoque(), true);
            quantidade(produto.getEstoqueMinimo(), true);
            if (anterior instanceof Produto antigo && antigo.getEstoque() != produto.getEstoque())
                throw new IllegalArgumentException(
                        "Altere o estoque pela movimentação de entrada ou saída.");
        } else if (entidade instanceof Orcamento orcamento) validarOrcamento(orcamento);
        else if (entidade instanceof OrdemServico obra)
            validarObra(obra, (OrdemServico) anterior, usuario);
        else if (entidade instanceof RegistroProducao producao) {
            obter(Produto.class, producao.getProdutoId(), "Escolha um equipamento cadastrado.");
            quantidade(producao.getQuantidade(), false);
            if (producao.getData() == null)
                throw new IllegalArgumentException("Informe a data da produção.");
            if (!STATUS_PRODUCAO.contains(producao.getStatus()))
                throw new IllegalArgumentException("Selecione um estado válido para a produção.");
            texto(producao.getDescricao(), "descrição", 10000);
            producao.setAutorId(
                    anterior instanceof RegistroProducao antiga
                            ? antiga.getAutorId()
                            : usuario.getId());
            validarFotos(producao.getFotos(), producao.getId(), usuario);
        }
    }

    private void validarOrcamento(Orcamento orcamento) {
        obter(Cliente.class, orcamento.getClienteId(), "Escolha um cliente cadastrado.");
        // A proposta e a obra continuam ligadas ao mesmo cliente.
        boolean clienteDiferente =
                banco.listar(OrdemServico.class).stream()
                        .anyMatch(
                                obra ->
                                        obra.getOrcamentoId().equals(orcamento.getId())
                                                && !obra.getClienteId()
                                                        .equals(orcamento.getClienteId()));
        if (clienteDiferente)
            throw new IllegalArgumentException(
                    "Este orçamento já possui uma obra vinculada. O cliente não pode ser"
                        + " alterado.");
        if (orcamento.getNumero().isBlank()) {
            Set<String> usados = new HashSet<>();
            banco.listar(Orcamento.class).forEach(o -> usados.add(o.getNumero()));
            int sequencia = 1;
            String numero;
            do {
                numero =
                        "ORC-"
                                + LocalDate.now().getYear()
                                + "-"
                                + String.format(Locale.ROOT, "%04d", sequencia++);
            } while (usados.contains(numero));
            orcamento.setNumero(numero);
        }
        orcamento.setNumero(obrigatorio(orcamento.getNumero(), "número do orçamento", 100));
        if (!STATUS_ORCAMENTO.contains(orcamento.getStatus()))
            throw new IllegalArgumentException("Selecione um estado válido para o orçamento.");
        if (orcamento.getData() == null || orcamento.getValidade() == null)
            throw new IllegalArgumentException("Informe a data e a validade do orçamento.");
        if (orcamento.getValidade().isBefore(orcamento.getData()))
            throw new IllegalArgumentException(
                    "A validade não pode ser anterior à data do orçamento.");
        if (orcamento.getItens() == null
                || orcamento.getItens().isEmpty()
                || orcamento.getItens().size() > 100)
            throw new IllegalArgumentException("Inclua de 1 a 100 itens no orçamento.");
        for (ItemOrcamento item : orcamento.getItens()) {
            if (item == null) throw new IllegalArgumentException("Item de orçamento inválido.");
            item.setNome(obrigatorio(item.getNome(), "nome do item", 250));
            texto(item.getDescricao(), "descrição do item", 10000);
            texto(item.getModelo(), "modelo", 250);
            texto(item.getLocal(), "local", 500);
            quantidade(item.getQuantidade(), false);
            dinheiro(item.getValorUnitario(), "valor unitário");
            if (!item.getProdutoId().isBlank())
                obter(
                        Produto.class,
                        item.getProdutoId(),
                        "Um equipamento do orçamento não foi encontrado.");
        }
        BigDecimal percentual = orcamento.getDescontoPercentual();
        if (percentual == null
                || percentual.signum() < 0
                || percentual.compareTo(BigDecimal.valueOf(100)) > 0
                || percentual.stripTrailingZeros().scale() > 2)
            throw new IllegalArgumentException(
                    "O desconto deve ficar entre 0 e 100%, com até duas casas decimais.");
        if (orcamento.calcularSubtotal().compareTo(new BigDecimal("1000000000")) > 0)
            throw new IllegalArgumentException("O total do orçamento excede o limite permitido.");
        texto(orcamento.getPagamento(), "pagamento", 10000);
        texto(orcamento.getObservacoes(), "observações", 10000);
        texto(orcamento.getFrete(), "frete", 1000);
        texto(orcamento.getPrazoEntrega(), "prazo", 1000);
        texto(orcamento.getResponsavel(), "responsável", 250);
    }

    private void validarObra(OrdemServico obra, OrdemServico antiga, Funcionario usuario) {
        obra.setTitulo(obrigatorio(obra.getTitulo(), "título da obra", 250));
        obter(Cliente.class, obra.getClienteId(), "Escolha um cliente cadastrado para a obra.");
        if (!obra.getOrcamentoId().isBlank()) {
            Orcamento orcamento =
                    obter(
                            Orcamento.class,
                            obra.getOrcamentoId(),
                            "Orçamento da obra não encontrado.");
            if (!orcamento.getClienteId().equals(obra.getClienteId()))
                throw new IllegalArgumentException(
                        "A obra e o orçamento devem pertencer ao mesmo cliente.");
        }
        if (!obra.getResponsavelId().isBlank()) {
            Funcionario responsavel =
                    obter(
                            Funcionario.class,
                            obra.getResponsavelId(),
                            "Responsável não encontrado.");
            if (!responsavel.isAtivo()
                    || (responsavel.getPerfil() != Perfil.ADMINISTRADOR
                            && responsavel.getPerfil() != Perfil.OBRAS))
                throw new IllegalArgumentException(
                        "O responsável deve ser um profissional de obras ou administrador ativo.");
        }
        if (!STATUS_OBRA.contains(obra.getStatus()))
            throw new IllegalArgumentException("Selecione uma etapa válida para a obra.");
        if (!Set.of("Instalação", "Manutenção").contains(obra.getTipo()))
            throw new IllegalArgumentException("Selecione instalação ou manutenção.");
        if (obra.getProgresso() < 0 || obra.getProgresso() > 100)
            throw new IllegalArgumentException("O progresso deve ficar entre 0 e 100%.");
        if (obra.getStatus().equals("Concluído")) obra.setProgresso(100);
        if (obra.getInicio() == null)
            throw new IllegalArgumentException("Informe a data de início.");
        if (obra.getPrevisao() != null && obra.getPrevisao().isBefore(obra.getInicio()))
            throw new IllegalArgumentException(
                    "A previsão de término não pode ser anterior ao início.");
        texto(obra.getDescricao(), "descrição", 10000);
        texto(obra.getEndereco(), "endereço", 500);
        List<AtualizacaoObra> anteriores = antiga == null ? List.of() : antiga.getAtualizacoes();
        if (obra.getAtualizacoes() == null
                || obra.getAtualizacoes().size() < anteriores.size()
                || obra.getAtualizacoes().size() > 1000)
            throw new IllegalArgumentException(
                    "O histórico não pode ser apagado e aceita até 1.000 atualizações.");
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < obra.getAtualizacoes().size(); i++) {
            AtualizacaoObra atualizacao = obra.getAtualizacoes().get(i);
            if (atualizacao == null)
                throw new IllegalArgumentException("Atualização de obra inválida.");
            validarId(atualizacao);
            if (!ids.add(atualizacao.getId()))
                throw new IllegalArgumentException("Há uma atualização repetida no histórico.");
            if (i < anteriores.size()) {
                if (!banco.json(atualizacao).equals(banco.json(anteriores.get(i))))
                    throw new IllegalArgumentException(
                            "O histórico da obra não pode ser alterado. Adicione uma nova"
                                + " atualização.");
            } else {
                atualizacao.setAutorId(usuario.getId());
                atualizacao.setData(LocalDateTime.now());
                if (!STATUS_OBRA.contains(atualizacao.getEtapa()))
                    throw new IllegalArgumentException(
                            "Selecione uma etapa válida para a atualização.");
                texto(atualizacao.getDescricao(), "descrição da atualização", 10000);
                validarFotos(atualizacao.getFotos(), obra.getId(), usuario);
            }
        }
    }

    public void movimentarEstoque(
            String produtoId, int quantidade, boolean entrada, String motivo) {
        quantidade(quantidade, false);
        String descricao = obrigatorio(motivo, "motivo da movimentação", 1000);
        banco.transacao(
                () -> {
                    Funcionario usuario = exigirUsuario();
                    if (usuario.getPerfil() != Perfil.ADMINISTRADOR
                            && usuario.getPerfil() != Perfil.ESTOQUE)
                        throw new IllegalStateException(
                                "Seu perfil não pode movimentar o estoque.");
                    Produto produto =
                            obter(Produto.class, produtoId, "Equipamento não encontrado.");
                    long saldo = (long) produto.getEstoque() + (entrada ? quantidade : -quantidade);
                    if (saldo < 0)
                        throw new IllegalArgumentException("Estoque insuficiente para esta saída.");
                    if (saldo > 1000000)
                        throw new IllegalArgumentException(
                                "O saldo ultrapassa o limite de estoque.");
                    produto.setEstoque((int) saldo);
                    banco.salvar(produto, usuario.getId());
                    MovimentacaoEstoque movimento = new MovimentacaoEstoque();
                    movimento.setProdutoId(produtoId);
                    movimento.setQuantidade(quantidade);
                    movimento.setEntrada(entrada);
                    movimento.setMotivo(descricao);
                    movimento.setAutorId(usuario.getId());
                    movimento.setData(LocalDateTime.now());
                    banco.salvar(movimento, usuario.getId());
                    return null;
                });
    }

    public List<MovimentacaoEstoque> movimentacoes() {
        return listar(MovimentacaoEstoque.class);
    }

    public OrdemServico converterEmObra(Orcamento orcamento) {
        exigirAdministrador();
        if (orcamento == null) throw new IllegalArgumentException("Escolha um orçamento.");
        return banco.transacao(
                () -> {
                    exigirAdministrador();
                    Orcamento salvo =
                            obter(
                                    Orcamento.class,
                                    orcamento.getId(),
                                    "Salve o orçamento antes de criar a obra.");
                    if (!Set.of("Aprovado", "Concluído").contains(salvo.getStatus()))
                        throw new IllegalStateException(
                                "Aprove o orçamento antes de criar a obra.");
                    for (OrdemServico obra : banco.listar(OrdemServico.class))
                        if (obra.getOrcamentoId().equals(salvo.getId())) return obra;
                    Cliente cliente =
                            obter(Cliente.class, salvo.getClienteId(), "Cliente não encontrado.");
                    Instalacao obra = new Instalacao();
                    obra.setTitulo("Instalação — " + cliente.getNome());
                    obra.setClienteId(cliente.getId());
                    obra.setOrcamentoId(salvo.getId());
                    obra.setEndereco(cliente.getEndereco());
                    obra.setDescricao(
                            salvo.getItens().stream()
                                    .map(item -> item.getQuantidade() + " × " + item.getNome())
                                    .reduce((a, b) -> a + "\n" + b)
                                    .orElse(""));
                    return salvar(obra);
                });
    }

    public void excluir(Class<?> tipo, String id) {
        banco.transacao(
                () -> {
                    Funcionario usuario = exigirAdministrador();
                    Object item = banco.buscar(tipo, id);
                    if (!(item instanceof Entidade entidade))
                        throw new IllegalArgumentException("Registro não encontrado.");
                    if (item instanceof MovimentacaoEstoque)
                        throw new IllegalStateException(
                                "Movimentações são permanentes. Registre uma movimentação de"
                                    + " ajuste.");
                    if (item instanceof Funcionario funcionario) {
                        if (funcionario.getId().equals(usuario.getId()))
                            throw new IllegalStateException(
                                    "Você não pode desativar seu próprio acesso.");
                        funcionario.setAtivo(false);
                        salvar(funcionario);
                        return null;
                    }
                    if (possuiVinculos(entidade))
                        throw new IllegalStateException(
                                "Este registro está vinculado a uma obra, orçamento ou movimentação"
                                    + " e não pode ser excluído.");
                    banco.excluir(entidade, usuario.getId());
                    return null;
                });
    }

    private boolean possuiVinculos(Entidade entidade) {
        String id = entidade.getId();
        if (entidade instanceof Cliente)
            return banco.listar(Orcamento.class).stream().anyMatch(o -> o.getClienteId().equals(id))
                    || banco.listar(OrdemServico.class).stream()
                            .anyMatch(o -> o.getClienteId().equals(id));
        if (entidade instanceof Produto)
            return banco.listar(Orcamento.class).stream()
                            .anyMatch(
                                    o ->
                                            o.getItens().stream()
                                                    .anyMatch(i -> i.getProdutoId().equals(id)))
                    || banco.listar(RegistroProducao.class).stream()
                            .anyMatch(p -> p.getProdutoId().equals(id))
                    || banco.listar(MovimentacaoEstoque.class).stream()
                            .anyMatch(m -> m.getProdutoId().equals(id));
        if (entidade instanceof Orcamento)
            return banco.listar(OrdemServico.class).stream()
                    .anyMatch(o -> o.getOrcamentoId().equals(id));
        return false;
    }

    public Empresa empresa() {
        Funcionario usuario = exigirUsuario();
        Empresa empresa = banco.empresa();
        if (usuario.getPerfil() != Perfil.ADMINISTRADOR
                && usuario.getPerfil() != Perfil.COMERCIAL) {
            empresa.setBanco("");
            empresa.setFavorecido("");
            empresa.setAgencia("");
            empresa.setConta("");
            empresa.setPix("");
            empresa.setPagamento("");
            empresa.setObservacoes("");
        }
        return empresa;
    }

    public void salvarEmpresa(Empresa empresa) {
        exigirAdministrador();
        if (empresa == null) throw new IllegalArgumentException("Informe os dados da empresa.");
        Empresa copia = banco.copiar(empresa, Empresa.class);
        copia.setNome(obrigatorio(copia.getNome(), "nome da empresa", 250));
        copia.setEmail(emailOpcional(copia.getEmail()));
        for (String texto :
                List.of(
                        copia.getDocumento(),
                        copia.getEndereco(),
                        copia.getCidade(),
                        copia.getCep(),
                        copia.getTelefone(),
                        copia.getBanco(),
                        copia.getFavorecido(),
                        copia.getAgencia(),
                        copia.getConta(),
                        copia.getPix())) texto(texto, "dados da empresa", 1000);
        texto(copia.getPagamento(), "pagamento", 10000);
        texto(copia.getObservacoes(), "observações", 10000);
        banco.transacao(
                () -> {
                    banco.salvarEmpresa(copia, exigirAdministrador().getId());
                    return null;
                });
    }

    public Path importarFoto(Path origem) {
        Funcionario usuario = exigirUsuario();
        if (!Set.of(Perfil.ADMINISTRADOR, Perfil.OBRAS, Perfil.PRODUCAO)
                .contains(usuario.getPerfil()))
            throw new IllegalStateException("Seu perfil não pode enviar fotos.");
        if (origem == null || !Files.isRegularFile(origem))
            throw new IllegalArgumentException("Escolha uma foto existente.");
        Path destino = null;
        try {
            if (Files.size(origem) > LIMITE_FOTO)
                throw new IllegalArgumentException("Cada foto pode ter no máximo 8 MB.");
            byte[] bytes;
            try (InputStream entrada = Files.newInputStream(origem)) {
                bytes = entrada.readNBytes(LIMITE_FOTO + 1);
            }
            if (bytes.length == 0 || bytes.length > LIMITE_FOTO)
                throw new IllegalArgumentException("Escolha uma foto de até 8 MB.");
            String extensao = extensaoImagem(bytes);
            if (extensao == null)
                throw new IllegalArgumentException("Use uma imagem JPG, PNG ou WebP.");
            Files.createDirectories(diretorio.resolve("fotos"));
            if (!diretorio.resolve("fotos").toRealPath().startsWith(diretorio.toRealPath()))
                throw new IllegalArgumentException("Diretório de fotos inválido.");
            Path relativo = Path.of("fotos", UUID.randomUUID() + extensao);
            destino = diretorio.resolve(relativo);
            Files.write(destino, bytes, StandardOpenOption.CREATE_NEW);
            banco.registrarFoto(caminhoFoto(relativo.toString()), usuario.getId());
            return relativo;
        } catch (IOException e) {
            apagarFotoIncompleta(destino);
            throw new IllegalStateException("Não foi possível copiar a foto.", e);
        } catch (RuntimeException e) {
            apagarFotoIncompleta(destino);
            throw e;
        }
    }

    private void apagarFotoIncompleta(Path destino) {
        if (destino != null)
            try {
                Files.deleteIfExists(destino);
            } catch (IOException ignored) {
            }
    }

    public Path criarBackup(Path destinoZip) {
        exigirAdministrador();
        if (destinoZip == null) throw new IllegalArgumentException("Escolha onde salvar o backup.");
        Path destino = destinoZip.toAbsolutePath().normalize();
        if (Files.exists(destino))
            throw new IllegalArgumentException(
                    "Já existe um arquivo neste caminho. Escolha outro nome para o backup.");
        if (destino.equals(diretorio.resolve("ecogestor.db"))
                || destino.startsWith(diretorio.resolve("fotos")))
            throw new IllegalArgumentException(
                    "Escolha uma pasta diferente do banco de dados e das fotos.");
        Path temporario = null;
        boolean arquivoCriado = false;
        try {
            Files.createDirectories(destino.getParent());
            temporario = Files.createTempDirectory(diretorio, "backup-");
            Path snapshot = temporario.resolve("ecogestor.db");
            banco.criarSnapshot(snapshot);
            try (ZipOutputStream zip =
                    new ZipOutputStream(
                            Files.newOutputStream(destino, StandardOpenOption.CREATE_NEW))) {
                arquivoCriado = true;
                zip.putNextEntry(new ZipEntry("ecogestor.db"));
                Files.copy(snapshot, zip);
                zip.closeEntry();
                Path fotos = diretorio.resolve("fotos");
                if (Files.isDirectory(fotos))
                    try (var arquivos = Files.walk(fotos)) {
                        for (Path foto : arquivos.filter(Files::isRegularFile).toList()) {
                            if (Files.isSymbolicLink(foto)
                                    || !foto.toRealPath().startsWith(fotos.toRealPath())) continue;
                            String nome = diretorio.relativize(foto).toString().replace('\\', '/');
                            zip.putNextEntry(new ZipEntry(nome));
                            Files.copy(foto, zip);
                            zip.closeEntry();
                        }
                    }
                zip.putNextEntry(new ZipEntry("LEIA-ME.txt"));
                zip.write(
                        ("Backup do EcoGestor\nCriado em "
                                        + LocalDateTime.now()
                                        + "\n\n"
                                        + "Para restaurar, feche o EcoGestor, preserve uma cópia"
                                        + " dos dados atuais e extraia ecogestor.db e a pasta fotos"
                                        + " na pasta de dados do aplicativo.\n"
                                        + "Este arquivo contém dados de clientes, funcionários e"
                                        + " credenciais protegidas. Guarde-o em local de acesso"
                                        + " restrito.\n")
                                .getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            banco.auditar("backup", "sistema", "backup", exigirAdministrador().getId(), null, null);
            return destino;
        } catch (IOException e) {
            if (arquivoCriado) apagarFotoIncompleta(destino);
            throw new IllegalStateException("Não foi possível concluir o backup.", e);
        } finally {
            if (temporario != null) {
                apagarFotoIncompleta(temporario.resolve("ecogestor.db"));
                apagarFotoIncompleta(temporario);
            }
        }
    }

    private String extensaoImagem(byte[] bytes) {
        if (bytes.length > 12
                && (bytes[0] & 255) == 255
                && (bytes[1] & 255) == 216
                && (bytes[2] & 255) == 255) return ".jpg";
        int[] png = {137, 80, 78, 71, 13, 10, 26, 10};
        boolean ePng = bytes.length > 8;
        for (int i = 0; ePng && i < png.length; i++) ePng = (bytes[i] & 255) == png[i];
        if (ePng) return ".png";
        if (bytes.length > 12
                && bytes[0] == 'R'
                && bytes[1] == 'I'
                && bytes[2] == 'F'
                && bytes[3] == 'F'
                && bytes[8] == 'W'
                && bytes[9] == 'E'
                && bytes[10] == 'B'
                && bytes[11] == 'P') return ".webp";
        return null;
    }

    private void validarFotos(List<String> fotos, String registroId, Funcionario usuario) {
        if (fotos == null || fotos.size() > 20)
            throw new IllegalArgumentException("Cada atualização aceita até 20 fotos.");
        Set<String> unicas = new HashSet<>();
        for (int i = 0; i < fotos.size(); i++) {
            String caminho = caminhoFoto(fotos.get(i));
            if (!unicas.add(caminho))
                throw new IllegalArgumentException("A mesma foto foi adicionada mais de uma vez.");
            Path arquivo = diretorio.resolve(caminho).normalize();
            try {
                if (!arquivo.startsWith(diretorio)
                        || !Files.isRegularFile(arquivo)
                        || !arquivo.toRealPath().startsWith(diretorio.toRealPath()))
                    throw new IllegalArgumentException(
                            "Foto não encontrada no diretório do sistema.");
            } catch (IOException e) {
                throw new IllegalArgumentException("Não foi possível ler uma das fotos.", e);
            }
            String[] metadados = banco.foto(caminho);
            if (metadados == null)
                throw new IllegalArgumentException("Importe a foto pelo sistema antes de salvar.");
            if (metadados[1] != null && !metadados[1].equals(registroId))
                throw new IllegalArgumentException("Esta foto pertence a outro registro.");
            if (metadados[1] == null
                    && !metadados[0].equals(usuario.getId())
                    && usuario.getPerfil() != Perfil.ADMINISTRADOR)
                throw new IllegalStateException(
                        "Você só pode anexar fotos enviadas pela sua conta.");
            banco.vincularFoto(caminho, registroId);
            fotos.set(i, caminho);
        }
    }

    private String caminhoFoto(String caminho) {
        if (caminho == null) throw new IllegalArgumentException("Caminho da foto inválido.");
        String normalizado = caminho.replace('\\', '/');
        if (!normalizado.matches("fotos/[a-fA-F0-9-]{36}\\.(jpg|png|webp)"))
            throw new IllegalArgumentException("Caminho da foto inválido.");
        return normalizado;
    }

    private void validarFuncionario(Funcionario funcionario) {
        funcionario.setNome(obrigatorio(funcionario.getNome(), "nome do funcionário", 250));
        funcionario.setEmail(emailOpcional(funcionario.getEmail()));
        if (funcionario.getEmail().isBlank())
            throw new IllegalArgumentException("Informe o e-mail do funcionário.");
        if (funcionario.getPerfil() == null)
            throw new IllegalArgumentException("Selecione a função do funcionário.");
    }

    private String normalizarEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    private String emailOpcional(String email) {
        String valor = normalizarEmail(email);
        if (valor.length() > 250
                || (!valor.isBlank() && !valor.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")))
            throw new IllegalArgumentException("Informe um e-mail válido.");
        return valor;
    }

    private void validarId(Entidade entidade) {
        if (entidade.getId() == null || !entidade.getId().matches("[A-Za-z0-9_-]{1,100}"))
            throw new IllegalArgumentException("Identificador de registro inválido.");
        if (entidade.getVersao() < 0)
            throw new IllegalArgumentException("Versão de registro inválida.");
    }

    private <T> T obter(Class<T> tipo, String id, String mensagem) {
        T item = banco.buscar(tipo, id);
        if (item == null) throw new IllegalArgumentException(mensagem);
        return item;
    }

    private String obrigatorio(String valor, String campo, int limite) {
        texto(valor, campo, limite);
        if (valor == null || valor.isBlank())
            throw new IllegalArgumentException("Informe " + campo + ".");
        return valor.strip();
    }

    private void texto(String valor, String campo, int limite) {
        if (valor != null && valor.length() > limite)
            throw new IllegalArgumentException(
                    "O campo " + campo + " aceita até " + limite + " caracteres.");
    }

    private void quantidade(int quantidade, boolean permiteZero) {
        if (quantidade < (permiteZero ? 0 : 1) || quantidade > 1000000)
            throw new IllegalArgumentException(
                    "Informe uma quantidade inteira "
                            + (permiteZero ? "a partir de zero" : "maior que zero")
                            + ", até 1.000.000.");
    }

    private void dinheiro(BigDecimal valor, String campo) {
        if (valor == null
                || valor.signum() < 0
                || valor.compareTo(new BigDecimal("10000000")) > 0
                || valor.stripTrailingZeros().scale() > 2)
            throw new IllegalArgumentException(
                    "Informe um " + campo + " válido, com até duas casas decimais.");
    }

    @Override
    public void close() {
        usuarioId = null;
        banco.close();
    }
}
