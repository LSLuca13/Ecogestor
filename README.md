# EcoGestor

Sistema desktop da Fossas Ecológicas, desenvolvido com Java 21, JavaFX, SQLite e Maven. A interface usa AtlantaFX com tema próprio em verde, ícones Feather, transições suaves e formulários em português.

## Abrir no Windows

Use a pasta `EcoGestor` do pacote Windows e abra `EcoGestor.exe`. O Java necessário já acompanha esse pacote. Mantenha a pasta inteira: o executável depende das pastas `app` e `runtime`.

No primeiro acesso, informe nome, e-mail e uma senha de pelo menos oito caracteres para criar o administrador. Não existe senha padrão. O programa inicia sem clientes, produtos ou obras fictícias.

Os registros ficam na pasta `dados`, ao lado do executável. Esta edição funciona localmente no computador; não é um sistema web nem sincroniza automaticamente computadores diferentes.

## Começar a usar

1. Em **Configurações**, confira os dados comerciais, contatos e pagamento da empresa. O PIX ficou vazio porque a chave da referência precisa de confirmação.
2. Em **Equipe e acessos**, cadastre as pessoas, suas senhas iniciais e funções.
3. Em **Clientes**, salve os dados usados nas propostas e nas obras.
4. Em **Estoque**, cadastre equipamentos, materiais e serviços, com descrição e preço padrão.
5. Em **Orçamentos**, escolha o cliente, adicione itens, ajuste quantidades e desconto e use **Gerar PDF**.
6. Aprove a proposta e use **Converter em obra**. Defina o responsável e a previsão de conclusão.
7. Na obra, use **Registrar atualização** para informar a etapa, o progresso, a descrição e as fotos.
8. Em **Produção**, registre quantidades, datas, fotos e falhas. Após a conferência, lance a entrada física em **Estoque → Movimentar**.

## O que foi implementado

- Estoque com entradas, saídas, saldo mínimo e histórico. Não permite saída maior que o saldo disponível.
- Catálogo com nome, descrição, capacidade, unidade e preço. A proposta mantém uma cópia do item, preservando orçamentos antigos quando o catálogo muda.
- Clientes com edição, consulta e histórico de orçamentos e obras.
- Orçamentos com desconto de 0% a 100%, cálculos em `BigDecimal`, PDF A4 e conversão para ordem de serviço.
- Instalações e manutenções com responsável, datas, etapas, progresso, descrições e diário de fotos.
- Produção diária, lotes em andamento, equipamentos concluídos e registro de falhas.
- Administradores e trabalhadores, login com senha protegida por PBKDF2 e permissões verificadas no serviço.
- Painel com indicadores e produção dos últimos sete dias.
- Fotos JPG, PNG e WebP de até 8 MB, copiadas para a pasta de dados. WebP pode ser aberto pelo visualizador do Windows.
- Backup do banco e das fotos em ZIP, disponível em Configurações.

## Perfis de acesso

| Perfil | O que pode fazer |
| --- | --- |
| Administrador | Gerenciar todos os módulos, pessoas, dados da empresa e backups. |
| Obras | Consultar suas obras e atualizar etapas, progresso, descrições e fotos. |
| Produção | Registrar e editar seus próprios lotes e consultar o catálogo. |
| Estoque | Manter o catálogo e registrar entradas e saídas. |
| Comercial | Gerenciar clientes e orçamentos e consultar as obras. |

As restrições são verificadas na camada de serviço. O menu apenas mostra as opções disponíveis para cada perfil. O histórico da obra e as movimentações de estoque não são sobrescritos.

## Desenvolvimento

Requisitos: JDK 21 e Maven 3.9 ou superior.

```powershell
mvn test
mvn javafx:run
mvn package
```

Também é possível importar o `pom.xml` no IntelliJ IDEA, Eclipse ou NetBeans. A classe inicial é `br.com.ecogestor.Main`.

Para usar outra pasta de dados:

```powershell
java -Decogestor.data="C:\MinhaPasta\dados" -jar target\ecogestor-1.0.0.jar
```

A pasta `target\lib` deve continuar junto do JAR. O aplicativo não usa servidor ou serviços externos durante a operação.

O teste visual é opcional e abre janelas JavaFX com um banco temporário separado:

```powershell
mvn test -Decogestor.uiTest=true
```

Para empacotar novamente para Windows, use `empacotar-windows.ps1` com o `JAVA_HOME` apontando para o JDK 21. O script testa e compila antes de montar a pasta do aplicativo.

## Organização do código

| Pasta | Responsabilidade |
| --- | --- |
| `model` | Entidades e regras de cálculo. |
| `persistence` | SQLite, serialização, transações e auditoria. |
| `service` | Login, permissões, validações, estoque, fotos e geração de PDF. |
| `ui` | Telas, formulários, navegação e componentes JavaFX. |
| `resources/styles` | Aparência da interface. |
| `resources/images` | Marca vetorial e imagens da empresa. |
| `src/test` | Testes das regras, persistência, PDF e interface. |

O arquivo `docs/POO.md` relaciona as classes com os conceitos da cartilha. Os comentários no código explicam as funcionalidades e as regras que precisam de contexto.

## Backup e restauração

Use **Configurações → Criar backup** e guarde o ZIP em outro local. O backup contém `ecogestor.db`, as fotos e instruções. O banco é copiado como um snapshot consistente.

Para restaurar, feche o aplicativo, preserve uma cópia da pasta `dados` atual e extraia o banco e a pasta `fotos` do backup em uma nova pasta `dados`. Depois abra o programa. Não substitua arquivos com o aplicativo em execução.

## Referências e bibliotecas

A estrutura funcional segue o documento `Projeto_EcoGestor_POO_Luca_Soares_Lima.docx`. O PDF comercial segue a organização do orçamento fornecido: logo, empresa, cliente, tabela, totais, condições e dados para pagamento. Não foram acrescentados selos ou certificações não confirmados.

A lista [Awesome AI Tools for UI](https://github.com/maxbogo/awesome-ai-tools-for-ui) foi consultada como referência de pesquisa visual. A biblioteca usada na interface é [AtlantaFX 2.0.1](https://github.com/mkpaz/atlantafx/tree/v2.0.1), compatível com o JavaFX escolhido. Demais bibliotecas e licenças estão em `THIRD-PARTY-NOTICES.md`.
