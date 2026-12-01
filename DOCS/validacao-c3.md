# Validação C3 — Turno Seguro

**Responsável:** Fabiano Lira  
**Data:** 01/12/2026  
**Ambiente de teste:** Celular Android e emulador Android Studio — Pixel 6, API 34  
**Issue:** #8

## C3 — Observação obrigatória

Foram realizados testes no formulário de inspeção para verificar a obrigatoriedade do preenchimento da observação quando um item é marcado como Não conforme.

Para a validação, foi utilizada a máquina de demonstração Prensa Teste C4, cadastrada exclusivamente para os testes, utilizando o modelo de checklist do tipo prensa.

O modelo possui dois itens:

- Óleo — item crítico.
- Pintura — item não crítico.

## Testes realizados

- [x] Exibição do campo de observação ao marcar um item como Não conforme.
- [x] Recusa do envio da inspeção sem preenchimento da observação.
- [x] Exibição da mensagem de validação do campo obrigatório.
- [x] Aceitação do envio após o preenchimento da observação.
- [x] Registro da inspeção e da observação no Firestore.
- [x] Manutenção do status Liberada quando a não conformidade ocorre apenas em um item não crítico.

## Atualização do aplicativo

Durante os testes do projeto, foi identificada uma incompatibilidade entre a versão anterior do APK e as novas regras publicadas no Firestore, relacionadas à inclusão do campo `motivoBloqueio`.

Após a instalação do APK atualizado, o fluxo do C3 foi executado novamente pelo responsável, com resultado satisfatório.

As evidências relacionadas abaixo correspondem à validação inicial. A identificação do commit da versão atualizada e a inclusão da gravação da revalidação permanecem pendentes.

## Evidências

| Arquivo | Descrição |
|---|---|
| [C3-01-recusa-sem-observacao.jpeg](evidencias/c3/C3-01-recusa-sem-observacao.jpeg) | Recusa do envio sem observação. |
| [C3-02-observacao-preenchida.jpeg](evidencias/c3/C3-02-observacao-preenchida.jpeg) | Preenchimento da observação obrigatória. |
| [C3-03-envio-confirmado.mp4](evidencias/c3/C3-03-envio-confirmado.mp4) | Confirmação do envio da inspeção. |
| [C3-04-maquina-liberada.mp4](evidencias/c3/C3-04-maquina-liberada.mp4) | Manutenção do status Liberada no painel do supervisor. |

## Conclusão

Os testes funcionais do C3 foram realizados com sucesso. O aplicativo impede o envio de inspeções com itens não conformes sem observação e permite o envio após o preenchimento do campo obrigatório.

Também foi confirmada a persistência das informações no Firestore e a manutenção do status Liberada no cenário de não conformidade não crítica.

Não foi necessário alterar o código Java ou as regras de segurança do Firestore durante esta atividade de validação.