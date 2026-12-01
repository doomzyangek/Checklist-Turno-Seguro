# Validação C4 — Turno Seguro

**Responsável:** Fabiano Lira  
**Data:** 01/12/2026  
**Ambiente de teste:** Celular Android e emulador Android Studio — Pixel 6, API 34  
**Banco de dados:** Firebase Firestore  
**Issue:** #7

## C4 — Bloqueio e desbloqueio de máquinas

Foram realizados testes para verificar o bloqueio automático de máquinas após uma não conformidade crítica, a restrição de acesso pelo operador e a liberação mediante justificativa obrigatória pelo supervisor.

Para a validação, foi utilizada a máquina de demonstração Prensa Teste C4, cadastrada exclusivamente para os testes, com o identificador `prensa-teste-c4`.

O modelo de checklist do tipo prensa possui dois itens:

- Óleo — item crítico.
- Pintura — item não crítico.

## Critérios de aceite

### Cenário 1 — Bloqueio automático

Dado um item crítico marcado como Não conforme e com observação preenchida, quando o operador enviar a inspeção, então a máquina deverá assumir o status Bloqueada.

- [x] Seleção de Não conforme em um item crítico.
- [x] Preenchimento da observação obrigatória.
- [x] Envio da inspeção.
- [x] Alteração automática do status da máquina para Bloqueada.
- [x] Exibição do motivo do bloqueio.
- [x] Registro da inspeção no Firestore.

**Resultado:** Aprovado.

### Cenário 2 — Restrição do operador

Dada uma máquina bloqueada, quando o operador tentar acessá-la, então não deverá conseguir realizar o desbloqueio.

- [x] Identificação da máquina bloqueada na interface do operador.
- [x] Impedimento de realização de uma nova inspeção na máquina bloqueada.
- [x] Exibição da orientação para solicitar a liberação ao supervisor.
- [x] Ausência de opção de desbloqueio para o perfil operador.

**Resultado:** Aprovado.

### Cenário 3 — Liberação mediante justificativa

Dada uma máquina bloqueada, quando o supervisor tentar realizar a liberação sem justificativa, então o aplicativo deverá recusar a operação.

Quando o supervisor informar uma justificativa válida e confirmar a operação, a máquina deverá retornar ao status Liberada, com o registro da decisão no Firestore.

- [x] Acesso à funcionalidade de liberação pelo supervisor.
- [x] Recusa da liberação sem justificativa.
- [x] Aceitação da liberação após o preenchimento da justificativa.
- [x] Alteração do status da máquina para Liberada.
- [x] Registro da justificativa.
- [x] Registro do supervisor responsável.
- [x] Registro da data e horário da liberação.
- [x] Vinculação da liberação à inspeção que originou o bloqueio.

**Resultado:** Aprovado.

## Validação dos registros no Firestore

Após a execução dos testes, foram consultadas as coleções `maquinas`, `inspecoes` e `liberacoes` para verificar a persistência e a consistência dos dados.

### Coleção maquinas

Foi confirmado que o documento `prensa-teste-c4` apresentou os seguintes dados após a liberação:

| Campo | Resultado observado |
|---|---|
| nome | Prensa Teste C4 |
| tipo | prensa |
| status | liberada |
| motivoBloqueio | String vazia |
| ultimaInspecaoId | Identificador da inspeção registrado |
| ultimaInspecaoEm | 01/12/2026 às 12:54:57 |
| ultimaLiberacaoId | Identificador da liberação registrado |

### Coleção inspecoes

A inspeção que originou o bloqueio permaneceu armazenada com os seguintes dados:

- Identificador da máquina.
- Identificação do operador responsável.
- Data e horário da inspeção.
- Itens do checklist.
- Respostas e observações.
- Não conformidade crítica registrada.
- Resultado da inspeção: bloqueada.

**Data da inspeção:** 01/12/2026 às 12:54:57.

### Coleção liberacoes

Foi confirmado o registro da liberação com os seguintes dados:

| Campo | Resultado observado |
|---|---|
| maquinaId | prensa-teste-c4 |
| inspecaoId | Identificador da inspeção que originou o bloqueio |
| supervisorUid | Identificador do supervisor registrado |
| justificativa | Nível do óleo corrigido. Máquina liberada |
| data | 01/12/2026 às 12:57:30 |

A inspeção original permaneceu com o resultado Bloqueada mesmo após a liberação da máquina, preservando o histórico e a rastreabilidade da decisão.

Os horários apresentados correspondem ao fuso UTC-3.

## Validação complementar — Atualização simultânea

Durante os testes, também foi verificada a atualização do status da máquina entre duas sessões simultâneas.

Enquanto o operador realizou o envio da inspeção em um dispositivo, o painel do supervisor permaneceu aberto em outro dispositivo e apresentou a alteração do status de Liberada para Bloqueada.

Essa evidência também poderá ser utilizada para complementar a validação do requisito C5 — Painel diário (Issue #6).

## Atualização do aplicativo

Durante a etapa inicial de testes, foi identificada uma incompatibilidade entre a versão anterior do APK e as novas regras publicadas no Firestore, relacionadas à inclusão do campo `motivoBloqueio`.

Após a instalação do APK atualizado, os cenários de bloqueio, restrição do operador e liberação mediante justificativa foram executados com sucesso.

As alterações relacionadas ao motivo do bloqueio foram identificadas na branch `motivo-bloqueio`, incluindo o commit `0468cc1`.

A correspondência exata entre o commit e o APK utilizado permanece pendente de confirmação com o responsável pela geração do aplicativo.

Na data de preparação desta documentação, a branch `motivo-bloqueio` ainda não havia sido integrada à `main`.

## Evidências

| Arquivo | Descrição |
|---|---|
| [C4-01-bloqueio-critico.mp4](evidencias/c4/C4-01-bloqueio-critico.mp4) | Envio de inspeção com não conformidade crítica e bloqueio automático. |
| [C4-02-bloqueio-restricao-operador.mp4](evidencias/c4/C4-02-bloqueio-restricao-operador.mp4) | Restrição de acesso à máquina bloqueada pelo operador. |
| [C4-03-mudanca-status-tela-operador-supervisor.mp4](evidencias/c4/C4-03-mudanca-status-tela-operador-supervisor.mp4) | Atualização simultânea do status entre os dispositivos. |
| [C4-04-liberacao-justificada.mp4](evidencias/c4/C4-04-liberacao-justificada.mp4) | Recusa da liberação sem justificativa e posterior desbloqueio pelo supervisor. |
| [C4-05-firestore-maquina.jpeg](evidencias/c4/C4-05-firestore-maquina.jpeg) | Estado final da máquina após a liberação. |
| [C4-06-firestore-inspecao.jpeg](evidencias/c4/C4-06-firestore-inspecao.jpeg) | Registro e preservação da inspeção crítica. |
| [C4-07-firestore-liberacao.jpeg](evidencias/c4/C4-07-firestore-liberacao.jpeg) | Registro da liberação, justificativa, responsável e data. |

## Resultado geral

| Critério de aceite | Resultado |
|---|---|
| Bloqueio automático por não conformidade crítica | Aprovado |
| Restrição de desbloqueio pelo operador | Aprovado |
| Liberação exclusiva pelo supervisor mediante justificativa | Aprovado |
| Persistência e rastreabilidade dos registros | Aprovado |

## Conclusão

Os três critérios de aceite do requisito C4 foram atendidos nos testes funcionais realizados com o APK atualizado.

Foi confirmada a persistência dos registros no Firestore, incluindo a inspeção que originou o bloqueio, a justificativa da liberação, a identificação do supervisor e a data da operação.

Também foi obtida uma evidência complementar da atualização simultânea do painel entre dois dispositivos, relacionada ao requisito C5.

Esta atividade consistiu em validação funcional manual e consulta dos registros no banco de dados, não constituindo uma auditoria de segurança das regras do Firestore.

Não foi necessário alterar o código Java ou as regras do Firestore durante esta atividade de validação.

A confirmação da versão exata do APK e a integração da branch `motivo-bloqueio` à `main` deverão ser verificadas antes do fechamento da Issue #7.