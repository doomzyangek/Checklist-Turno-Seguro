# Evidências · C1 Cadastro de modelo e C2 Preenchimento do checklist

Responsável pelo teste: Danilo · Revisor: Guilherme (Guiro-06)  
Versão testada: APK de debug 0.1.0 · Aparelho: Android 13 (Pixel 7) pelo Appetize.io, rodando o APK real · Data: 30/11/2026  
Contas: `ciclanosupervisor@exemplo.com` (supervisor) e `fulano.operador@exemplo.com` (operador)

Este roteiro cobre as histórias **C1** e **C2** de [Historias_CORE.md](../../Historias_CORE.md) e, no caminho, os itens **NC1**, **NC6** e **NC7** do núcleo comum. Os prints ficam nesta pasta.

## Preparação

1. Regras de `firestore.rules` publicadas no console do Firebase.
2. Contas de teste com `usuarios/{uid}.perfil` = `supervisor` e `operador`.
3. Máquina `maquinas/torno-01` com `nome` = `Torno 01` e `tipo` = `torno`, criada para este teste.

## NC1 · NC6 — Cadastro de conta e login

| # | Passo | Resultado | Print |
|---|---|---|---|
| A1 | Em **Criar conta**, enviar com o e-mail `teste@` | ✅ "Informe um e-mail válido." e o app não fecha | [a1](a1-email-invalido.png) |
| A2 | Enviar com senha de 3 caracteres | ✅ "Use pelo menos 6 caracteres." | [a2](a2-senha-curta.png) |
| A6 | Tocar em **Sair** | ✅ Volta para o formulário de login | — |
| A7 | Entrar com a conta de supervisor e com a de operador | ✅ Rótulos **Supervisor** e **Operador** | [b3](b3-modelo-preenchido.png), [c2](c2-formulario.png) |

## C1 — Cadastro de modelo (conta Supervisor)

| # | Passo | Resultado | Print |
|---|---|---|---|
| B2 | Tipo `torno` com a descrição do item vazia e **Salvar modelo** | ✅ "Descreva o item." e o formulário continua aberto | [b2](b2-item-vazio.png) |
| B3 | Item 1 "Protecao da placa no lugar" (**crítico**) e item 2 "Area limpa e sem oleo no piso" (não crítico) | ✅ Os dois itens, um com **Item crítico** marcado | [b3](b3-modelo-preenchido.png) |
| B6 | **Salvar modelo** | ✅ "Modelo salvo: torno" | [b6](b6-modelo-salvo.png) |
| B7 | Console: `modelos/torno` | ✅ `itens` com 2 mapas, `critico` = `true` e `false` | [b7](b7-firestore-modelo.jpg) |

## C2 — Preenchimento do checklist (conta Operador)

| # | Passo | Resultado | Print |
|---|---|---|---|
| C1 | Abrir a lista de máquinas | ✅ **Torno 01** aparece | [c1](c1-lista-maquinas.png) |
| C2 | Tocar em **Torno 01** | ✅ Os 2 itens do modelo `torno`, na ordem, o crítico com "· Crítico", cada um com **Conforme** e **Não conforme** | [c2](c2-formulario.png) |
| C3 | Responder só o item 1 e tocar em **Enviar inspeção** | ✅ "Responda ao item 2." e nada é gravado | [c3](c3-item-pendente.png) |
| C4 | Marcar o item 2 como **Não conforme** | ✅ Aparece o campo de observação | [c5](c5-rotacao-formulario.png) |
| C5 | Escrever a observação e girar a tela | ✅ Respostas e observação continuam iguais (NC7) | [c5](c5-rotacao-formulario.png) |
| C6 | Enviar com o item 2 não conforme (não crítico) e observação | ✅ "Inspeção registrada. Máquina liberada." | [c6](c6-enviado.png) |
| C7 | Console: inspeção nova em `inspecoes` | ✅ `maquinaId` = `torno-01`, `tipo` = `torno`, 2 respostas com a observação gravada e `resultado` = `liberada` | [c7](c7-firestore-inspecao.jpg) |

## Resultado

- [x] C1: os dois critérios de aceite conferidos
- [x] C2: os dois critérios de aceite conferidos
- [x] NC6 (mensagens em português sem fechar o app) e NC7 (rotação) conferidos

Problemas encontrados: nenhum. Observação: o plano gratuito do Appetize limita cada sessão a 3 minutos, por isso o roteiro foi executado em mais de uma sessão.
