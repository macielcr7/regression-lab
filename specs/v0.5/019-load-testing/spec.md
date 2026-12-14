# 019 · Verificar desempenho com tráfego reproduzível

**Especificação aprovada para a v0.5.0**

**História.** Como mantenedor, quero descobrir se uma mudança piora o tempo de resposta ou acumula importações, mantendo a integridade dos resultados.

## Comportamento

- Usar k6 em uma instalação sintética exclusiva do ensaio, com limites de duração, taxa, usuários virtuais e volume. Verificar o destino antes de criar dados. O roteiro não aceita um endereço público arbitrário.
- Separar consultas, gravação manual e importação. Distinguir percentis do HTTP `202` e da conclusão assíncrona. O fechamento e a consulta do parecer fazem parte da verificação de integridade.
- Conservar um teste curto em PR e uma execução de referência para release. O primeiro detecta quebras funcionais. Os números de capacidade exigem ambiente identificado, amostras suficientes e repetições válidas.
- Publicar resumo, versão, recursos, cenário, contagens planejadas e concluídas, percentis, erros, drenagem e motivo da decisão. Usar dados sintéticos sem credenciais, cabeçalhos nem conteúdo de XML nos artefatos.

## Critérios de aceitação

| ID | Dado e ação | Resultado esperado |
| --- | --- | --- |
| AC-019-01 | Inicio o ensaio com ambiente sem identificação de QA, dados reais ou destino fora da composição. | A execução é recusada antes da primeira gravação. Nenhum recurso externo é alterado. |
| AC-019-02 | Executo o perfil curto em um PR. | O relatório comprova as três jornadas, todas as iterações e a consistência final. |
| AC-019-03 | Executo o perfil de referência em ambiente fixo. | O relatório separa consultas, gravações, aceite e conclusão, com p50, p95, p99, erros e amostra por grupo. |
| AC-019-04 | O gerador perde iterações ou faltam dados. | A execução fica inválida, não pode aprovar a entrega e mostra o motivo. |
| AC-019-05 | Simulo limiar rompido, resultado duplicado ou fila que não drena. | O processo de verificação falha e preserva o diagnóstico sanitizado. Uma rodada reprovada prevista pela massa não é erro de transporte. |
| AC-019-06 | Comparo pilotos com e sem coleta. Depois executo três repetições com coleta habilitada a partir do mesmo conjunto inicial. | As condições e diferenças ficam registradas. Um resultado ruim não é descartado da série. A limpeza atinge apenas recursos do ensaio. |

[Perfis, volumes e metas](../../../docs/v0.5/qa/load-test-plan.md) · [Plano de entrega](../../../docs/v0.5/delivery-plan.md)
