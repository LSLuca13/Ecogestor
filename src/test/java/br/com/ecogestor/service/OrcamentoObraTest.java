package br.com.ecogestor.service;

import static org.junit.jupiter.api.Assertions.*;

import br.com.ecogestor.model.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

class OrcamentoObraTest {
    @TempDir Path data;

    @Test
    void preservaClienteDaPropostaDepoisDaConversaoEmObra() {
        try (EcoService s = new EcoService(data)) {
            s.criarAdministrador(
                    "Administrador", "admin@example.com", "SenhaLocal123!".toCharArray());
            Cliente a = new Cliente();
            a.setNome("Cliente A");
            a = s.salvar(a);
            Cliente b = new Cliente();
            b.setNome("Cliente B");
            b = s.salvar(b);
            Produto produto = new Produto();
            produto.setNome("ETE 2.000 L");
            produto.setPreco(new BigDecimal("2500"));
            produto = s.salvar(produto);
            ItemOrcamento item = new ItemOrcamento();
            item.setProdutoId(produto.getId());
            item.setNome(produto.getNome());
            item.setQuantidade(1);
            item.setValorUnitario(produto.getPreco());
            Orcamento q = new Orcamento();
            q.setClienteId(a.getId());
            q.setItens(List.of(item));
            q.setStatus("Aprovado");
            q = s.salvar(q);
            OrdemServico obra = s.converterEmObra(q);
            q.setClienteId(b.getId());
            Orcamento editado = q;
            assertThrows(IllegalArgumentException.class, () -> s.salvar(editado));
            obra.setStatus("Em andamento");
            obra.setProgresso(40);
            assertEquals(40, s.salvar(obra).getProgresso());
            assertEquals(a.getId(), s.listar(Orcamento.class).getFirst().getClienteId());
        }
    }
}
