package br.com.ecogestor.persistence;

import br.com.ecogestor.model.*;

import com.google.gson.*;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

public final class BancoDados implements AutoCloseable {
    private final Connection conexao;
    private boolean emTransacao;
    private final Gson gson =
            new GsonBuilder()
                    .registerTypeAdapter(
                            LocalDate.class,
                            new TypeAdapter<LocalDate>() {
                                @Override
                                public void write(JsonWriter out, LocalDate value)
                                        throws IOException {
                                    if (value == null) out.nullValue();
                                    else out.value(value.toString());
                                }

                                @Override
                                public LocalDate read(JsonReader in) throws IOException {
                                    if (in.peek() == com.google.gson.stream.JsonToken.NULL) {
                                        in.nextNull();
                                        return null;
                                    }
                                    return LocalDate.parse(in.nextString());
                                }
                            })
                    .registerTypeAdapter(
                            LocalDateTime.class,
                            new TypeAdapter<LocalDateTime>() {
                                @Override
                                public void write(JsonWriter out, LocalDateTime value)
                                        throws IOException {
                                    if (value == null) out.nullValue();
                                    else out.value(value.toString());
                                }

                                @Override
                                public LocalDateTime read(JsonReader in) throws IOException {
                                    if (in.peek() == com.google.gson.stream.JsonToken.NULL) {
                                        in.nextNull();
                                        return null;
                                    }
                                    return LocalDateTime.parse(in.nextString());
                                }
                            })
                    .create();

    public BancoDados(Path diretorio) {
        try {
            Files.createDirectories(diretorio);
            Class.forName("org.sqlite.JDBC");
            conexao =
                    DriverManager.getConnection(
                            "jdbc:sqlite:" + diretorio.resolve("ecogestor.db").toAbsolutePath());
            executar("PRAGMA foreign_keys=ON");
            executar("PRAGMA busy_timeout=10000");
            executar("PRAGMA journal_mode=WAL");
            prepararEstrutura();
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível abrir o banco de dados.", e);
        }
    }

    private void prepararEstrutura() {
        transacao(
                () -> {
                    executar(
                            "CREATE TABLE IF NOT EXISTS registros (id TEXT PRIMARY KEY, tipo TEXT"
                                + " NOT NULL, classe TEXT NOT NULL, dados TEXT NOT NULL, versao"
                                + " INTEGER NOT NULL, excluido INTEGER NOT NULL DEFAULT 0,"
                                + " atualizado_em TEXT NOT NULL)");
                    executar(
                            "CREATE INDEX IF NOT EXISTS idx_registros_tipo ON"
                                + " registros(tipo,excluido)");
                    executar(
                            "CREATE TABLE IF NOT EXISTS credenciais (funcionario_id TEXT PRIMARY"
                                + " KEY REFERENCES registros(id), email TEXT NOT NULL COLLATE"
                                + " NOCASE UNIQUE, senha TEXT NOT NULL)");
                    executar(
                            "CREATE TABLE IF NOT EXISTS configuracoes (id TEXT PRIMARY KEY, dados"
                                + " TEXT NOT NULL)");
                    executar(
                            "CREATE TABLE IF NOT EXISTS fotos_importadas (caminho TEXT PRIMARY KEY,"
                                + " autor_id TEXT NOT NULL, registro_id TEXT, criado_em TEXT NOT"
                                + " NULL)");
                    executar(
                            "CREATE TABLE IF NOT EXISTS auditoria (id INTEGER PRIMARY KEY"
                                + " AUTOINCREMENT, entidade_id TEXT NOT NULL, tipo TEXT NOT NULL,"
                                + " acao TEXT NOT NULL, autor_id TEXT NOT NULL, antes TEXT, depois"
                                + " TEXT, data TEXT NOT NULL)");
                    executar(
                            "CREATE UNIQUE INDEX IF NOT EXISTS idx_orcamento_numero ON"
                                + " registros(json_extract(dados,'$.numero')) WHERE"
                                + " tipo='orcamentos' AND excluido=0");
                    executar(
                            "CREATE TRIGGER IF NOT EXISTS auditoria_sem_edicao BEFORE UPDATE ON"
                                + " auditoria BEGIN SELECT RAISE(ABORT,'auditoria_imutavel'); END");
                    executar(
                            "CREATE TRIGGER IF NOT EXISTS auditoria_sem_exclusao BEFORE DELETE ON"
                                + " auditoria BEGIN SELECT RAISE(ABORT,'auditoria_imutavel'); END");
                    executar(
                            "CREATE TRIGGER IF NOT EXISTS registros_sem_exclusao_fisica BEFORE"
                                + " DELETE ON registros BEGIN SELECT"
                                + " RAISE(ABORT,'use_exclusao_logica'); END");
                    executar(
                            "CREATE TRIGGER IF NOT EXISTS ultimo_administrador BEFORE UPDATE ON"
                                + " registros WHEN OLD.tipo='funcionarios' AND"
                                + " json_extract(OLD.dados,'$.perfil')='ADMINISTRADOR' AND"
                                + " json_extract(OLD.dados,'$.ativo')=1 AND (NEW.excluido=1 OR"
                                + " json_extract(NEW.dados,'$.perfil')!='ADMINISTRADOR' OR"
                                + " json_extract(NEW.dados,'$.ativo')!=1) BEGIN SELECT CASE WHEN"
                                + " (SELECT COUNT(*) FROM registros WHERE tipo='funcionarios' AND"
                                + " excluido=0 AND id!=OLD.id AND"
                                + " json_extract(dados,'$.perfil')='ADMINISTRADOR' AND"
                                + " json_extract(dados,'$.ativo')=1)=0 THEN"
                                + " RAISE(ABORT,'ultimo_administrador') END; END");
                    executar("PRAGMA user_version=1");
                    return null;
                });
    }

    // A transação reserva a escrita antes da leitura para evitar duas saídas sobre o mesmo saldo.
    public synchronized <T> T transacao(Supplier<T> operacao) {
        if (emTransacao) return operacao.get();
        executar("BEGIN IMMEDIATE");
        emTransacao = true;
        try {
            T resultado = operacao.get();
            executar("COMMIT");
            return resultado;
        } catch (RuntimeException | Error e) {
            try {
                executar("ROLLBACK");
            } catch (RuntimeException ignored) {
            }
            throw e;
        } finally {
            emTransacao = false;
        }
    }

    public synchronized <T> List<T> listar(Class<T> classe) {
        String tipo = tipo(classe);
        List<T> itens = new ArrayList<>();
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "SELECT classe,dados,versao FROM registros WHERE tipo=? AND excluido=0"
                            + " ORDER BY atualizado_em DESC,id")) {
            sql.setString(1, tipo);
            try (ResultSet resultado = sql.executeQuery()) {
                while (resultado.next()) {
                    Entidade entidade = lerEntidade(resultado);
                    if (classe.isInstance(entidade)) itens.add(classe.cast(entidade));
                }
            }
            return itens;
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized <T> T buscar(Class<T> classe, String id) {
        if (id == null || id.isBlank()) return null;
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "SELECT classe,dados,versao FROM registros WHERE id=? AND tipo=? AND"
                            + " excluido=0")) {
            sql.setString(1, id);
            sql.setString(2, tipo(classe));
            try (ResultSet resultado = sql.executeQuery()) {
                if (!resultado.next()) return null;
                Entidade entidade = lerEntidade(resultado);
                return classe.isInstance(entidade) ? classe.cast(entidade) : null;
            }
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized <T extends Entidade> T salvar(T entidade, String autorId) {
        if (!emTransacao) return transacao(() -> salvar(entidade, autorId));
        String antes = buscarJson(entidade.getId());
        long anterior = entidade.getVersao();
        entidade.setVersao(anterior + 1);
        String dados = gson.toJson(entidade);
        try {
            if (antes == null) {
                if (anterior != 0)
                    throw new IllegalStateException("O registro foi removido. Atualize a tela.");
                try (PreparedStatement sql =
                        conexao.prepareStatement(
                                "INSERT INTO registros(id,tipo,classe,dados,versao,atualizado_em)"
                                    + " VALUES(?,?,?,?,?,?)")) {
                    sql.setString(1, entidade.getId());
                    sql.setString(2, tipo(entidade.getClass()));
                    sql.setString(3, entidade.getClass().getSimpleName());
                    sql.setString(4, dados);
                    sql.setLong(5, entidade.getVersao());
                    sql.setString(6, LocalDateTime.now().toString());
                    sql.executeUpdate();
                }
            } else {
                try (PreparedStatement sql =
                        conexao.prepareStatement(
                                "UPDATE registros SET dados=?,classe=?,versao=?,atualizado_em=?"
                                    + " WHERE id=? AND tipo=? AND versao=? AND excluido=0")) {
                    sql.setString(1, dados);
                    sql.setString(2, entidade.getClass().getSimpleName());
                    sql.setLong(3, entidade.getVersao());
                    sql.setString(4, LocalDateTime.now().toString());
                    sql.setString(5, entidade.getId());
                    sql.setString(6, tipo(entidade.getClass()));
                    sql.setLong(7, anterior);
                    if (sql.executeUpdate() != 1)
                        throw new IllegalStateException(
                                "Este registro foi alterado por outra sessão. Atualize a tela e"
                                    + " tente novamente.");
                }
            }
            auditar(
                    entidade.getId(),
                    tipo(entidade.getClass()),
                    antes == null ? "cadastro" : "alteracao",
                    autorId,
                    antes,
                    dados);
            return entidade;
        } catch (SQLException e) {
            entidade.setVersao(anterior);
            throw erro(e);
        }
    }

    public synchronized void excluir(Entidade entidade, String autorId) {
        String antes = buscarJson(entidade.getId());
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "UPDATE registros SET excluido=1,versao=versao+1,atualizado_em=? WHERE id=?"
                            + " AND versao=? AND excluido=0")) {
            sql.setString(1, LocalDateTime.now().toString());
            sql.setString(2, entidade.getId());
            sql.setLong(3, entidade.getVersao());
            if (sql.executeUpdate() != 1)
                throw new IllegalStateException("O registro foi alterado. Atualize a tela.");
            auditar(entidade.getId(), tipo(entidade.getClass()), "exclusao", autorId, antes, null);
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized void salvarCredencial(String id, String email, String senha) {
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "INSERT INTO credenciais(funcionario_id,email,senha) VALUES(?,?,?) ON"
                            + " CONFLICT(funcionario_id) DO UPDATE SET"
                            + " email=excluded.email,senha=excluded.senha")) {
            sql.setString(1, id);
            sql.setString(2, email);
            sql.setString(3, senha);
            sql.executeUpdate();
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized String[] credencialPorEmail(String email) {
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "SELECT funcionario_id,senha FROM credenciais WHERE email=? COLLATE"
                            + " NOCASE")) {
            sql.setString(1, email);
            try (ResultSet rs = sql.executeQuery()) {
                return rs.next() ? new String[] {rs.getString(1), rs.getString(2)} : null;
            }
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized String senhaPorId(String id) {
        try (PreparedStatement sql =
                conexao.prepareStatement("SELECT senha FROM credenciais WHERE funcionario_id=?")) {
            sql.setString(1, id);
            try (ResultSet rs = sql.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized Empresa empresa() {
        try (PreparedStatement sql =
                        conexao.prepareStatement(
                                "SELECT dados FROM configuracoes WHERE id='empresa'");
                ResultSet rs = sql.executeQuery()) {
            return rs.next() ? gson.fromJson(rs.getString(1), Empresa.class) : new Empresa();
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized void salvarEmpresa(Empresa empresa, String autorId) {
        String antes = gson.toJson(empresa());
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "INSERT INTO configuracoes(id,dados) VALUES('empresa',?) ON CONFLICT(id) DO"
                            + " UPDATE SET dados=excluded.dados")) {
            String dados = gson.toJson(empresa);
            sql.setString(1, dados);
            sql.executeUpdate();
            auditar("empresa", "empresa", "alteracao", autorId, antes, dados);
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized void registrarFoto(String caminho, String autorId) {
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "INSERT INTO fotos_importadas(caminho,autor_id,criado_em) VALUES(?,?,?)")) {
            sql.setString(1, caminho);
            sql.setString(2, autorId);
            sql.setString(3, LocalDateTime.now().toString());
            sql.executeUpdate();
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized String[] foto(String caminho) {
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "SELECT autor_id,registro_id FROM fotos_importadas WHERE caminho=?")) {
            sql.setString(1, caminho);
            try (ResultSet rs = sql.executeQuery()) {
                return rs.next() ? new String[] {rs.getString(1), rs.getString(2)} : null;
            }
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized void vincularFoto(String caminho, String registroId) {
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "UPDATE fotos_importadas SET registro_id=? WHERE caminho=? AND (registro_id"
                            + " IS NULL OR registro_id=?)")) {
            sql.setString(1, registroId);
            sql.setString(2, caminho);
            sql.setString(3, registroId);
            if (sql.executeUpdate() != 1)
                throw new IllegalArgumentException("Esta foto pertence a outro registro.");
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public synchronized void auditar(
            String id, String tipo, String acao, String autorId, String antes, String depois) {
        try (PreparedStatement sql =
                conexao.prepareStatement(
                        "INSERT INTO auditoria(entidade_id,tipo,acao,autor_id,antes,depois,data)"
                            + " VALUES(?,?,?,?,?,?,?)")) {
            sql.setString(1, id);
            sql.setString(2, tipo);
            sql.setString(3, acao);
            sql.setString(4, autorId);
            sql.setString(5, antes);
            sql.setString(6, depois);
            sql.setString(7, LocalDateTime.now().toString());
            sql.executeUpdate();
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    public <T> T copiar(T objeto, Class<T> tipo) {
        return gson.fromJson(gson.toJson(objeto), tipo);
    }

    public String json(Object objeto) {
        return gson.toJson(objeto);
    }

    public synchronized void criarSnapshot(Path destino) {
        if (emTransacao)
            throw new IllegalStateException(
                    "Aguarde o término da operação antes de criar o backup.");
        try (PreparedStatement sql = conexao.prepareStatement("VACUUM INTO ?")) {
            sql.setString(1, destino.toAbsolutePath().toString());
            sql.execute();
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    private String buscarJson(String id) {
        try (PreparedStatement sql =
                conexao.prepareStatement("SELECT dados FROM registros WHERE id=? AND excluido=0")) {
            sql.setString(1, id);
            try (ResultSet rs = sql.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    private Entidade lerEntidade(ResultSet rs) throws SQLException {
        Class<? extends Entidade> classe =
                switch (rs.getString("classe")) {
                    case "Cliente" -> Cliente.class;
                    case "Funcionario" -> Funcionario.class;
                    case "Produto" -> Produto.class;
                    case "ETE" -> ETE.class;
                    case "CaixaGradeada" -> CaixaGradeada.class;
                    case "CaixaDeGordura" -> CaixaDeGordura.class;
                    case "Servico" -> Servico.class;
                    case "Orcamento" -> Orcamento.class;
                    case "OrdemServico" -> OrdemServico.class;
                    case "Instalacao" -> Instalacao.class;
                    case "Manutencao" -> Manutencao.class;
                    case "RegistroProducao" -> RegistroProducao.class;
                    case "MovimentacaoEstoque" -> MovimentacaoEstoque.class;
                    default ->
                            throw new IllegalStateException(
                                    "Tipo de registro não reconhecido no banco.");
                };
        Entidade entidade = gson.fromJson(rs.getString("dados"), classe);
        entidade.setVersao(rs.getLong("versao"));
        return entidade;
    }

    public static String tipo(Class<?> classe) {
        if (Cliente.class.isAssignableFrom(classe)) return "clientes";
        if (Funcionario.class.isAssignableFrom(classe)) return "funcionarios";
        if (Produto.class.isAssignableFrom(classe)) return "produtos";
        if (Orcamento.class.isAssignableFrom(classe)) return "orcamentos";
        if (OrdemServico.class.isAssignableFrom(classe)) return "obras";
        if (RegistroProducao.class.isAssignableFrom(classe)) return "producao";
        if (MovimentacaoEstoque.class.isAssignableFrom(classe)) return "movimentacoes";
        throw new IllegalArgumentException("Tipo de cadastro não suportado.");
    }

    private void executar(String comando) {
        try (Statement sql = conexao.createStatement()) {
            sql.execute(comando);
        } catch (SQLException e) {
            throw erro(e);
        }
    }

    private RuntimeException erro(SQLException erro) {
        String mensagem = erro.getMessage() == null ? "" : erro.getMessage();
        if (mensagem.contains("ultimo_administrador"))
            return new IllegalStateException("É necessário manter um administrador ativo.", erro);
        if (mensagem.contains("UNIQUE"))
            return new IllegalArgumentException(
                    "Já existe um cadastro com este e-mail, número ou identificador.", erro);
        if (mensagem.contains("SQLITE_BUSY"))
            return new IllegalStateException(
                    "O banco está em uso por outra sessão. Tente novamente.", erro);
        return new IllegalStateException("Não foi possível gravar ou consultar os dados.", erro);
    }

    @Override
    public synchronized void close() {
        try {
            conexao.close();
        } catch (SQLException e) {
            throw erro(e);
        }
    }
}
