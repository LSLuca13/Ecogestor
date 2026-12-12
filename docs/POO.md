# Conceitos de POO no EcoGestor

O projeto separa as regras do negócio, o banco e as telas. A interface chama `EcoService`; o serviço valida a operação e usa `BancoDados` para persistir os registros.

| Conceito | Aplicação |
| --- | --- |
| Encapsulamento | Atributos privados nas entidades, acesso por métodos e validações antes da gravação. |
| Herança | `ETE`, `CaixaGradeada` e `CaixaDeGordura` especializam `Equipamento`; `Instalacao` e `Manutencao` especializam `OrdemServico`. |
| Abstração | `Equipamento` representa a base comum dos equipamentos; `Entidade` reúne identidade e versão dos cadastros. |
| Polimorfismo | Equipamentos e serviços implementam comportamentos próprios. A interface `Calculavel` permite calcular itens e propostas pelo mesmo contrato. |
| Interface | `Calculavel` declara o método `calcularTotal()`. |
| Composição | `Orcamento` contém seus `ItemOrcamento`; `OrdemServico` contém as atualizações do diário. |
| Responsabilidades | `PasswordService` cuida das senhas; `OrcamentoPdfService` monta o PDF; classes de `ui` apresentam os dados. |

## Fluxo do orçamento

O usuário escolhe um cliente e itens do catálogo. Cada `ItemOrcamento` guarda nome, descrição, quantidade e valor unitário. O `Orcamento` soma os itens e aplica o desconto pela `CalculadoraDesconto`. Os valores monetários usam `BigDecimal`, com arredondamento em centavos.

Exemplo da cartilha: dois equipamentos de R$ 2.500,00, duas caixas de R$ 450,00 e uma instalação de R$ 800,00 resultam em subtotal de R$ 6.700,00. Com desconto de 10%, o total é R$ 6.030,00.

## Persistência e proteção das operações

O SQLite guarda registros, credenciais, auditoria e referências às fotos. Os registros são identificados por UUID. A versão impede que uma edição antiga sobrescreva uma mais recente. Estoque e conversão de orçamento usam transações. As senhas são armazenadas como hash com salt, sem senha em texto puro.

O administrador inicial é criado somente uma vez. As permissões de cada perfil são conferidas no serviço, mesmo quando uma operação é chamada fora da tela. A obra mantém o histórico anterior e recebe novas atualizações.

## Interface

JavaFX cria os controles e as janelas. O CSS centraliza cores, bordas e tamanhos. O AtlantaFX fornece a base dos controles. As transições usam `FadeTransition` e `TranslateTransition`; podem ser desativadas nas configurações durante a sessão.
