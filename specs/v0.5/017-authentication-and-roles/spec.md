# 017 · Autenticar pessoas e limitar ações por perfil

**Especificação aprovada para a v0.5.0**

**História.** Como responsável por uma instalação compartilhada, quero permitir que uma pessoa consulte o histórico, outra execute testes e a automação envie resultados com sua própria identidade.

## Comportamento

A demonstração usa `DEMO`, acesso livre identificado na tela e publicação apenas em loopback. O modo `OIDC` usa um provedor de identidade. Uma instalação protegida não aceita retorno acidental ao modo livre. Dados de exemplo e modo de autenticação são escolhas independentes.

| Operação em OIDC | Leitor `VIEWER` | Testador `TESTER` | Administrador `ADMIN` | Serviço |
| --- | --- | --- | --- | --- |
| Consultar catálogo, rodadas, histórico, importações, política e parecer | Sim | Sim | Sim | `rl.read` |
| Criar, editar e arquivar casos | Não | Sim | Sim | Não |
| Abrir rodada, registrar tentativa, importar JUnit e encerrar | Não | Sim | Sim | `rl.read` e `rl.execute` |
| Publicar revisão da política | Não | Não | Sim | Não |
| Administrar contas e atribuir perfis | Provedor | Provedor | Provedor | Não |

- O navegador inicia o login por uma navegação explícita. A API mantém a sessão no servidor e exige proteção CSRF nas mutações com cookie, inclusive upload e saída. A interface consulta `GET /api/v1/session` para descobrir modo, identidade de exibição e permissões. Senhas e tokens do provedor ficam fora do React.
- A automação usa um token de acesso para a audiência do Regression Lab. Requisições com credenciais ambíguas são rejeitadas. O worker interno processa somente trabalhos já aceitos, sem receber o token da pessoa.
- Autorizar antes de consultar o recurso, reservar chave ou devolver replay. Falta de autenticação gera `401`, permissão insuficiente ou CSRF inválido gera `403`. Uma pessoa autenticada sem perfil reconhecido tem zero permissões. O frontend explica como solicitar acesso.
- Expiração ou logout limpa os dados da identidade. A mesma pessoa pode retomar um rascunho ainda em memória após reautenticação confirmada. A interface nunca envia uma gravação automaticamente. Uma troca de identidade descarta dados privados e chaves em memória.
- Guardar autoria pseudonimizada de operações confirmadas e registrar recusas com códigos seguros. O dado migrado continua identificado como legado. A política de retenção e o limite de revogação estão no [guia operacional](../../../docs/v0.5/operations-plan.md).

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-017-01 | Abro uma instalação local nova e outra em modo protegido sem sessão. | A demonstração identifica acesso livre. A protegida apresenta a entrada e as consultas de negócio devolvem `401` em JSON. |
| AC-017-02 | Repito cada operação da matriz com todos os perfis e sem perfil. | Somente as combinações autorizadas avançam. Um acesso negado não revela existência de recurso, não reserva chave e não gera outbox. |
| AC-017-03 | Tento alterar dados e sair com sessão expirada ou sem o cabeçalho CSRF válido. | As operações não produzem efeitos. A saída válida encerra a sessão local e uma identidade diferente não recebe o rascunho. |
| AC-017-04 | A automação usa token válido, expirado, de outro emissor, de audiência incorreta ou sem escopo. | A API distingue `401` de `403`. O serviço autorizado importa e consulta, sem acesso administrativo. |
| AC-017-05 | Reenvio uma chave com a mesma identidade, outra identidade autorizada e um perfil que perdeu permissão. | A primeira recupera a resposta. A segunda recebe `409` genérico. A terceira recebe `403` antes do replay. Há somente um efeito. |
| AC-017-06 | O provedor fica indisponível ou a configuração protegida é retirada. | O sistema não abre acesso livre. Sessões válidas respeitam o prazo definido. O worker conclui trabalhos já aceitos. |
| AC-017-07 | Confiro uma gravação, um rollback, um replay e dados atualizados da v0.4. | Existe autoria apenas do efeito confirmado, sem duplicação ou atribuição fictícia a dados antigos. As recusas ficam fora do histórico de resultados. |

[Arquitetura](../../../docs/v0.5/architecture.md) · [Contrato da API](../../openapi.yaml) · [Plano de entrega](../../../docs/v0.5/delivery-plan.md)
