# Validação C5 e C6 — Turno Seguro

**Responsável:** Guilherme Silva Rodrigues  
**Data:** 30/11/2026  
**Ambiente de teste:** Appetize — Android

## C5 — Painel diário (Issue #6)

Foram realizados testes no painel do supervisor para verificar a situação diária das máquinas.

- [x] Exibição do status Sem inspeção.
- [x] Exibição do status Liberada após inspeção conforme.
- [x] Exibição do status Bloqueada após não conformidade crítica.
- [ ] Validação da atualização simultânea entre dois aparelhos.

O teste entre dois aparelhos ficou pendente devido à dificuldade de manter duas sessões simultâneas no Appetize.

## C6 — Histórico de inspeções (Issue #9)

Durante os testes, foi identificado um erro no carregamento do histórico das máquinas.

O índice composto estava definido no arquivo `firestore.indexes.json`, mas ainda não havia sido criado no Firebase.

Foi realizada a criação do índice com as seguintes configurações:

- Coleção: `inspecoes`
- Campo `maquinaId`: crescente.
- Campo `data`: decrescente.
- Escopo: coleção.

Após a criação do índice, o histórico passou a carregar corretamente.

### Testes realizados

- [x] Exibição do operador responsável.
- [x] Exibição da data e hora da inspeção.
- [x] Exibição do resultado da inspeção.
- [x] Ordenação da inspeção mais recente para a mais antiga.
- [x] Exibição da mensagem de histórico vazio.

Para validar o histórico vazio, foi cadastrada uma máquina de demonstração chamada Prensa 02 no Firebase.

## Conclusão

Os testes do histórico foram realizados com sucesso. Os três estados do painel diário também foram validados.

A validação simultânea entre aparelhos permanece pendente.

Não foi necessário alterar o código Java, pois as funcionalidades existentes passaram a funcionar conforme os cenários testados após a configuração do índice no Firebase.